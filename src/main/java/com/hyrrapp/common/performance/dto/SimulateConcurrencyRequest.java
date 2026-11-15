package com.hyrrapp.common.performance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SimulateConcurrencyRequest {

    @NotBlank(message = "resourceId is required")
    private String resourceId;

    @Positive
    private Integer quotaToConsume;

    private String idempotencyKey;

    private Long expectedVersion;
}

