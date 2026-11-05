package com.hyrrapp.search.governance.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Descriptor of a canonical search configuration parameter in the HUSP catalog (Module 57).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchConfigItemDto {

    private String key;
    private SearchConfigDomain domain;
    private String description;
    private String dataType;
    private Object defaultValue;
    private Object currentValue;
    private boolean runtimeModifiable;
    private String validationRule;
    private String securityClassification; // "PUBLIC", "ADMIN_ONLY", "SECRET_RESTRICTED"
}

