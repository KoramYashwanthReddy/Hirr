package com.hyrrapp.modules.support.department.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDepartmentRequest {

    @NotBlank(message = "Department code cannot be blank")
    @Pattern(regexp = "^[A-Z0-9_]{3,64}$", message = "Department code must be 3-64 uppercase alphanumeric characters or underscores")
    private String code;

    @NotBlank(message = "Department name cannot be blank")
    @Size(min = 3, max = 128, message = "Department name must be between 3 and 128 characters")
    private String name;

    @NotBlank(message = "Department description cannot be blank")
    private String description;

    private String parentDepartmentId;

    private Long managerUserId;

    private String managerEmail;

    @NotBlank(message = "Scope type must be specified (GLOBAL or COMPANY)")
    private String scopeType;

    private String scopeId;

    @NotBlank(message = "Creation justification reason is required")
    @Size(min = 10, message = "Creation reason must be at least 10 characters")
    private String reason;
}

