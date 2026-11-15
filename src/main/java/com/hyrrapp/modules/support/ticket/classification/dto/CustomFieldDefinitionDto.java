package com.hyrrapp.modules.support.ticket.classification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomFieldDefinitionDto {
    private Long id;
    private String fieldKey;
    private String label;
    private String helpText;
    private String fieldType; // TEXT, LONG_TEXT, NUMBER, BOOLEAN, DATE, SINGLE_SELECT
    @com.fasterxml.jackson.annotation.JsonProperty("isRequired")
    private boolean isRequired;
    @com.fasterxml.jackson.annotation.JsonProperty("isActive")
    private boolean isActive;
    private int displayOrder;
    private Long categoryId;
    private Long subcategoryId;
    private String audience; // ALL, CUSTOMER, AGENT
    private List<CustomFieldOptionDto> options;
    private Integer minLength;
    private Integer maxLength;
    private Double minValue;
    private Double maxValue;
    private String defaultValue;
    private long version;
    private Instant createdAt;
    private Instant updatedAt;
}

