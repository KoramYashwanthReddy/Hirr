package com.hyrrapp.modules.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Metadata definition for a dynamic configuration field schema.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigFieldSchemaDto {
    private String key;
    private String label;
    private String fieldType; // TEXT, URL, BOOLEAN, SELECT, SECRET, INTEGER
    private boolean required;
    private String defaultValue;
    private List<String> options; // for SELECT fields
    private String placeholder;
    private String helpText;
}
