package com.hyrrapp.modules.support.security.protection.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class SecurityProtectionCatalogDto {

    private String module;

    private String name;

    private String phase;

    private String version;

    private List<Map<String, Object>> domains;

    private List<Map<String, Object>> secretInventory;

    private Map<String, Object> encryptionStandards;

    private Map<String, Object> jwtRotationStandards;

    private Map<String, Object> serviceIdentityStandards;

    private List<String> securityInvariants;
}

