package com.hyrrapp.modules.support.integration.dto;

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
public class PreviewEventRequest {

    @NotBlank(message = "eventType is required")
    private String eventType;

    private Long tenantId;

    private Map<String, Object> customPayload;
}

