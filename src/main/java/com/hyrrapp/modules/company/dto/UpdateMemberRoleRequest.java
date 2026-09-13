package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import jakarta.validation.constraints.NotNull;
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
    private String department;
    private String title;
    private String phone;
    private String location;
    private String timeZone;
    private String about;
    private String accessType;
    private List<String> permissions;
}
