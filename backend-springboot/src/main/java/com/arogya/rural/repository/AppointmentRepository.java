package com.arogya.rural.repository;

import com.arogya.rural.entity.Appointment;
import com.arogya.rural.enums.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Appointment> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.doctor.id=:doctorId and a.appointmentDate=:date and a.appointmentTime=:time and a.status=:status")
    List<Appointment> lockSlotBookings(Long doctorId, LocalDate date, LocalTime time, AppointmentStatus status);
    @Query("select a.doctor.id from Appointment a where a.id=:id")
    java.util.Optional<Long> findDoctorId(Long id);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id=:id")
    java.util.Optional<Appointment> lockById(Long id);


    @Query("""
            select a from Appointment a
            join fetch a.doctor d
            join fetch d.user
            join fetch d.specialization
            join fetch a.patient p
            join fetch p.user
            where (cast(:status as String) is null or a.status = :status)
              and (cast(:date as LocalDate) is null or a.appointmentDate = :date)
              and (:doctorId is null or d.id = :doctorId)
              and (:patientId is null or p.id = :patientId)
            order by a.appointmentDate desc, a.appointmentTime asc
            """)
    List<Appointment> search(AppointmentStatus status, LocalDate date, Long doctorId, Long patientId);

    @Query("""
            select a from Appointment a
            join fetch a.doctor d
            join fetch d.user
            join fetch d.specialization
            join fetch a.patient p
            join fetch p.user
            where a.id = :id
            """)
    Optional<Appointment> findByIdWithDetails(Long id);

    boolean existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatus(
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            AppointmentStatus status
    );

    boolean existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusAndIdNot(
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            AppointmentStatus status,
            Long id
    );

    @Query("""
            select a from Appointment a
            where a.status = :status
              and a.doctor.id in :doctorIds
              and a.appointmentDate in :dates
            """)
    List<Appointment> findBookedAppointmentsForSlots(
            AppointmentStatus status,
            Collection<Long> doctorIds,
            Collection<LocalDate> dates
    );

    long countByStatus(AppointmentStatus status);

    long countByStatusAndAppointmentDateBetween(AppointmentStatus status, LocalDate from, LocalDate to);

    long countByStatusAndAppointmentDateGreaterThanEqual(AppointmentStatus status, LocalDate from);

    long countByStatusAndAppointmentDateLessThanEqual(AppointmentStatus status, LocalDate to);

    boolean existsByDoctorIdAndPatientId(Long doctorId, Long patientId);

    /** Appointments in a date range with doctor, specialization and patient loaded, for admin insights. */
    @Query("""
            select a from Appointment a
            join fetch a.doctor d
            join fetch d.user
            left join fetch d.specialization
            join fetch a.patient
            where a.appointmentDate between :from and :to
            order by a.appointmentDate asc, a.appointmentTime asc, a.id asc
            """)
    List<Appointment> findForInsights(LocalDate from, LocalDate to);
}
