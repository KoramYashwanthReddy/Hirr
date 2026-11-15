package com.hyrrapp.modules.support.identity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSupportAssignmentStatusRequest {
    @NotBlank(message = "status is required (ACTIVE, SUSPENDED, REVOKED)")
    private String status;

    @NotBlank(message = "reason is required")
    private String reason;
}

