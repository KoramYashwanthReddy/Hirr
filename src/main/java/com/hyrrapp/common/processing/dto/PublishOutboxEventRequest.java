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
public class PublishOutboxEventRequest {

    @NotBlank(message = "eventType is required")
    private String eventType;

    @NotBlank(message = "aggregateType is required")
    private String aggregateType;

    @NotBlank(message = "aggregateId is required")
    private String aggregateId;

    @Builder.Default
    private Integer schemaVersion = 1;

    private Map<String, Object> payload;
}

