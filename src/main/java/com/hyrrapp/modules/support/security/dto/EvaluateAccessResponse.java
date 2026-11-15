package com.hyrrapp.modules.support.security.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateAccessResponse {

    private boolean isPermitted;
    private String reason;
    private String authorizedScope;
    private String resourceType;
    private String resourceId;
    private String policyRule;
    private Instant evaluatedAt;
}

