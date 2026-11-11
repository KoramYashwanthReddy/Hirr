package com.hyrrapp.modules.referral.ledger.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolvedAccountMappingDto {
    private String classificationCode;
    private String classificationName;
    private String sourceModule;
    private Long companyId;
    private Integer mappingVersion;
    private String debitAccountCode;
    private String debitAccountName;
    private String creditAccountCode;
    private String creditAccountName;
    private String currency;
}

