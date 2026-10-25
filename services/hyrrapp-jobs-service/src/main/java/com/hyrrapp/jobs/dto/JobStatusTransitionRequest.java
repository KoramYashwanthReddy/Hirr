package com.hyrrapp.jobs.dto;

import com.hyrrapp.jobs.model.JobPostingStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobStatusTransitionRequest {

    @NotNull(message = "Target status is required")
    private JobPostingStatus targetStatus;

    private String reason;

    /**
     * Optimistic locking expected version.
     */
    private Long expectedVersion;
}
