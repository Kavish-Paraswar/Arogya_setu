package com.arogya.rural.voice;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface SelfServiceCallRepository extends JpaRepository<SelfServiceCall,Long> {
    List<SelfServiceCall> findByExpiresAtBefore(Instant cutoff);
}
