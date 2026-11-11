package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionWorkflowType;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteCreditReconciliationRequest {
    private Long companyId;
    private Long ownerUserId;
    private Long accountPositionId;
    private String walletReference;
    private CreditRedemptionWorkflowType workflowFilter;
    @Builder.Default
    private Boolean autoRepairEnabled = true;
    @Builder.Default
    private Integer staleThresholdMinutes = 15;
    @Builder.Default
    private Integer batchLimit = 200;
    private String idempotencyKey;
    private String correlationId;
}

