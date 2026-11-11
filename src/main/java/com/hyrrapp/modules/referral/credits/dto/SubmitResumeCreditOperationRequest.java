package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitResumeCreditOperationRequest {

    @NotBlank(message = "operationType is required")
    private String operationType;

    @NotNull(message = "documentId is required")
    private Long documentId;

    private Long resumeVersionId;

    private Long stagingId;

    private Long targetJobId;

    private Boolean payWithCredits;

    private String pricingDecisionReference;

    private BigDecimal clientAssertedCredits;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

