package com.arogya.rural.voice;

import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** All worker state changes serialize on the singleton control row; network IO is elsewhere. */
@Service @RequiredArgsConstructor @Transactional
public class VoiceDispatchService {
    private final VoiceControlRepository controls;
    private final CallJobRepository jobs;
    private final CallAttemptRepository attempts;
    private final VoicePreferenceRepository preferences;
    private final NumberSuppressionRepository suppressions;
    private final FollowUpTaskRepository followups;
    private final AppointmentRepository appointments;
    private final PatientRepository patients;
    private final VoiceSettings settings;
    private final Clock clock;

    public record Dispatch(Long jobId, Long attemptId, String token, String correlation, String phone, String language, String mode) {}

    public Optional<Dispatch> claim() {
        if (!settings.isCallingEnabled()) return Optional.empty();
        var control = controls.lockControl().orElse(null);
        if (control == null || !control.isEnabled()) return Optional.empty();
        Instant now = clock.instant();
        // Ambiguous external submissions are never returned to the pending queue.
        for (var j : jobs.findAll((r,q,b) -> b.and(r.get("state").in("DISPATCHING", "IN_PROGRESS"), b.lessThan(r.get("leaseExpiresAt"), now)), PageRequest.of(0,100))) {
            j.setState("DISPATCH_UNKNOWN"); j.setCancellationReason("PROVIDER_RECONCILIATION_REQUIRED");
        }
        if (attempts.countByEndedAtIsNull() >= settings.getMaxConcurrentCalls()) return Optional.empty();
        Instant day = now.truncatedTo(ChronoUnit.DAYS);
        if (!day.equals(control.getUsageDay())) { control.setUsageDay(day); control.setReservedToday(0); }
        if (control.getReservedToday() >= settings.getDailyCallLimit()) return Optional.empty();
        var due = jobs.findAll((r,q,b) -> b.and(r.get("state").in("PENDING","RETRY_SCHEDULED"), b.lessThanOrEqualTo(r.get("scheduledAt"),now)), PageRequest.of(0,50,Sort.by("scheduledAt","id")));
        for (var j : due) {
            String invalid = invalidReason(j);
            if (invalid != null) { j.setState("SKIPPED"); j.setCancellationReason(invalid); continue; }
            var p = preferences.findById(j.getPatientId()).orElseThrow();
            Instant next = anyTime(j) ? now : CallingWindow.next(now,p);
            if (!next.isBefore(j.getExpiresAt())) { j.setState("EXPIRED"); j.setCancellationReason("NO_CALLING_WINDOW"); continue; }
            if (next.isAfter(now)) { j.setScheduledAt(next); continue; }
            if (attempts.countByPatientIdAndStartedAtAfter(j.getPatientId(), day) >= settings.getPatientDailyLimit()) {
                j.setScheduledAt(day.plus(1,ChronoUnit.DAYS)); continue;
            }
            if (j.getAttemptCount() >= j.getMaxAttempts()) { j.setState("EXHAUSTED"); continue; }
            j.setAttemptCount(j.getAttemptCount()+1); j.setState("DISPATCHING");
            j.setLeaseToken(UUID.randomUUID().toString()); j.setLeaseExpiresAt(now.plusSeconds(settings.getLeaseSeconds()));
            var a = new CallAttempt(); a.setJobId(j.getId()); a.setPatientId(j.getPatientId());
            a.setExecutionMode(j.getExecutionMode()); a.setAttemptNumber(j.getAttemptCount());
            a.setCorrelation(UUID.randomUUID().toString()); a.setPhone(p.getPhone()); a.setLanguage(p.getLanguage()); a.setStartedAt(now);
            attempts.save(a); control.setReservedToday(control.getReservedToday()+1);
            return Optional.of(new Dispatch(j.getId(),a.getId(),j.getLeaseToken(),a.getCorrelation(),p.getPhone(),p.getLanguage(),j.getExecutionMode()));
        }
        return Optional.empty();
    }

    public String invalidReason(CallJob j) {
        if (!settings.getTestRecipient().isBlank() && !SelfServiceCallService.PURPOSE.equals(j.getPurpose())) return "TEST_SELF_SERVICE_ONLY";
        if (!j.getExecutionMode().equals(settings.getProvider())) return "MODE_CHANGED";
        if (!j.getExpiresAt().isAfter(clock.instant())) return "EXPIRED";
        var patient = patients.findByIdWithUser(j.getPatientId()).orElse(null);
        if (patient == null || !"active".equals(patient.getUser().getAccountStatus())) return "PATIENT_INACTIVE";
        var p = preferences.findById(j.getPatientId()).orElse(null);
        if (!settings.getTestRecipient().isBlank() && (p == null || !settings.getTestRecipient().equals(p.getPhone()))) return "TEST_RECIPIENT_ONLY";
        if (p == null || !p.isConsent()) return "NO_CONSENT";
        boolean consentOnly = settings.isSelfServiceConsentOnly() && SelfServiceCallService.PURPOSE.equals(j.getPurpose());
        if (!consentOnly && (p.getVerifiedAt()==null || ("twilio".equals(j.getExecutionMode()) && !"STAFF_ATTESTED".equals(p.getVerificationMethod())))) return "UNVERIFIED_CONTACT";
        if (suppressions.existsByPhone(p.getPhone())) return "NUMBER_SUPPRESSED";
        if (j.getAppointmentId()!=null) {
            var a = appointments.findById(j.getAppointmentId()).orElse(null);
            if (a==null || !VoiceWorkflow.fingerprint(a).equals(j.getAppointmentFingerprint())) return "STALE_APPOINTMENT";
            if ("APPOINTMENT_REMINDER".equals(j.getPurpose()) && a.getStatus()!=AppointmentStatus.BOOKED) return "APPOINTMENT_NOT_BOOKED";
        }
        if (j.getFollowUpTaskId()!=null) {
            var f = followups.findById(j.getFollowUpTaskId()).orElse(null);
            if (f==null || Set.of("COMPLETED","CANCELLED").contains(f.getStatus())) return "FOLLOWUP_CLOSED";
        }
        return null;
    }

