package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationalCaseSummaryDto {

    private long totalCasesCreated;
    private long openCases;
    private long awaitingCustomer;
    private long awaitingProvider;
    private long awaitingApproval;
    private long resolvedCases;
    private long verifiedResolutions;
    private long unverifiedResolutions;
    private long failedVerificationAttempts;
    private long reopenedCases;
    private long escalatedCases;
}
