package com.hyrrapp.modules.support.department.dto;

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
public class UpdateDepartmentRequest {

    @NotBlank(message = "Department name cannot be blank")
    @Size(min = 3, max = 128, message = "Department name must be between 3 and 128 characters")
    private String name;

    @NotBlank(message = "Department description cannot be blank")
    private String description;

    private String parentDepartmentId;

    private Long managerUserId;

    private String managerEmail;

    @NotBlank(message = "Update justification reason is required")
    @Size(min = 10, message = "Update reason must be at least 10 characters")
    private String reason;
}

