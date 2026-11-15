package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundApprovalResponse {
    private Long id;
    private String approvalReference;
    private Long refundRequestId;
    private Integer approvalLevel;
    private String approverId;
    private String approverName;
    private String approverRole;
    private String decision;
    private String decisionReason;
    private String policyApplied;
    private LocalDateTime decidedAt;
}
