package com.arogya.rural.repository;

import com.arogya.rural.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    java.util.Optional<Notification> findByDeliveryKeyAndUserId(String deliveryKey,Long userId);

    org.springframework.data.domain.Page<Notification> findByUserIdOrderByIdDesc(Long userId,org.springframework.data.domain.Pageable page);
    long countByUserIdAndReadFalse(Long userId);
    @org.springframework.data.jpa.repository.Modifying
    @Query("update Notification n set n.read=true where n.user.id=:id and n.read=false")
    int markAllRead(Long id);
    List<Notification> findByUserIdOrderByIdDesc(Long userId);
}
