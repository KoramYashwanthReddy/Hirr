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
public class CreateSupportTeamRequest {

    @NotBlank(message = "Team name cannot be blank")
    @Size(min = 3, max = 128, message = "Team name must be between 3 and 128 characters")
    private String name;

    @NotBlank(message = "Team description cannot be blank")
    private String description;

    @NotBlank(message = "Department cannot be blank")
    private String department;

    private String departmentId;

    @NotBlank(message = "Scope type must be specified (GLOBAL or COMPANY)")
    private String scopeType;

    private String scopeId;

    private Long managerUserId;

    private String managerEmail;

    @NotBlank(message = "Creation justification reason is required")
    @Size(min = 10, message = "Creation reason must be at least 10 characters")
    private String reason;
}

