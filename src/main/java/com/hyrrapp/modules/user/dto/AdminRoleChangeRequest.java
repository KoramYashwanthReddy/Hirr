package com.hyrrapp.modules.user.dto;

import jakarta.validation.constraints.NotBlank;

/** Evidence required to execute an approved platform role change. */
public record AdminRoleChangeRequest(
        @NotBlank String role,
        @NotBlank String approvedRequestId,
        @NotBlank String stepUpAuthToken,
        @NotBlank String reason) {
}
