package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Standardized Request DTO for changing a job's lifecycle status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobStatusUpdateRequest {

    @NotBlank(message = "Target status is required")
    private String status;

    private String reason;

    private LocalDateTime scheduledPublishAt;

    private Long version;
}
