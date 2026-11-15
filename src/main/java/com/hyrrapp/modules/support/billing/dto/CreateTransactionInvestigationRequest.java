package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTransactionInvestigationRequest {

    @NotNull(message = "transactionId is required")
    private Long transactionId;

    private Long caseId;

    @NotBlank(message = "category is required")
    private String category;

    private String priority;

    private String failureClassification;

    private String suspectedDiscrepancy;

    private String initialNotes;
}