    public boolean recheck(Dispatch d) {
        var c=controls.lockControl().orElse(null); var j=jobs.findById(d.jobId()).orElseThrow();
        boolean valid = settings.isCallingEnabled() && c!=null && c.isEnabled() && "DISPATCHING".equals(j.getState())
                && d.token().equals(j.getLeaseToken()) && j.getLeaseExpiresAt().isAfter(clock.instant()) && invalidReason(j)==null;
        var p=preferences.findById(j.getPatientId()).orElse(null);
        valid = valid && p!=null && Objects.equals(d.phone(),p.getPhone()) && (anyTime(j) || CallingWindow.contains(clock.instant(),p));
        if (!valid && d.token().equals(j.getLeaseToken()) && "DISPATCHING".equals(j.getState())) {
            j.setState("CANCELLED"); j.setCancellationReason("DISPATCH_RECHECK_FAILED");
            var a=attempts.findById(d.attemptId()).orElseThrow(); a.setEndedAt(clock.instant()); a.setTransportStatus("CANCELLED");
        }
        return valid;
    }

    public boolean dispatched(Dispatch d, String sid) {
        controls.lockControl(); var j=jobs.findById(d.jobId()).orElseThrow(); var a=attempts.findById(d.attemptId()).orElseThrow();
        if (a.getProviderCallSid()!=null && !a.getProviderCallSid().equals(sid)) throw new IllegalStateException("Provider correlation mismatch");
        a.setProviderCallSid(sid);
        if (!d.token().equals(j.getLeaseToken())) return false;
        if ("DISPATCHING".equals(j.getState())) { j.setState("IN_PROGRESS"); j.setLeaseExpiresAt(clock.instant().plusSeconds(settings.getMaxDurationSeconds()+120)); }
        if ("CREATED".equals(a.getTransportStatus())) a.setTransportStatus("QUEUED");
        return !"CANCELLED".equals(j.getState());
    }
    public void unknown(Dispatch d) {
        unknown(d,"DISPATCH_UNCERTAIN");
    }
    public void unknown(Dispatch d, String safeCode) {
        controls.lockControl(); var j=jobs.findById(d.jobId()).orElseThrow();
        if (d.token().equals(j.getLeaseToken()) && "DISPATCHING".equals(j.getState())) {
            var attempt=attempts.findById(d.attemptId()).orElseThrow();
            attempt.setErrorCode(safeCode);
            if (providerRejected(safeCode)) {
                // A 4xx answer means no call was created: close the attempt so it stops
                // counting against the concurrency limit and blocking every later call.
                attempt.setEndedAt(clock.instant()); attempt.setTransportStatus("REJECTED");
                j.setState("EXHAUSTED"); j.setCancellationReason("PROVIDER_REJECTED");
            } else {
                j.setState("DISPATCH_UNKNOWN"); j.setCancellationReason("PROVIDER_RECONCILIATION_REQUIRED");
            }
        }
    }
    static boolean providerRejected(String safeCode) {
        return safeCode != null && safeCode.startsWith("TWILIO_HTTP_4");
    }
    boolean anyTime(CallJob j) {
        return settings.isSelfServiceAnyTime() && SelfServiceCallService.PURPOSE.equals(j.getPurpose());
    }
    public boolean isSelfService(Dispatch d) {
        return jobs.findById(d.jobId()).map(j->SelfServiceCallService.PURPOSE.equals(j.getPurpose())).orElse(false);
    }
    public void unsupported(Dispatch d) {
        controls.lockControl(); var j=jobs.findById(d.jobId()).orElseThrow();
        if (d.token().equals(j.getLeaseToken())) {
            j.setState("SKIPPED"); j.setCancellationReason("LANGUAGE_UNAVAILABLE");
            var a=attempts.findById(d.attemptId()).orElseThrow(); a.setEndedAt(clock.instant()); a.setTransportStatus("FAILED"); a.setErrorCode("LANGUAGE_UNAVAILABLE");
        }
    }
}
