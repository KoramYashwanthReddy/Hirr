package com.hyrrapp.modules.referral.credits.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PreviewResumeCreditOperationRequest {
    private String operationType;
    private Long documentId;
    private Long resumeVersionId;
    private Long stagingId;
    private Long targetJobId;
    private Boolean preferCreditsWhenQuotaAvailable;
}

