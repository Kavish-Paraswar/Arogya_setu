package com.arogya.rural.voice;

import com.arogya.rural.exception.BadRequestException;
import com.arogya.rural.security.UserPrincipal;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional
public class VoicePreferenceService {
    private final VoicePreferenceRepository preferences;
    private final VoiceAuditRepository audit;
    private final VoiceAccess access;
    private final VoiceSettings settings;
    private final Clock clock;
    private final CallJobRepository jobs;
    private final VoiceControlRepository controls;

    public record Update(@NotBlank @Size(max=40) String phone, @NotBlank String language,
                         @NotBlank String timezone, @NotNull LocalTime windowStart,
                         @NotNull LocalTime windowEnd, boolean consent) {}

    public VoicePreference get(UserPrincipal user) {
        Long id = access.patient(user);
        return preferences.findById(id).orElseGet(() -> { var p = new VoicePreference(); p.setPatientId(id); return p; });
    }
    public VoicePreference update(UserPrincipal user, Update request) {
        controls.lockControl();
        VoicePreference p = get(user);
        String phone = normalize(request.phone());
        if (!Set.of("en", "hi", "mr").contains(request.language())) throw new BadRequestException("Unsupported language");
        try { ZoneId.of(request.timezone()); } catch (DateTimeException e) { throw new BadRequestException("Invalid timezone"); }
        if (request.windowStart().equals(request.windowEnd())) throw new BadRequestException("Calling window must have different start and end times");
        boolean changed = !Objects.equals(p.getPhone(), phone);
        if (changed) { p.setVerifiedAt(null); p.setVerificationMethod(null); p.setConsent(false); }
        boolean newConsent = request.consent() && !p.isConsent();
        p.setPhone(phone); p.setLanguage(request.language()); p.setTimezone(request.timezone());
        p.setWindowStart(request.windowStart()); p.setWindowEnd(request.windowEnd());
        p.setConsent(request.consent()); p.setUpdatedAt(clock.instant());
        if (newConsent) {
            p.setConsentAt(clock.instant()); p.setConsentSource("authenticated-preferences-form");
            p.setConsentVersion("voice-v1"); p.setOptedOutAt(null);
        }
        if (!request.consent()) p.setOptedOutAt(clock.instant());
        if (changed || !request.consent()) {
            for (var job : jobs.findAll((r,q,b) -> b.and(b.equal(r.get("patientId"),p.getPatientId()),r.get("state").in(VoiceWorkflow.ACTIVE)))) {
                job.setState("CANCELLED"); job.setCancellationReason(changed?"CONTACT_CHANGED":"OPTED_OUT");
            }
        }
        log(p.getPatientId(), user.getId(), request.consent() ? "PREFERENCES_CONSENT_RECORDED" : "OPTED_OUT", "voice-v1");
        return preferences.save(p);
    }
    public VoicePreference simulateVerification(UserPrincipal user) {
        if (!settings.simulationAllowed()) throw new AccessDeniedException("Development simulation is disabled");
        VoicePreference p = get(user);
        if (p.getPhone() == null) throw new BadRequestException("Save a valid phone number first");
        p.setVerifiedAt(clock.instant()); p.setVerificationMethod("SIMULATED"); p.setUpdatedAt(clock.instant());
        log(p.getPatientId(), user.getId(), "SIMULATED_VERIFICATION", "development-only");
        return preferences.save(p);
    }
    public VoicePreference verifyByAdmin(UserPrincipal user, Long patientId, String evidence) {
        access.admin(user);
        if (evidence == null || evidence.trim().length() < 10 || evidence.length() > 200)
            throw new BadRequestException("Provide a 10-200 character non-sensitive verification evidence reference");
        var p = preferences.findById(patientId).orElseThrow(() -> new BadRequestException("Patient must save contact preferences first"));
        p.setVerifiedAt(clock.instant()); p.setVerificationMethod("STAFF_ATTESTED"); p.setUpdatedAt(clock.instant());
        log(patientId, user.getId(), "CONTACT_VERIFIED_BY_ADMIN", evidence.trim());
        return preferences.save(p);
    }
    public void log(Long patientId, Long actorId, String action, String reference) {
        var event = new VoiceAudit(); event.setPatientId(patientId); event.setActorId(actorId);
        event.setAction(action); event.setReference(reference); event.setCreatedAt(clock.instant()); audit.save(event);
    }
    public static String normalize(String value) {
        if (value == null || !value.trim().startsWith("+")) throw new BadRequestException("Include the international country code, for example +91");
        try {
            var util = PhoneNumberUtil.getInstance(); var number = util.parse(value, null);
            if (!util.isValidNumber(number) || number.hasExtension()) throw new IllegalArgumentException();
            return util.format(number, PhoneNumberUtil.PhoneNumberFormat.E164);
        } catch (Exception e) { throw new BadRequestException("Invalid international phone number"); }
    }
}
