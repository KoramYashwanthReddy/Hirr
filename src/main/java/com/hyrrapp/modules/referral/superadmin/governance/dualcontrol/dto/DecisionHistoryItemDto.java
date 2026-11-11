package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Historical audit transition record for an approval request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecisionHistoryItemDto {

    private Long id;
    private Long approvalRequestId;
    private String requestReference;
    private ApprovalRequestStatus fromStatus;
    private ApprovalRequestStatus toStatus;
    private Long actorUserId;
    private String actorEmail;
    private String actorRole;
    private String decisionNotes;
    private LocalDateTime occurredAt;
    private String clientIp;
    private String userAgent;
}

