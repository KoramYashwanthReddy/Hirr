package com.hyrrapp.modules.support.department.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDepartmentDto {
    private String departmentId;
    private String code;
    private String name;
    private String description;
    private String status;
    private String parentDepartmentId;
    private Long managerUserId;
    private String managerEmail;
    private String scopeType;
    private String scopeId;
    private int teamCount;
    private int queueCount;
    private int activeMemberCount;
    private String createdBy;
    private String updatedBy;
    private String createdAt;
    private String updatedAt;
    private Long version;
}

