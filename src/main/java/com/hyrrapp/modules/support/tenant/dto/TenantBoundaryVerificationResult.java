package com.hyrrapp.modules.support.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantBoundaryVerificationResult {
    private boolean allowed;
    private String decision; // ALLOWED, DENIED
    private String scenarioName;
    private String violationReason;
    private String message;
    private String auditId;
    private String verifiedTenantScope;
    private String resourceOwnershipStatus; // VERIFIED_SAME_TENANT, CROSS_TENANT_MISMATCH, UNKNOWN_RESOURCE
    private Instant evaluatedAt;
    private List<String> checksPerformed;
}

