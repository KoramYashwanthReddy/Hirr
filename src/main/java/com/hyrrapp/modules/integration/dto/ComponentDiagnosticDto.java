package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.ReadinessStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComponentDiagnosticDto {
    private String componentId;
    private String componentName;
    private String category;
    private IntegrationScope scope;
    private ReadinessStatus status;
    private String healthStatus; // HEALTHY, WARNING, DEGRADED, DISABLED
    private String versionOrType;
    private String description;
    private boolean configured;
    private boolean credentialsPresent;
    private Map<String, Object> operationalMetadata;
}
