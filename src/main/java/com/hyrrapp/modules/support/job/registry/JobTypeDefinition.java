package com.hyrrapp.modules.support.job.registry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobTypeDefinition {
    private String jobType;
    private String displayName;
    private String description;
    private int schemaVersion;
    private String defaultRetryPolicy;
    private List<String> requiredPayloadFields;
    private boolean tenantScoped;
    private int timeoutSeconds;
}

