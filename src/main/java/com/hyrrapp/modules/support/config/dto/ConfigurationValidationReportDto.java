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
public class ConfigurationValidationReportDto {
    private boolean valid;
    private int totalPropertiesChecked;
    private int requiredPropertiesChecked;
    private int secretPropertiesChecked;
    private int missingMandatoryPropertiesCount;
    private int unsafeProductionDefaultsCount;
    private int duplicateOwnershipCount;
    private int missingDocumentationCount;
    private List<String> issues;
}

