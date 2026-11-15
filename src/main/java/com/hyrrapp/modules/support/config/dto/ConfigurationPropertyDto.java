package com.hyrrapp.modules.support.config.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigurationPropertyDto {
    private String id;
    private String propertyKey;
    private String description;
    private String owningModule;
    private String category;
    private String dataClassification;
    private boolean required;
    private String defaultValue;
    private List<String> environments;
    private String source;
    private String validationRule;
    private boolean secret;
    private String changeRisk;
    private String refreshType;
    private String relatedAdr;
    private String verificationStatus;
}

