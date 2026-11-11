package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTO describing a canonical referral configuration setting or feature flag definition (Module 08).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralConfigurationDefinitionDto {

    private String configKey;
    private String enumName;
    private String displayName;
    private String description;
    private String category;
    private String categoryDisplayName;
    private String valueType;
    private String defaultValue;
    private String supportedScope;
    private boolean editable;
    private boolean featureFlag;
    private boolean mandatorySecurityRestriction;
    private boolean requiresConfirmation;
    private BigDecimal minValue;
    private BigDecimal maxValue;
    private List<String> allowedValues;
    private String securityImplications;
    private String missingValueBehavior;
    private List<String> applicationConsumers;
}

