package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemediationPreviewDto {
    private Long discrepancyId;
    private String discrepancyRef;
    private String detectionRule;
    private DiscrepancyCategory category;
    private DiscrepancySeverity severity;
    private String entityType;
    private Long entityId;
    private Long billingAccountId;
    private String targetRecord;
    private String currentVerifiedState;
    private String proposedAction;
    private String expectedEffects;
    private String risks;
    private boolean externalProviderInvolved;
    private boolean requiresDualApproval;
    private boolean approved;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private boolean dryRunSuccess;
    private String operationReference;
    private LocalDateTime previewGeneratedAt;

    public boolean isDryRun() {
        return true;
    }

    public String getDryRunDetailsJson() {
        return expectedEffects;
    }

    public String getExpectedEffect() {
        return expectedEffects;
    }

    public String getRequiredPermission() {
        return "ROLE_SUPER_ADMIN";
    }

    public String getIdempotencyKey() {
        return operationReference;
    }

    public boolean isMayInvokeProvider() {
        return externalProviderInvolved;
    }

    public boolean isApprovalRequired() {
        return requiresDualApproval;
    }
}
