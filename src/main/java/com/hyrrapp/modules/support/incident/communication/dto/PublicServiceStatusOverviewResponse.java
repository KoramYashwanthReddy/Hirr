package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicServiceStatusOverviewResponse {

    private String overallSystemStatus; // OPERATIONAL, DEGRADED, OUTAGE
    private String overallStatusMessage;
    private LocalDateTime generatedAt;
    private List<PublicIncidentAdvisoryResponse.PublicServiceStatusItem> services;
    private List<PublicIncidentAdvisoryResponse> activeAdvisories;
    private List<PublicIncidentAdvisoryResponse> recentResolvedAdvisories;
}

