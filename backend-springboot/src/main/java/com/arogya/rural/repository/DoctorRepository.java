package com.arogya.rural.repository;

import com.arogya.rural.entity.Doctor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Doctor> {

    Optional<Doctor> findByUserId(Long userId);

    @Query("""
            select d from Doctor d
            join fetch d.user
            join fetch d.specialization
            where d.verificationStatus = 'verified' and d.user.accountStatus = 'active' and (:specializationId is null or d.specialization.id = :specializationId)
            order by d.user.name asc
            """)
    List<Doctor> findForListing(Long specializationId);

    @Query("select d from Doctor d join fetch d.user join fetch d.specialization where d.id = :id")
    Optional<Doctor> findByIdWithDetails(Long id);

    @Query("select d from Doctor d join fetch d.user join fetch d.specialization where d.user.id = :userId")
    Optional<Doctor> findByUserIdWithDetails(Long userId);

    boolean existsByMedicalCouncilNameIgnoreCaseAndMedicalCouncilRegistrationNumberIgnoreCaseAndIdNot(String council, String number, Long id);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id=:id")
    Optional<Doctor> lockById(Long id);
    long countBySpecializationId(Long specializationId);
}
