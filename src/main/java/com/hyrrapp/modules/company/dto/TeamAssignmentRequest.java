package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeamAssignmentRequest {

    @NotNull(message = "User ID is required for team assignment")
    private Long userId;

    private String role; // RECRUITER or HIRING_MANAGER
    private String notes;
}
