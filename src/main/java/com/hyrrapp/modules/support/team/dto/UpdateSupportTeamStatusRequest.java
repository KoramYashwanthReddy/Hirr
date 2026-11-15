package com.hyrrapp.modules.support.team.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSupportTeamStatusRequest {

    @NotBlank(message = "New status cannot be blank (ACTIVE, INACTIVE, ARCHIVED)")
    private String newStatus;

    @NotBlank(message = "Status change reason is required")
    @Size(min = 10, message = "Reason must be at least 10 characters")
    private String reason;
}

