package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.dispute.enums.DisputeAuditAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DisputeAuditDto {

    private Long id;
    private Long disputeId;
    private String disputeReference;
    private DisputeAuditAction action;
    private String previousState;
    private String newState;
    private Long operatorUserId;
    private String operatorRole;
    private String reason;
    private String relatedReference;
    private LocalDateTime createdAt;
}

