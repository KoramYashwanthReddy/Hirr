package com.hyrrapp.common.iam.dto;

import lombok.*;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamSecuritySummaryDto {
    private String status;
    private Long totalPolicies;
    private Long pendingPrivilegedRequests;
    private Long activeStepUpAuthorizations;
    private Long blockedEscalationAttempts;
    private List<PrivilegedOperationPolicyDto> policies;
    private List<PrivilegedAccessRequestDto> pendingRequests;
    private List<IamSecurityAuditDto> recentSecurityEvents;
}

