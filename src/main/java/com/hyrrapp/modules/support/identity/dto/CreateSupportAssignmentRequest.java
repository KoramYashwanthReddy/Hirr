package com.hyrrapp.modules.support.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSupportAssignmentRequest {
    @NotNull(message = "userId is required")
    private Long userId;

    @NotBlank(message = "userEmail is required")
    private String userEmail;

    @NotBlank(message = "supportRole is required")
    private String supportRole;

    @NotBlank(message = "scopeType is required")
    private String scopeType;

    private String scopeId;
    private String expiresAt;

    @NotBlank(message = "assignmentReason is required")
    private String assignmentReason;
}

