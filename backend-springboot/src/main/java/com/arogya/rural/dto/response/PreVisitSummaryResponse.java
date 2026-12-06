package com.arogya.rural.dto.response;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** AI-assisted history summary for a doctor before a visit. Advisory only; the records are the source of truth. */
@Getter
@Setter
@NoArgsConstructor
public class PreVisitSummaryResponse {

    private List<String> bullets = new ArrayList<>();
    private List<MedicalRecordQaSourceResponse> sources = new ArrayList<>();
    /** "ai", "fallback" (deterministic list of recent entries) or "none" (no records yet). */
    private String generatedBy = "none";
}
