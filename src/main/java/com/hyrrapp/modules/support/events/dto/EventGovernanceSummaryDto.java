package com.hyrrapp.modules.support.events.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventGovernanceSummaryDto {
    private String selectedStrategy;
    private String rationale;
    private String envelopeStandard;
    private int totalEvents;
    private int implementedEvents;
    private int plannedEvents;
    private Map<String, Integer> eventsByDomain;
    private Map<String, Integer> eventsBySensitivity;
    private List<String> governancePolicies;
}

