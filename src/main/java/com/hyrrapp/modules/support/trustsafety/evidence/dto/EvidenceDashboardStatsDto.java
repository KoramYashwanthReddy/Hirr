package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceDashboardStatsDto {

    private long totalEvidenceItems;
    private long verifiedIntegrityItems;
    private long integrityMismatchCount;
    private long activeAccessGrants;
    private long pendingEnforcementRecommendations;
    private long executedEnforcementActions;
}

