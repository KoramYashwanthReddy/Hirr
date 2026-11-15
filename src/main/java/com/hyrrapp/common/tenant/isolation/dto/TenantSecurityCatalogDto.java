package com.hyrrapp.common.tenant.isolation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TenantSecurityCatalogDto {
    private String system;
    private Integer phase;
    private Integer moduleId;
    private String moduleCode;
    private String moduleName;
    private List<InvariantDefinition> invariants;
    private List<TenantOwnedResourceDefinition> tenantOwnedResources;
    private List<TenantSecurityPolicyDto> securityPolicies;

    @JsonProperty("module")
    public void unpackModule(Object moduleObj) {
        if (moduleObj instanceof Map<?, ?> map) {
            if (map.get("id") instanceof Number n) {
                this.moduleId = n.intValue();
            }
            if (map.get("code") instanceof String s) {
                this.moduleCode = s;
            }
            if (map.get("name") instanceof String s) {
                this.moduleName = s;
            }
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InvariantDefinition {
        private String code;
        private String name;
        private String description;
        private String enforcement;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TenantOwnedResourceDefinition {
        private String resourceType;
        private String ownershipColumn;
        private String readProtection;
        private String writeProtection;
        private String relatedResourceProtection;
    }
}

