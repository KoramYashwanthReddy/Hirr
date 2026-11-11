package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Read-only DTO representing a referral audit event or administrative action history record (Module 07).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAuditEventDto {

    private Long id;
    private String eventUuid;
    private String idempotencyKey;
    private String eventType;
    private String eventDisplayName;
    private String actionCategory;
    private String resourceType;
    private Long resourceId;
    private Long referralId;
    private Long rewardId;
    private String ledgerTransactionReference;
    private Long disputeId;
    private Long campaignId;
    private Long companyId;
    private Long actorUserId;
    private String actorDisplayName;
    private String actorEmailMasked;
    private String actorRole;
    private String outcome;
    private String changeSummary;
    private String previousStateSnapshot;
    private String resultingStateSnapshot;
    private String adminReason;
    private String correlationId;
    private String sourceChannel;
    private String ipAddress;
    private String userAgent;
    private String metadataJson;
    private LocalDateTime occurredAt;
}

