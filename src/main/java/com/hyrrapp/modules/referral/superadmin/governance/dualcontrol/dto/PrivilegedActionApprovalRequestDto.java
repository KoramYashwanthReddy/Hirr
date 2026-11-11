package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionScope;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Representation of a privileged action approval request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedActionApprovalRequestDto {

    private Long id;
    private String requestReference;
    private PrivilegedActionType actionType;
    private String actionCategory;
    private String actionDisplayName;
    private PrivilegedActionScope scope;
    private Long companyId;
    private String targetEntityType;
    private String targetEntityId;
    private String targetEntityReference;
    private ApprovalRequestStatus status;

    private Long requesterUserId;
    private String requesterEmail;
    private String requesterRole;
    private String requestReason;
    private String proposedPayloadJson;
    private String payloadFingerprintSha256;

    private Long approverUserId;
    private String approverEmail;
    private String approverRole;
    private String decisionReason;
    private LocalDateTime decidedAt;

    private Long executedByUserId;
    private LocalDateTime executedAt;
    private String executionResultSummary;
    private String executionErrorCode;

    private LocalDateTime expiresAt;
    private boolean isExpired;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

