package com.hyrrapp.common.closure.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductionAcceptanceScorecardDto {
    private String domainId;
    private String name;
    private String requiredEvidence;
    private String status; // PASS, FAIL, BLOCKED, NOT_RUN, NOT_APPLICABLE
    private String blockingIssues;
}

