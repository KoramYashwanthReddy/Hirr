package com.hyrrapp.modules.support.analytics.forecasting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateGroupReviewRequest {

    private String candidateKey;
    private String action; // CONFIRM, REJECT
    private String notes;
    private String companyId;
}

