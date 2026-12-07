package com.arogya.rural.repository;

import com.arogya.rural.entity.MedicalRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<MedicalRecord> {

    @Query("""
            select distinct r from MedicalRecord r
            join fetch r.doctor d
            join fetch d.user
            join fetch d.specialization
            join fetch r.patient p
            join fetch p.user
            where (:patientId is null or p.id = :patientId)
              and (:doctorId is null or d.id = :doctorId)
              and (cast(:date as LocalDate) is null or r.visitDate = :date)
              and (
                    cast(:queryText as String) is null
                    or lower(r.diagnosis) like lower(concat('%', cast(:queryText as String), '%'))
                    or lower(coalesce(r.treatment, '')) like lower(concat('%', cast(:queryText as String), '%'))
                    or lower(coalesce(r.notes, '')) like lower(concat('%', cast(:queryText as String), '%'))
                  )
            order by r.visitDate desc
            """)
    List<MedicalRecord> search(Long patientId, Long doctorId, LocalDate date, String queryText);

    @Query("""
            select r from MedicalRecord r
            join fetch r.doctor d
            join fetch d.user
            join fetch d.specialization
            join fetch r.patient p
            join fetch p.user
            where r.id = :id
            """)
    Optional<MedicalRecord> findByIdWithDetails(Long id);

    boolean existsByDoctorIdAndPatientId(Long doctorId, Long patientId);

    long countByVisitDateBetween(java.time.LocalDate from, java.time.LocalDate to);

    long countByVisitDateGreaterThanEqual(java.time.LocalDate from);

    long countByVisitDateLessThanEqual(java.time.LocalDate to);
}
