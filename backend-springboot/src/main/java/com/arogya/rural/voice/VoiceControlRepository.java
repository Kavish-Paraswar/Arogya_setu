package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.*;
public interface VoiceControlRepository extends JpaRepository<VoiceControl, Long>, JpaSpecificationExecutor<VoiceControl> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from VoiceControl c where c.id=1")
    java.util.Optional<VoiceControl> lockControl();
}

