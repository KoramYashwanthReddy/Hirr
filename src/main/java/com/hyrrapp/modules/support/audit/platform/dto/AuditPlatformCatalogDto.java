package com.hyrrapp.modules.support.audit.platform.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditPlatformCatalogDto {

    private String catalogVersion;
    private String module;
    private String phase;
    private List<String> supportedEventCategories;
    private List<String> supportedEventOutcomes;
    private List<String> alertLifecycleStates;
    private List<String> integrityVerificationStatuses;
    private List<String> invariants;
    private List<AuditDetectionRuleDto> defaultRules;
    private Map<String, Object> metadata;
}

