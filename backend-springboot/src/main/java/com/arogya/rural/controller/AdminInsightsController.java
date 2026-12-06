package com.arogya.rural.controller;

import com.arogya.rural.service.AdminInsightsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Opt-in, read-only admin insights. Each endpoint answers 404 while its feature flag is off. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminInsightsController {

    private final AdminInsightsService insights;

    @GetMapping("/insights/no-show")
    public Map<String, Object> noShow() {
        return insights.noShowRisk();
    }

    @GetMapping("/forecast/villages")
    public Map<String, Object> forecast(@RequestParam(defaultValue = "4") int weeks) {
        return insights.villageForecast(weeks);
    }

    @GetMapping("/insights/triage-trends")
    public Map<String, Object> triageTrends(@RequestParam(defaultValue = "12") int weeks) {
        return insights.triageTrends(weeks);
    }
}
