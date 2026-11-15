package com.hyrrapp.common.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationAssertionResultDto {
    private String assertionId;
    private String boundary;
    private String invariantId;
    private String description;
    private boolean passed;
    private Long latencyMs;
    private String message;
}

