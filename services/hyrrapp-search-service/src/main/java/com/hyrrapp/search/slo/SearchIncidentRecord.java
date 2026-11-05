package com.hyrrapp.search.slo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Audit record of an operational search incident in HUSP (Module 55).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchIncidentRecord {

    private String incidentId;
    private String title;
    private SearchIncidentSeverity severity;
    private SearchIncidentState state;
    private LocalDateTime detectedAt;
    private LocalDateTime acknowledgedAt;
    private LocalDateTime resolvedAt;
    private List<String> impactedDomains;
    private String detectionSource;
    private String triggerCondition;
    private String rootCauseHypothesis;
    private String confirmedRootCause;
    private List<String> mitigationSteps;
    private boolean postMortemRequired;
    private String resolutionNotes;
}

