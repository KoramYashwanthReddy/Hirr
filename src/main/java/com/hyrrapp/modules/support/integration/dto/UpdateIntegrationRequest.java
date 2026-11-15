package com.hyrrapp.modules.support.integration.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateIntegrationRequest {

    @Size(max = 255, message = "name must not exceed 255 characters")
    private String name;

    private String description;

    private String status; // ACTIVE, SUSPENDED, DEGRADED

    private Integer rateLimitPerMinute;
}

