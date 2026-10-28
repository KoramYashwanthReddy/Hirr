package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Metadata configuration for a logical section of the 7-section job creation form engine.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormSectionConfigDto {

    private String sectionKey;

    private String title;

    private String description;

    private int displayOrder;

    private List<JobFormFieldConfigDto> fields;
}
