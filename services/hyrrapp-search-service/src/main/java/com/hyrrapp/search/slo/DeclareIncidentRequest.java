package com.hyrrapp.search.slo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload for manually declaring an operational incident (Module 55).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeclareIncidentRequest {
    private String title;
    private SearchIncidentSeverity severity;
    private List<String> impactedDomains;
    private String triggerCondition;
    private String rootCauseHypothesis;
    private List<String> immediateMitigationSteps;
}

