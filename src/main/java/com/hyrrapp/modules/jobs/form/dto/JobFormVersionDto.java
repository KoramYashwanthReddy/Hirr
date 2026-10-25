package com.hyrrapp.modules.jobs.form.dto;

import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Immutable snapshot of a specific form version.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFormVersionDto {
    private Long id;
    private Long formId;
    private Integer versionNumber;
    private JobFormVersionStatus status;
    private List<JobFormFieldDto> fields;
    private LocalDateTime publishedAt;
    private String publishedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
