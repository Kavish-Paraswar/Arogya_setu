package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface VoiceTurnRepository extends JpaRepository<VoiceTurn,Long> {
    Optional<VoiceTurn> findByAttemptIdAndStepNumber(Long attemptId,int stepNumber);
    void deleteByAttemptId(Long attemptId);
}
