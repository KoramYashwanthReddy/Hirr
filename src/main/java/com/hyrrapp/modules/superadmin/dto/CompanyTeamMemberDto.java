package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyTeamMemberDto {
    private Long id;
    private String name;
    private String email;
    private String roleTitle;
    private String department;
    private String accessPermission;
    private String rolePill;
    private String roleColor;
    private String roleBg;
    private String status;
    private String joinedDate;
    private String lastActive;
    private String phone;
}
