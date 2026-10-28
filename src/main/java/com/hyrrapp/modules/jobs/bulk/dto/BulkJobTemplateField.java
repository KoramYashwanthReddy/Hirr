package com.hyrrapp.modules.jobs.bulk.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkJobTemplateField {
    private String headerName;
    private boolean required;
    private String dataType;
    private String allowedValues;
    private String description;
    private String sampleValue;
}
