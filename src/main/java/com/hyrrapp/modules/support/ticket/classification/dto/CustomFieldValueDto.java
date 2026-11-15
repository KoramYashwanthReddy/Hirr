package com.hyrrapp.modules.support.ticket.classification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomFieldValueDto {
    private Long fieldId;
    private String fieldKey;
    private String fieldType;
    private String valueText;
    private Double valueNumber;
    private Boolean valueBoolean;
    private LocalDate valueDate;
    private Object rawValue;
}

