package com.arogya.rural.controller;

import com.arogya.rural.repository.SpecializationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Public list of doctor specializations, used by registration and the doctor directory. */
@RestController
@RequestMapping("/api/specializations")
@RequiredArgsConstructor
public class SpecializationController {

    private final SpecializationRepository specializations;

    @GetMapping
    public List<Map<String, Object>> list() {
        return specializations.findAllOrdered().stream()
                .<Map<String, Object>>map(specialization -> Map.of("id", specialization.getId(), "name", specialization.getName()))
                .toList();
    }
}
