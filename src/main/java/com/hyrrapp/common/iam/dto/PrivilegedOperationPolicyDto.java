package com.hyrrapp.common.iam.dto;

import lombok.*;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedOperationPolicyDto {
    private String operationCode;
    private String operationName;
    private String requiredPermission;
    private Boolean requiresStepUpReauth;
    private Integer maxReauthAgeSeconds;
    private Boolean disallowSelfModification;
    private Boolean disallowLastAdminDemotion;
    private String description;
    private Instant createdAt;
}

