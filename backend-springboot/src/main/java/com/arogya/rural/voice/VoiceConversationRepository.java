package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface VoiceConversationRepository extends JpaRepository<VoiceConversation,String> {
    Optional<VoiceConversation> findByTokenHash(String tokenHash);
    Optional<VoiceConversation> findByAttemptId(Long attemptId);
    java.util.List<VoiceConversation> findByExpiresAtBeforeOrderByExpiresAtAsc(java.time.Instant cutoff,org.springframework.data.domain.Pageable page);
}
