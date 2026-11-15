package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionStatsResponse {

    private long totalResolutions;
    private long awaitingVerification;
    private long verificationInProgress;
    private long verificationPassed;
    private long verificationFailed;
    private long verificationBlocked;
    private long awaitingApproval;
    private long approved;
    private long rejected;
    private long reopened;
}

