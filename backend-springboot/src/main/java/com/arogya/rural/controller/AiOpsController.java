package com.arogya.rural.controller;

import com.arogya.rural.service.AiOpsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AiOpsController {

    private final AiOpsService ops;

    /** Admin-only: AI configuration on both sides, last call outcomes, and optionally a live Gemini probe. */
    @GetMapping("/api/admin/ai/status")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> status(@RequestParam(defaultValue = "false") boolean probe) {
        return ops.status(probe);
    }

    /** Any signed-in user: wakes the AI service in the background when an AI screen opens. */
    @PostMapping("/api/ai/warmup")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> warmup() {
        return Map.of("warmup", ops.warmup());
    }
}
