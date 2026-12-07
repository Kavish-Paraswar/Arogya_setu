package com.arogya.rural.service;

import com.arogya.rural.dto.request.CreateAppointmentRequest;
import com.arogya.rural.dto.request.UpdateAppointmentRequest;
import com.arogya.rural.dto.response.AppointmentResponse;
import com.arogya.rural.entity.Appointment;
import com.arogya.rural.entity.Doctor;
import com.arogya.rural.entity.Notification;
import com.arogya.rural.entity.Patient;
import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.enums.Role;
import com.arogya.rural.exception.BadRequestException;
import com.arogya.rural.exception.ConflictException;
import com.arogya.rural.exception.ResourceNotFoundException;
import com.arogya.rural.mapper.ResponseMapper;
import com.arogya.rural.repository.AppointmentRepository;
import com.arogya.rural.repository.DoctorAvailabilityRepository;
import com.arogya.rural.repository.DoctorRepository;
import com.arogya.rural.repository.NotificationRepository;
import com.arogya.rural.repository.PatientRepository;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorAvailabilityRepository availabilityRepository;
    private final NotificationRepository notificationRepository;
    private final ResponseMapper responseMapper;
    private final InvoiceService invoiceService;
    private final com.arogya.rural.voice.VoiceWorkflow voiceWorkflow;
    private final com.arogya.rural.config.ClinicTime clinicTime;

    @Transactional(readOnly = true)
    public List<AppointmentResponse> listAppointments(
            UserPrincipal currentUser,
            String status,
            LocalDate date,
            Long doctorId,
            Long patientId
    ) {
        AppointmentStatus parsedStatus = parseStatusOrNull(status);
        Long scopedDoctorId = doctorId;
        Long scopedPatientId = patientId;

        if (currentUser.getRole() == Role.PATIENT) {
            Patient patient = patientRepository.findByUserId(currentUser.getId()).orElse(null);
            if (patient == null) {
                return List.of();
            }
            scopedPatientId = patient.getId();
        } else if (currentUser.getRole() == Role.DOCTOR) {
            Doctor doctor = doctorRepository.findByUserId(currentUser.getId()).orElse(null);
            if (doctor == null) {
                return List.of();
            }
            scopedDoctorId = doctor.getId();
        }

        return appointmentRepository.search(parsedStatus, date, scopedDoctorId, scopedPatientId)
                .stream()
                .map(responseMapper::toAppointmentResponse)
                .toList();
    }

    @Transactional
    public AppointmentResponse bookAppointment(UserPrincipal currentUser, CreateAppointmentRequest request) {
        if (currentUser.getRole() == Role.DOCTOR) {
            throw new AccessDeniedException("Doctors cannot book patient appointments from this endpoint");
        }

        Long patientId = resolvePatientIdForBooking(currentUser, request.getPatientId());
        Long doctorId = request.getDoctorId();
        LocalDate appointmentDate = request.getAppointmentDate();
        LocalTime appointmentTime = request.getAppointmentTime();

        if (patientId == null || doctorId == null || appointmentDate == null || appointmentTime == null) {
            throw new BadRequestException("Missing fields");
        }
        if (!java.time.LocalDateTime.of(appointmentDate, appointmentTime).isAfter(clinicTime.now())) {
            throw new BadRequestException("Appointment date cannot be in the past");
        }

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        Doctor doctor = doctorRepository.lockById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        ProviderGuard.requireActive(doctor);

        if (!"active".equals(patient.getUser().getAccountStatus())) throw new AccessDeniedException("Patient account is suspended");
        ensureSlotIsAvailable(doctorId, appointmentDate, appointmentTime);
        ensureSlotIsNotBooked(doctorId, appointmentDate, appointmentTime);

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(appointmentDate);
        appointment.setAppointmentTime(appointmentTime);
        appointment.setReason(request.getReason());
        appointment.setStatus(AppointmentStatus.BOOKED);
        snapshotLocation(appointment);

        Appointment saved = appointmentRepository.save(appointment);
        voiceWorkflow.appointmentChanged(saved, false);
        createBookingNotifications(patient, doctor, appointmentDate, appointmentTime);

        return appointmentRepository.findByIdWithDetails(saved.getId())
                .map(responseMapper::toAppointmentResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
    }

    @Transactional
    public AppointmentResponse updateAppointment(UserPrincipal currentUser, Long appointmentId, UpdateAppointmentRequest request) {
        Appointment appointment = lockAppointment(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Not found"));
        ensureCanAccessAppointment(currentUser, appointment);

        if (currentUser.getRole() == Role.DOCTOR) ProviderGuard.requireActive(appointment.getDoctor());
        AppointmentStatus requestedStatus = parseStatusStrict(request.getStatus());
        if (currentUser.getRole() == Role.PATIENT
                && requestedStatus != null
                && requestedStatus != AppointmentStatus.CANCELLED) {
            throw new AccessDeniedException("Patients can only cancel appointments");
        }

        LocalDate nextDate = request.getAppointmentDate() == null
                ? appointment.getAppointmentDate()
                : request.getAppointmentDate();
        LocalTime nextTime = request.getAppointmentTime() == null
                ? appointment.getAppointmentTime()
                : request.getAppointmentTime();
        AppointmentStatus nextStatus = requestedStatus == null
                ? appointment.getStatus()
                : requestedStatus;

        if ((request.getAppointmentDate()!=null || request.getAppointmentTime()!=null) && !java.time.LocalDateTime.of(nextDate,nextTime).isAfter(clinicTime.now())) {
            throw new BadRequestException("Appointment date cannot be in the past");
        }
        if ((request.getAppointmentDate() != null || request.getAppointmentTime() != null)
                && nextStatus == AppointmentStatus.BOOKED) {
            ensureSlotIsAvailable(appointment.getDoctor().getId(), nextDate, nextTime);
            ensureSlotIsNotBookedExceptCurrent(appointment.getDoctor().getId(), nextDate, nextTime, appointment.getId());
        }

        if (appointment.getStatus()!=AppointmentStatus.BOOKED && (request.getAppointmentDate()!=null || request.getAppointmentTime()!=null || request.getReason()!=null)) throw new ConflictException("Finished appointments cannot be edited");
        boolean changed=nextStatus!=appointment.getStatus() || !nextDate.equals(appointment.getAppointmentDate()) || !nextTime.equals(appointment.getAppointmentTime());
        if (nextStatus == AppointmentStatus.BOOKED) ProviderGuard.requireActive(appointment.getDoctor());
        if (appointment.getStatus() != AppointmentStatus.BOOKED && nextStatus != appointment.getStatus()) throw new ConflictException("Completed or cancelled appointments cannot be reopened");
        if (requestedStatus != null) {
            appointment.setStatus(requestedStatus);
        }
        if (request.getAppointmentDate() != null) {
            appointment.setAppointmentDate(request.getAppointmentDate());
        }
        if (request.getAppointmentTime() != null) {
            appointment.setAppointmentTime(request.getAppointmentTime());
        }
        if (request.getReason() != null) {
            appointment.setReason(request.getReason());
        }

        if (request.getAppointmentDate() != null || request.getAppointmentTime() != null) snapshotLocation(appointment);
        Appointment saved = appointmentRepository.saveAndFlush(appointment);
        if(changed) { notifyChange(saved); voiceWorkflow.appointmentChanged(saved, false); }
        if (saved.getStatus() == AppointmentStatus.COMPLETED) invoiceService.ensureInvoice(saved);
        return appointmentRepository.findByIdWithDetails(saved.getId())
                .map(responseMapper::toAppointmentResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
    }

    @Transactional
    public void deleteAppointment(UserPrincipal currentUser, Long appointmentId) {
        Appointment appointment = lockAppointment(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Not found"));

        if (currentUser.getRole() == Role.PATIENT) {
            Patient patient = patientRepository.findByUserId(currentUser.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Not found"));
            if (!appointment.getPatient().getId().equals(patient.getId())) {
                throw new ResourceNotFoundException("Not found");
            }
        } else if (currentUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only patients can delete their appointments");
        }

        if (appointment.getStatus() == AppointmentStatus.COMPLETED) throw new ConflictException("Completed appointments are retained");
        if(appointment.getStatus()!=AppointmentStatus.CANCELLED) { appointment.setStatus(AppointmentStatus.CANCELLED); appointmentRepository.saveAndFlush(appointment); notifyChange(appointment); voiceWorkflow.appointmentChanged(appointment, false); }
    }

    private java.util.Optional<Appointment> lockAppointment(Long id) {
        Long doctorId=appointmentRepository.findDoctorId(id).orElseThrow(()->new ResourceNotFoundException("Appointment not found"));
        doctorRepository.lockById(doctorId).orElseThrow(()->new ResourceNotFoundException("Doctor not found"));
        return appointmentRepository.lockById(id);
    }
    private void notifyChange(Appointment a) {
        String message="Appointment #"+a.getId()+" is "+a.getStatus().getValue()+" for "+a.getAppointmentDate()+" at "+a.getAppointmentTime();
        notificationRepository.saveAll(List.of(new Notification(a.getPatient().getUser(),"Appointment updated",message,"appointment"),new Notification(a.getDoctor().getUser(),"Appointment updated",message,"appointment")));
    }

    private void snapshotLocation(Appointment appointment) {
        var slot = availabilityRepository.findByDoctorIdAndAvailableDateAndStartTime(appointment.getDoctor().getId(), appointment.getAppointmentDate(), appointment.getAppointmentTime())
                .orElseThrow(() -> new BadRequestException("Selected schedule is unavailable"));
        appointment.setState(slot.getState()); appointment.setDistrict(slot.getDistrict()); appointment.setTaluka(slot.getTaluka()); appointment.setVillage(slot.getVillage());
    }

    private Long resolvePatientIdForBooking(UserPrincipal currentUser, Long requestedPatientId) {
        if (currentUser.getRole() != Role.PATIENT) {
            return requestedPatientId;
        }

        Patient patient = patientRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new BadRequestException("Patient profile not found"));
        if (requestedPatientId != null && !requestedPatientId.equals(patient.getId())) {
            throw new AccessDeniedException("Cannot book for another patient");
        }
        return patient.getId();
    }

    private void ensureCanAccessAppointment(UserPrincipal currentUser, Appointment appointment) {
        if (currentUser.getRole() == Role.PATIENT) {
            Patient patient = patientRepository.findByUserId(currentUser.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Not found"));
            if (!appointment.getPatient().getId().equals(patient.getId())) {
                throw new ResourceNotFoundException("Not found");
            }
        }

        if (currentUser.getRole() == Role.DOCTOR) {
            Doctor doctor = doctorRepository.findByUserId(currentUser.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Not found"));
            if (!appointment.getDoctor().getId().equals(doctor.getId())) {
                throw new ResourceNotFoundException("Not found");
            }
        }
    }

    private void ensureSlotIsAvailable(Long doctorId, LocalDate appointmentDate, LocalTime appointmentTime) {
        var slot=availabilityRepository.findByDoctorIdAndAvailableDateAndStartTime(doctorId,appointmentDate,appointmentTime)
            .orElseThrow(()->new BadRequestException("Selected slot is not available for this doctor"));
        if(!"available".equals(slot.getStatus())) throw new ConflictException("This visit has been cancelled");

    }

    private void ensureSlotIsNotBooked(Long doctorId, LocalDate appointmentDate, LocalTime appointmentTime) {
        boolean booked = appointmentRepository.existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatus(
                doctorId,
                appointmentDate,
                appointmentTime,
                AppointmentStatus.BOOKED
        );
        if (booked) {
            throw new ConflictException("Doctor already has a booked appointment in this slot");
        }
    }

    private void ensureSlotIsNotBookedExceptCurrent(
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            Long appointmentId
    ) {
        boolean booked = appointmentRepository.existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusAndIdNot(
                doctorId,
                appointmentDate,
                appointmentTime,
                AppointmentStatus.BOOKED,
                appointmentId
        );
        if (booked) {
            throw new ConflictException("Doctor already has a booked appointment in this slot");
        }
    }

    private void createBookingNotifications(Patient patient, Doctor doctor, LocalDate date, LocalTime time) {
        notificationRepository.saveAll(List.of(
                new Notification(
                        patient.getUser(),
                        "Appointment booked",
                        "Your appointment is booked for " + date + " at " + time,
                        "appointment"
                ),
                new Notification(
                        doctor.getUser(),
                        "New appointment",
                        "A patient appointment is booked for " + date + " at " + time,
                        "appointment"
                )
        ));
    }

    private AppointmentStatus parseStatusOrNull(String status) {
        if (status == null || status.isBlank() || "all".equalsIgnoreCase(status)) {
            return null;
        }

        try {
            return AppointmentStatus.fromValue(status);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private AppointmentStatus parseStatusStrict(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return AppointmentStatus.fromValue(status);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Invalid appointment status");
        }
    }
}
