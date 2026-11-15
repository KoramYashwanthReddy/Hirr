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
public class ContractBaselineDto {
    private String baselineId;
    private String contractId;
    private String contractType;
    private String contractVersion;
    private String baselineHash;
    private String schemaContent;
    private String approvedBy;
    private OffsetDateTime approvedAt;
    private Boolean isActive;
    private String reviewNotes;
}

