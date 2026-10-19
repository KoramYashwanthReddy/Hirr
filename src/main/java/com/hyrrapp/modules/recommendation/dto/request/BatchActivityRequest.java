package com.hyrrapp.modules.recommendation.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

/**
 * Request DTO for batched interaction activity recording.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchActivityRequest {

    @NotEmpty(message = "Activities list cannot be empty")
    @Size(max = 100, message = "Batch size cannot exceed 100 activities")
    private List<@Valid ActivityRecordRequest> activities;

    private String batchId;
}
