package com.hyrrapp.modules.referral.superadmin.audit.dto;

import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditSearchRequestDto {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime toDate;

    private ReferralAuditEventCategory category;
    private ReferralAuditEventType eventType;
    private Long actorUserId;
    private String actorQuery;
    private Long companyId;
    private Long referralId;
    private Long rewardId;
    private String ledgerTransactionReference;
    private Long disputeId;
    private String correlationId;
    private ReferralAuditOutcome outcome;
    private Boolean privilegedActionOnly;

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 20;
}

