package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Metadata DTO describing a canonical referral audit event type (Module 07).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAuditEventTypeDto {

    private String eventType;
    private String category;
    private String defaultResourceType;
    private String displayName;
    private String description;
    private boolean capturesStateChange;
    private boolean requiresAdminReason;
}

