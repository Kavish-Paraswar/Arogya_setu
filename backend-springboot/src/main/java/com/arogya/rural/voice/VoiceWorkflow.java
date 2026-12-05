package com.arogya.rural.voice;

import com.arogya.rural.entity.Appointment;
import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.exception.BadRequestException;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

/** Durable job rows are the transactional outbox; no external IO occurs here. */
@Service @RequiredArgsConstructor @Transactional
public class VoiceWorkflow {
    private final CallJobRepository jobs;
    private final FollowUpTaskRepository followups;
    private final VoicePreferenceRepository preferences;
    private final VoiceSettings settings;
    private final VoiceAccess access;
    private final VoicePreferenceService audit;
    private final Clock clock;
    private final VoiceControlRepository controls;
    public static final Set<String> ACTIVE = Set.of("PENDING", "RETRY_SCHEDULED", "CLAIMED", "DISPATCHING", "IN_PROGRESS", "DISPATCH_UNKNOWN");

    public static String fingerprint(Appointment a) {
        return a.getAppointmentDate()+"T"+a.getAppointmentTime()+":"+a.getStatus()+":"+a.getDoctor().getId();
    }
    public void appointmentChanged(Appointment appointment, boolean leave) {
        var previous = jobs.findByAppointmentId(appointment.getId());
        String fp = fingerprint(appointment);
        // Exact duplicate domain events do not supersede an already scheduled reminder.
        if (!leave && previous.stream().anyMatch(j -> fp.equals(j.getAppointmentFingerprint()) && ACTIVE.contains(j.getState()))) return;
        for (var job : previous) if (ACTIVE.contains(job.getState())) {
            job.setState("CANCELLED"); job.setCancellationReason("APPOINTMENT_CHANGED");
        }
        if (!leave && appointment.getStatus() != AppointmentStatus.BOOKED) return;
        Instant appointmentAt = appointment.getAppointmentDate().atTime(appointment.getAppointmentTime())
                .atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        Instant scheduled = leave ? clock.instant() : appointmentAt.minus(Duration.ofHours(settings.getReminderHours()));
        if (scheduled.isBefore(clock.instant())) scheduled = clock.instant();
        CallJob job = newJob(appointment.getPatient().getId(), appointment.getDoctor().getId(),
                leave ? "DOCTOR_LEAVE_NOTIFICATION" : "APPOINTMENT_REMINDER", scheduled,
                leave ? clock.instant().plus(Duration.ofDays(2)) : appointmentAt);
        job.setAppointmentId(appointment.getId()); job.setAppointmentFingerprint(fp);
        job.setDeduplicationKey("appointment:"+appointment.getId()+":"+UUID.randomUUID());
        jobs.save(job);
    }
    public FollowUpTask createFollowup(Long patientId, Long doctorId, Long actorId, LocalDate date, String message) {
        return createFollowup(patientId,doctorId,actorId,date,message,null,null);
    }
    public FollowUpTask createFollowup(Long patientId, Long doctorId, Long actorId, LocalDate date, String message, Long appointmentId, Long recordId) {
        controls.lockControl(); // Also serializes the caller's notification insert until its transaction commits.
        String approvalKey;
        try {
            approvalKey=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest((patientId+":"+doctorId+":"+date+":"+appointmentId+":"+recordId+":"+message).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch(java.security.NoSuchAlgorithmException e) {throw new IllegalStateException(e);}
        var existing=followups.findByApprovalKey(approvalKey);if(existing.isPresent()) return existing.get();
        var p = preferences.findById(patientId).orElseGet(VoicePreference::new);
        Instant due = date.atTime(p.getWindowStart()).atZone(ZoneId.of(p.getTimezone())).toInstant();
        var task = new FollowUpTask(); task.setPatientId(patientId); task.setDoctorId(doctorId);
        task.setCreatedBy(actorId); task.setDueAt(due); task.setApprovedMessage(message); task.setCreatedAt(clock.instant());
        task.setApprovalKey(approvalKey);task.setSourceAppointmentId(appointmentId);task.setSourceMedicalRecordId(recordId);
        followups.save(task);
        var job = newJob(patientId, doctorId, "FOLLOW_UP_REMINDER", due.isBefore(clock.instant()) ? clock.instant() : due,
                due.plus(Duration.ofDays(3)));
        job.setFollowUpTaskId(task.getId()); job.setDeduplicationKey("followup:"+task.getId()); jobs.save(job);
        audit.log(patientId, actorId, "FOLLOWUP_APPROVED", task.getId().toString());
        return task;
    }
    public void finishFollowup(UserPrincipal user, Long id, String status) {
        var task = followups.findById(id).orElseThrow(() -> new BadRequestException("Follow-up not found"));
        access.requirePatientScope(user, task.getPatientId());
        if (user.getRole() == com.arogya.rural.enums.Role.PATIENT) throw new org.springframework.security.access.AccessDeniedException("Doctor or admin required");
        if (!Set.of("COMPLETED", "CANCELLED").contains(status)) throw new BadRequestException("Invalid follow-up transition");
        if (Set.of("COMPLETED", "CANCELLED").contains(task.getStatus())) return;
        task.setStatus(status);
        for (var job : jobs.findByFollowUpTaskId(id)) if (ACTIVE.contains(job.getState())) { job.setState("CANCELLED"); job.setCancellationReason("FOLLOWUP_"+status); }
        audit.log(task.getPatientId(), user.getId(), "FOLLOWUP_"+status, id.toString());
    }
    private CallJob newJob(Long patient, Long doctor, String purpose, Instant scheduled, Instant expires) {
        var job = new CallJob(); job.setPatientId(patient); job.setDoctorId(doctor); job.setPurpose(purpose);
        job.setExecutionMode(settings.getProvider()); job.setScheduledAt(scheduled); job.setExpiresAt(expires);
        job.setMaxAttempts(settings.getMaxAttempts()); job.setCreatedAt(clock.instant()); return job;
    }
}
