package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.*;
public interface CallAttemptRepository extends JpaRepository<CallAttempt, Long>, JpaSpecificationExecutor<CallAttempt> {
    java.util.Optional<CallAttempt> findByCorrelation(String correlation);
    java.util.List<CallAttempt> findByJobIdOrderByIdDesc(Long jobId);
    long countByPatientIdAndStartedAtAfter(Long patientId, java.time.Instant after);
    long countByEndedAtIsNull();
}

