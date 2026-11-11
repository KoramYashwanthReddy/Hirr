package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO representing the resolved effective configuration setting for a platform or company context (Module 08).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralEffectiveConfigurationDto {

    private String configKey;
    private String displayName;
    private String description;
    private String category;
    private String valueType;
    private String supportedScope;
    private String effectiveScope;
    private Long companyId;
    private String effectiveValue;
    private String platformValue;
    private String companyOverrideValue;
    private String defaultValue;
    private boolean overriddenAtCompany;
    private boolean overriddenAtPlatform;
    private boolean inherited;
    private boolean editable;
    private boolean featureFlag;
    private boolean mandatorySecurityRestriction;
    private boolean requiresConfirmation;
    private BigDecimal minValue;
    private BigDecimal maxValue;
    private List<String> allowedValues;
    private Long version;
    private String resolutionReason;
    private String changeReason;
    private String updatedByDisplay;
    private LocalDateTime updatedAt;
}

