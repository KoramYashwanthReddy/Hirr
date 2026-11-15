package com.hyrrapp.modules.support.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigurationDomainMetadataDto {

    private SupportConfigurationDomain domainCode;
    private String displayName;
    private String description;
    private String owningService;
    private String ownerModule;
    private String requiredPermission;
    private List<String> supportedScopes;
    private List<String> supportedOperations;
    private String adminRoute;
    private String apiEndpoint;
    private int activeRecordCount;
    private String status; // "AVAILABLE", "RESTRICTED", "DEGRADED"
    private boolean accessibleByCurrentUser;
    private Instant lastModifiedAt;
}

