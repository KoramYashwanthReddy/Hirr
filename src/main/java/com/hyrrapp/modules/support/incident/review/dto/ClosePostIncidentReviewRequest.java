package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClosePostIncidentReviewRequest {

    private String closureSummary;

    private Boolean forceOverrideWithOpenActions;

    private String overrideAuthorizationReason;
}

