package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.DepartmentStatus;
import com.hyrrapp.modules.company.entity.WorkMode;
import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateDepartmentRequest {

    @NotBlank(message = "Department name is required")
    @Size(max = 100, message = "Department name must not exceed 100 characters")
    private String name;

    @NotBlank(message = "Department code is required")
    @Size(min = 2, max = 6, message = "Department code must be between 2 and 6 characters")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Department code can only contain letters, numbers, hyphens, and underscores")
    private String code;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private String division;

    private String costCenter;

    private Long departmentHeadId;

    private Long secondaryHeadId;

    private DepartmentStatus status;

    @Min(value = 0, message = "Hiring quota cannot be negative")
    private Integer hiringQuota;

    private String budgetCode;

    private String location;

    private WorkMode workMode;

    private Boolean visibleToTeamMembers;

    private Boolean restrictJobCreation;
}
