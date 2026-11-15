package com.hyrrapp.common.processing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnqueueJobRequest {

    @NotBlank(message = "jobType is required")
    private String jobType;

    private String businessOperationId;

    private Long tenantId;

    @Builder.Default
    private Integer priority = 5;

    @Builder.Default
    private Integer maxAttempts = 5;

    private String idempotencyKey;

    private String correlationId;

    private Map<String, Object> payload;
}

