package com.arogya.rural.repository;

import com.arogya.rural.entity.TriageEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TriageEventRepository extends JpaRepository<TriageEvent, Long> {

    List<TriageEvent> findByEventDateBetween(LocalDate from, LocalDate to);
}
