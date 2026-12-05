package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.JpaRepository;
public interface VoiceAuditRepository extends JpaRepository<VoiceAudit, Long> {
    java.util.List<VoiceAudit> findByCreatedAtBeforeOrderByCreatedAtAsc(java.time.Instant cutoff,org.springframework.data.domain.Pageable page);
}
