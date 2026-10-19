package com.hyrrapp.modules.recommendation.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

/**
 * Request DTO for batched impression recording.
 * Enforces maximum batch size limits to protect against unbounded or abusive payloads.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchImpressionRequest {

    @NotEmpty(message = "Impressions list cannot be empty")
    @Size(max = 100, message = "Batch size cannot exceed 100 impressions")
    private List<@Valid ImpressionRecordRequest> impressions;

    private String batchId;

    private String sourcePlacement;
}
