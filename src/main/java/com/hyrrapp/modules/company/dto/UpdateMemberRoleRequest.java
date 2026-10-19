package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateMemberRoleRequest {

    @NotNull(message = "Role is required")
    private CompanyRole role;

    private CompanyMemberStatus status;

    @Size(max = 100, message = "Department must not exceed 100 characters")
    private String department;

    private Long departmentId;

    @Size(max = 100, message = "Title must not exceed 100 characters")
    private String title;

    @jakarta.validation.constraints.Email(message = "Invalid work email format")
    @Size(max = 150, message = "Work email must not exceed 150 characters")
    private String workEmail;

    @Size(max = 50, message = "Employment type must not exceed 50 characters")
    private String employmentType;

    private Long reportsToMemberId;

    @Size(max = 30, message = "Phone must not exceed 30 characters")
    private String phone;

    @Size(max = 100, message = "Location must not exceed 100 characters")
    private String location;

    @Size(max = 50, message = "Time zone must not exceed 50 characters")
    private String timeZone;

    @Size(max = 2000, message = "About text must not exceed 2000 characters")
    private String about;

    @Size(max = 30, message = "Access type must not exceed 30 characters")
    private String accessType;

    private List<@Size(max = 100, message = "Permission name must not exceed 100 characters") String> permissions;
}
