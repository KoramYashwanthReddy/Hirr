package com.hyrrapp.modules.support.security.operations.dto;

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
public class SecurityOperationsCatalogDto {

    private String module;
    private String name;
    private String phase;
    private String version;
    private List<Map<String, Object>> domains;
    private List<String> incidentCategories;
    private List<String> incidentLifecycleStates;
    private List<String> accessReviewScopes;
    private List<String> accessReviewDecisions;
    private List<Map<String, Object>> complianceControls;
    private List<String> securityInvariants;
}

