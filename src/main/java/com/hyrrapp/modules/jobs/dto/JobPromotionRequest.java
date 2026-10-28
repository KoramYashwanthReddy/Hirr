package com.hyrrapp.modules.jobs.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Request DTO for creating, activating, or scheduling a job promotion (Module 18).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobPromotionRequest {

    @Builder.Default
    private String promotionTier = "FEATURED";

    @NotNull(message = "durationDays is required")
    @Min(value = 1, message = "durationDays must be at least 1")
    @Max(value = 90, message = "durationDays cannot exceed 90")
    @Builder.Default
    private Integer durationDays = 14;

    private LocalDateTime scheduledStartAt;

    private String idempotencyKey;
}
