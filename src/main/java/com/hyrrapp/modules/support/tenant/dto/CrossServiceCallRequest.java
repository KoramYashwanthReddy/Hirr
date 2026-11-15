package com.hyrrapp.modules.support.tenant.dto;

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
public class CrossServiceCallRequest {
    @NotBlank(message = "Caller service is required")
    private String callerService;

    @NotBlank(message = "Target service is required")
    private String targetService;

    @NotBlank(message = "Operation is required")
    private String operation;

    private String tenantId;
    private Long actingUserId;
    private String serviceSecretToken;
    private Map<String, Object> payload;
}

