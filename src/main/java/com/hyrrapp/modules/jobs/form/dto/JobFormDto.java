package com.hyrrapp.modules.jobs.form.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Top-level form definition transfer object.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFormDto {
    private Long id;
    private Long companyId;
    private Long jobId;
    private String name;
    private String description;
    @Builder.Default
    private Boolean isTemplate = false;
    private String templateCategory;
    private Integer currentDraftVersion;
    private Integer publishedVersion;
    private List<JobFormFieldDto> fields;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
