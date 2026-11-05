package com.hyrrapp.modules.superadmin.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedAccessSummaryDto {
    private String role;
    private long assignedUsersCount;
    private String description;
    private List<String> highImpactPermissions;
    private boolean separationOfDutiesEnforced;
}

