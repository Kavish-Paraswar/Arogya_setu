package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.*;
public interface VoiceCallbackRepository extends JpaRepository<VoiceCallback, Long>, JpaSpecificationExecutor<VoiceCallback> {
    java.util.Optional<VoiceCallback> findByAttemptId(Long attemptId);
}

