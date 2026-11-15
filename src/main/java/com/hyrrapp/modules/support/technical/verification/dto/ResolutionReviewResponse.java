package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionReviewResponse {

    private Long id;
    private String reviewReference;
    private Long resolutionId;
    private String decision;
    private String reviewerId;
    private String reviewerName;
    private String rationale;
    private String conditionsOrLimitations;
    private LocalDateTime createdAt;
}

