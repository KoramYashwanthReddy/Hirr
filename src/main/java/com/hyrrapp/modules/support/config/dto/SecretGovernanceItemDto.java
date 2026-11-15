package com.hyrrapp.modules.support.config.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecretGovernanceItemDto {
    private String id;
    private String propertyKey;
    private String description;
    private String owningModule;
    private String dataClassification;
    private String source;
    private String rotationPolicy;
    private String validationRule;
    private String maskedValue;
    private boolean compliant;
}

