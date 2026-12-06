package com.arogya.rural.controller;

import com.arogya.rural.dto.request.AiExplainRequest;
import com.arogya.rural.dto.response.AiExplainResponse;
import com.arogya.rural.dto.response.PreVisitSummaryResponse;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.service.AiInsightsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Opt-in AI helpers. Each endpoint answers 404 while its feature flag is off. */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiInsightsController {

    private final AiInsightsService insights;

    @PostMapping("/explain")
    public AiExplainResponse explain(@AuthenticationPrincipal UserPrincipal currentUser,
                                     @Valid @RequestBody AiExplainRequest request) {
        return insights.explain(currentUser, request);
    }

    @GetMapping("/appointments/{appointmentId}/summary")
    public PreVisitSummaryResponse summary(@AuthenticationPrincipal UserPrincipal currentUser,
                                           @PathVariable Long appointmentId) {
        return insights.preVisitSummary(currentUser, appointmentId);
    }
}
