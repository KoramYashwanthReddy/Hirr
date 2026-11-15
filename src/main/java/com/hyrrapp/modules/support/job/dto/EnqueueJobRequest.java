package com.hyrrapp.modules.support.job.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnqueueJobRequest {

    @NotBlank(message = "jobType is required")
    private String jobType;

    private Map<String, Object> payload;

    private String idempotencyKey;

    private Long tenantId;

    private String correlationId;

    private String sourceEntityType;

    private String sourceEntityId;

    private Instant scheduledAt;

    private Integer priority; // 1 to 100

    private Integer maxAttempts;
}

