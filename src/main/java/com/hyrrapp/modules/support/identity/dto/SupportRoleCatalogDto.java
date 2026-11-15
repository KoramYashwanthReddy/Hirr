package com.hyrrapp.modules.support.identity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRoleCatalogDto {
    private String role;
    private String title;
    private String description;
    private String eligibleUsers;
    private List<String> supportedScopes;
    private boolean requiresApproval;
    private int maxConcurrentAssignments;
    private String restrictions;
}

