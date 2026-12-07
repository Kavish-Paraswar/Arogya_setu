package com.arogya.rural.repository;
import com.arogya.rural.entity.DoctorVerificationDocument;
import org.springframework.data.jpa.repository.*;
public interface DoctorVerificationDocumentRepository extends JpaRepository<DoctorVerificationDocument,Long>, JpaSpecificationExecutor<DoctorVerificationDocument> { java.util.List<DoctorVerificationDocument> findByDoctorId(Long doctorId);
 boolean existsByDoctorIdAndDocumentType(Long doctorId, String documentType); }
