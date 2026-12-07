package com.arogya.rural.controller;

import com.arogya.rural.config.FeatureFlags;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Which opt-in features are switched on, so the frontend can show or hide them. */
@RestController
@RequestMapping("/api/features")
@RequiredArgsConstructor
public class FeatureController {

    private final FeatureFlags flags;

    @GetMapping
    public Map<String, Boolean> features() {
        return flags.asMap();
    }
}
