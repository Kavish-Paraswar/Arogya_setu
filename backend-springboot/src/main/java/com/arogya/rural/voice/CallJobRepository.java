package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.*;
public interface CallJobRepository extends JpaRepository<CallJob, Long>, JpaSpecificationExecutor<CallJob> {
    java.util.List<CallJob> findByAppointmentId(Long appointmentId);
    java.util.List<CallJob> findByFollowUpTaskId(Long followUpTaskId);
    boolean existsByDeduplicationKey(String key);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select j from CallJob j where j.id=:id")
    java.util.Optional<CallJob> lockById(Long id);
}

