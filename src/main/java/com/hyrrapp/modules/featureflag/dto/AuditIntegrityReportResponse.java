package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditIntegrityReportResponse {

    private String status; // VERIFIED, TAMPER_DETECTED, CORRUPTED_CHAIN, EMPTY
    private long totalRecords;
    private long verifiedRecords;
    private long invalidRecords;
    private String brokenChainAtEventId;
    private String details;
    private Instant verifiedAt;
    private String verificationAlgorithm;
    private List<String> issues;
}
