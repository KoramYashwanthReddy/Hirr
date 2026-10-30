package com.hyrrapp.modules.recruitment.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Standard Subject Access Request (DSAR) export payload.
 * Strictly excludes internal recruiter evaluations, notes, deliberations, salary benchmarks, and sensitive company keys.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateDataExportDto {
    private Long candidateId;
    private String candidateEmail;
    private String candidateName;
    private LocalDateTime exportedAt;
    private String exportScope;
    private List<Map<String, Object>> applications;
    private List<Map<String, Object>> communications;
    private List<Map<String, Object>> preHireSubmissions;
    private List<Map<String, Object>> acceptedOffers;
    private Map<String, Object> complianceMetadata;
}

