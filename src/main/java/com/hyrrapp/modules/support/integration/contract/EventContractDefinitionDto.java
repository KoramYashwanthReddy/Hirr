package com.hyrrapp.modules.support.integration.contract;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventContractDefinitionDto {
    private String eventType;
    private String displayName;
    private String version;
    private String schemaVersion;
    private String description;
    private List<String> requiredFields;
    private String sensitivity; // INTERNAL, CONFIDENTIAL, PUBLIC
    private String sensitivityLevel;
    private Map<String, Object> samplePayload;

    public String getSchemaVersion() {
        return schemaVersion != null ? schemaVersion : version;
    }

    public String getSensitivityLevel() {
        return sensitivityLevel != null ? sensitivityLevel : sensitivity;
    }
}

