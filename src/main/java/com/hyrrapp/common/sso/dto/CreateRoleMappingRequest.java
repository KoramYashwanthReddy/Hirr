package com.hyrrapp.common.sso.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRoleMappingRequest {
    @NotBlank(message = "External group name is required")
    private String externalGroupName;

    @NotBlank(message = "Target company role is required")
    private String targetCompanyRole; // COMPANY_ADMIN, RECRUITER, HIRING_MANAGER, INTERVIEWER

    @Builder.Default
    private Boolean isPrivileged = false;
}

