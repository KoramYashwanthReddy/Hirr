package com.hyrrapp.modules.support.team.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTeamDto {
    private String teamId;
    private String name;
    private String description;
    private String department;
    private String departmentId;
    private String scopeType;
    private String scopeId;
    private Long managerUserId;
    private String managerEmail;
    private String status;
    private int activeMemberCount;
    private String createdAt;
    private String updatedAt;
    private String createdBy;
}

