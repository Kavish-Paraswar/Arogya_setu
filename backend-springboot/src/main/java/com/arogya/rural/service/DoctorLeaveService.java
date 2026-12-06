package com.arogya.rural.service;
import com.arogya.rural.entity.*;
import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.repository.*;
import com.arogya.rural.dto.request.LeaveRequest;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@Service @RequiredArgsConstructor @Transactional
public class DoctorLeaveService {
    private final DoctorRepository doctors;
    private final DoctorAvailabilityRepository slots;
    private final DoctorLeaveRepository leaves;
    private final AppointmentRepository appointments;
    private final NotificationRepository notifications;
    private final com.arogya.rural.voice.VoiceWorkflow voiceWorkflow;
    private final com.arogya.rural.config.ClinicTime clinicTime;
    private Doctor doctor(UserPrincipal user) {var d=doctors.findByUserId(user.getId()).orElseThrow(()->new ResourceNotFoundException("Doctor not found"));return doctors.lockById(d.getId()).orElseThrow();}
    private void valid(LeaveRequest r) {if(r.from().isBefore(clinicTime.today()) || r.to().isBefore(r.from()) || r.to().isAfter(r.from().plusYears(1))) throw new BadRequestException("Choose a future date range of at most one year");}
    private List<Appointment> affected(Doctor d,LeaveRequest r) {return appointments.findAll((root,q,cb)->cb.and(cb.equal(root.get("doctor").get("id"),d.getId()),cb.equal(root.get("status"),AppointmentStatus.BOOKED),cb.between(root.get("appointmentDate"),r.from(),r.to())));}
    public Object preview(UserPrincipal user,LeaveRequest r) {valid(r);Doctor d=doctor(user);return Map.of("slots",slots.findByDoctorIdAndAvailableDateBetween(d.getId(),r.from(),r.to()).size(),"appointments",affected(d,r).stream().map(a->Map.of("id",a.getId(),"patient",a.getPatient().getUser().getName(),"date",a.getAppointmentDate(),"time",a.getAppointmentTime())).toList());}
    public Object apply(UserPrincipal user,LeaveRequest r) {
        valid(r);Doctor d=doctor(user);ProviderGuard.requireActive(d);List<Appointment> affected=affected(d,r);
        if(!affected.isEmpty() && !r.cancelAffectedAppointments()) throw new ConflictException("Review affected bookings and explicitly confirm their cancellation");
        var existing=leaves.findByDoctorIdAndFromDateAndToDate(d.getId(),r.from(),r.to());
        if(existing.isPresent()) return Map.of("id",existing.get().getId(),"cancelledAppointments",0);
        DoctorLeave leave=new DoctorLeave();leave.setDoctor(d);leave.setFromDate(r.from());leave.setToDate(r.to());leave.setReason(r.reason().trim());leave.setCreatedBy(user.getId());leaves.save(leave);
        for(var slot:slots.findByDoctorIdAndAvailableDateBetween(d.getId(),r.from(),r.to())) {slot.setStatus("cancelled");slot.setCancellationReason(r.reason().trim());slot.setCancelledBy(user.getId());slot.setCancelledAt(java.time.LocalDateTime.now());}
        for(var a:affected) {a.setStatus(AppointmentStatus.CANCELLED);appointments.save(a);voiceWorkflow.appointmentChanged(a,true);notifications.save(new Notification(a.getPatient().getUser(),"Village visit cancelled","Your appointment #"+a.getId()+" on "+a.getAppointmentDate()+" was cancelled. "+r.reason().trim(),"appointment"));}
        return Map.of("id",leave.getId(),"cancelledAppointments",affected.size());
    }
}
