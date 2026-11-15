package com.hyrrapp.modules.support.tenant.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantBoundaryVerificationRequest {
    private String scenarioName;
    private Long actorUserId;
    private String actorCompanyId; // e.g. "COMP-ACME-CORP"
    private String targetCompanyId; // e.g. "COMP-ACME-CORP" or attempted "COMP-BETA-INC"

    @NotBlank(message = "Resource type is required")
    private String resourceType; // e.g. "SUPPORT_TEAM", "CUSTOMER_CHALLENGE", "BILLING_REFUND"

    @NotBlank(message = "Resource ID is required")
    private String resourceId;

    @NotBlank(message = "Operation is required")
    private String operation; // e.g. "team.read", "challenge.verify", "billing.refund.initiate"

    private String callerService; // e.g. "WEB_GATEWAY" or "SUPPORT_SERVICE"
    private String signatureHeader;
}

