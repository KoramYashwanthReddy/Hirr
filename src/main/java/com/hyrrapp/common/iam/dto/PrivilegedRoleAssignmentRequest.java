package com.hyrrapp.common.iam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedRoleAssignmentRequest {
    @NotNull(message = "Target user ID is required")
    private Long targetUserId;

    @NotBlank(message = "Target user email is required")
    private String targetUserEmail;

    @NotBlank(message = "New role is required")
    private String newRole;

    @NotBlank(message = "Step-up authorization token is required")
    private String stepUpAuthToken;

    @NotBlank(message = "Approved access request ID is required")
    private String approvedRequestId;

    @NotBlank(message = "Reason / justification is required")
    private String reason;
}

