package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Result returned upon execution of an approved privileged action.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutePrivilegedActionResultDto {

    private String requestReference;
    private PrivilegedActionType actionType;
    private ApprovalRequestStatus status;
    private boolean success;
    private String executionSummary;
    private String errorCode;
    private LocalDateTime executedAt;
    private Long executedByUserId;
}

