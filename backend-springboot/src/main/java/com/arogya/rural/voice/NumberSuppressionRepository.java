package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.*;
public interface NumberSuppressionRepository extends JpaRepository<NumberSuppression, Long>, JpaSpecificationExecutor<NumberSuppression> {
    java.util.Optional<NumberSuppression> findByPhone(String phone);
    boolean existsByPhone(String phone);
}

