package com.arogya.rural.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReportSummaryResponse {

    private Map<String, Long> appointments;
    private long totalRecords;
    private List<SpecializationReportResponse> bySpecialization;
    /** Medical records whose visit date is in the requested range; null when no range was given. */
    private Long medicalRecordsInRange;

    public ReportSummaryResponse(Map<String, Long> appointments, long totalRecords, List<SpecializationReportResponse> bySpecialization) {
        this(appointments, totalRecords, bySpecialization, null);
    }
}
