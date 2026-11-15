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
public class UpdateTeamMemberStatusRequest {

    @NotBlank(message = "New status cannot be blank (ACTIVE, SUSPENDED, REMOVED)")
    private String newStatus;

    @NotBlank(message = "Membership status change justification reason is required")
    @Size(min = 10, message = "Reason must be at least 10 characters")
    private String reason;
}

