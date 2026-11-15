package com.hyrrapp.common.iam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePrivilegedAccessRequest {
    @NotNull(message = "Target user ID is required")
    private Long targetUserId;

    @NotBlank(message = "Target user email is required")
    private String targetUserEmail;

    @NotBlank(message = "Requested role is required")
    private String requestedRole;

    @NotBlank(message = "Business justification / purpose is required")
    private String purpose;

    private Integer durationHours;
}

