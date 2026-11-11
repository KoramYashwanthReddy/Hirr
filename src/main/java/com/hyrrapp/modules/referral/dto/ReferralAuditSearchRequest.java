package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 *Validated filter and pagination criteria for searching referral audit history (Module 07).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAuditSearchRequest {

    private Long companyId;
    private Long referralId;
    private Long campaignId;
    private ReferralAuditEventCategory category;
    private ReferralAuditEventType eventType;
    private Long actorUserId;
    private String actorQuery;
    private ReferralAuditOutcome outcome;
    private LocalDateTime fromDate;
    private LocalDateTime toDate;
    @Builder.Default
    private int page = 0;
    @Builder.Default
    private int size = 20;
}

