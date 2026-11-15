package com.hyrrapp.modules.support.team.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddTeamMemberRequest {

    @NotNull(message = "User ID cannot be null")
    private Long userId;

    @NotBlank(message = "User email cannot be blank")
    private String userEmail;

    private String teamRole;

    private String expiresAt;

    @NotBlank(message = "Membership addition justification reason is required")
    @Size(min = 10, message = "Reason must be at least 10 characters")
    private String reason;
}

