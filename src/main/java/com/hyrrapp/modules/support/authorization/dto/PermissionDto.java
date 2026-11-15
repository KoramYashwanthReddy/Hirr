package com.hyrrapp.modules.support.authorization.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionDto {
    private String permissionId;
    private String domain;
    private String action;
    private String name;
    private String description;
    private String sensitivity;
    private List<String> supportedScopes;
    private boolean requiresAudit;
    private List<String> defaultRoles;
}

