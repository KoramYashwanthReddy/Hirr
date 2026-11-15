package com.hyrrapp.modules.support.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossServiceContractDto {
    private String contractId;
    private String callerService;
    private String targetService;
    private List<String> allowedOperations;
    private String requiredTenantScope;
    private boolean signatureVerificationRequired;
    private String status;
}

