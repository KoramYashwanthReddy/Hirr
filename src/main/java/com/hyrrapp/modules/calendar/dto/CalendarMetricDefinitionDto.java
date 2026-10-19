package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarMetricDefinitionDto {

    private String metricKey;
    private String metricName;
    private String category;
    private String description;
    private String formula;
    private String sourceEntity;
    private String reportingDateField;
    private String cohortRules;
    private String notesAndLimitations;
}
