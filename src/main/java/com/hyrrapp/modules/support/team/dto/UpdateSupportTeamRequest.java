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
public class UpdateSupportTeamRequest {

    @NotBlank(message = "Team name cannot be blank")
    private String name;

    @NotBlank(message = "Team description cannot be blank")
    private String description;

    @NotBlank(message = "Department cannot be blank")
    private String department;

    private String departmentId;

    private Long managerUserId;

    private String managerEmail;

    @NotBlank(message = "Update justification reason is required")
    @Size(min = 10, message = "Reason must be at least 10 characters")
    private String reason;
}

