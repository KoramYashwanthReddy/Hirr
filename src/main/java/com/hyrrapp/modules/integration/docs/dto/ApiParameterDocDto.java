package com.hyrrapp.modules.integration.docs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiParameterDocDto {
    private String name;
    private String in; // "path", "query", "header"
    private String type; // "string", "integer", "boolean", etc.
    private boolean required;
    private String description;
    private String example;
    private List<String> allowedValues;
}
