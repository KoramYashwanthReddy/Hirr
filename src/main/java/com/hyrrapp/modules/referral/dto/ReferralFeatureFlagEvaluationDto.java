package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.time.LocalDateTime;

/**
 * Structured feature flag evaluation result for Module 08:
 * Referral Configuration Management & Feature Flag Framework.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralFeatureFlagEvaluationDto {

    private String featureKey;
    private String displayName;
    private String description;
    private Long companyId;
    private boolean enabled;
    private boolean globalEnabled;
    private Boolean companyOverrideEnabled;
    private boolean defaultEnabled;
    private boolean editable;
    private boolean supportsCompanyOverride;
    private boolean lockedByMandatoryRestriction;
    private boolean requiresConfirmation;
    private String effectiveScope;
    private String evaluationReason;
    private Long version;
    private String updatedByDisplay;
    private LocalDateTime updatedAt;
}

