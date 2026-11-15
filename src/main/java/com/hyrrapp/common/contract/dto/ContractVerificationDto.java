package com.hyrrapp.common.contract.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContractVerificationDto {
    private String verificationId;
    private String contractId;
    private String contractType;
    private String verificationType;
    private String status;
    private String executedBy;
    private String findings;
    private String schemaDiff;
    private Long durationMs;
    private OffsetDateTime executedAt;
}

