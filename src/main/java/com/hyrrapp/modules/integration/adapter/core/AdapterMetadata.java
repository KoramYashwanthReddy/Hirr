package com.hyrrapp.modules.integration.adapter.core;

import com.hyrrapp.modules.integration.dto.ConfigFieldSchemaDto;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import lombok.Builder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Rich metadata describing an executable integration adapter.
 */
@Getter
@Builder
public class AdapterMetadata {

    private final String providerId;
    private final String name;
    private final String version;
    private final IntegrationCategory category;
    private final IntegrationAuthType authType;

    @Builder.Default
    private final Set<IntegrationCapability> supportedCapabilities = new HashSet<>();

    @Builder.Default
    private final Set<String> supportedOperations = new HashSet<>();

    @Builder.Default
    private final List<ConfigFieldSchemaDto> configFields = new ArrayList<>();

    private final boolean interactiveAuthRequired;
    private final boolean connectionValidationSupported;
    private final boolean healthCheckSupported;

    @Builder.Default
    private final List<String> requiredExternalPermissions = new ArrayList<>();

    @Builder.Default
    private final List<String> allowedDomains = new ArrayList<>();
}
