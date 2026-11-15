package com.hyrrapp.modules.support.analytics.forecasting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateGroupReviewResponse {

    private String candidateKey;
    private String action; // CONFIRMED, REJECTED
    private Long reviewedById;
    private String reviewedByEmail;
    private Instant reviewedAt;
    private String notes;
    private String message;
}

