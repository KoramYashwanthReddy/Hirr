package com.hyrrapp.modules.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * REST controller for Module 08: Provider Adapter Framework.
 * Exposes endpoints for inspecting runtime adapter availability, discovering capabilities,
 * validating configuration schemas, and executing diagnostic tests.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/adapters")
@RequiredArgsConstructor
public class IntegrationAdapterController {

    private final IntegrationAdapterRegistry adapterRegistry;
    private final IntegrationAuthorizationService authorizationService;

    /**
     * Lists all registered executable integration adapters and their metadata.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<AdapterMetadata>>> listAdapters(
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to inspect adapters");
        }

        List<AdapterMetadata> list = adapterRegistry.getAllAdapters().stream()
                .map(IntegrationAdapter::getMetadata)
                .collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success(list));
    }

    /**
     * Retrieves rich metadata for a specific executable provider adapter.
     */
    @GetMapping("/{providerId}")
    public ResponseEntity<ApiResponse<AdapterMetadata>> getAdapterMetadata(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String providerId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to inspect adapter metadata");
        }

        AdapterMetadata metadata = adapterRegistry.getAdapterMetadata(providerId);
        return ResponseEntity.ok(ApiResponse.success(metadata));
    }

    /**
     * Validates a candidate configuration payload against an adapter's schema without persistence.
     */
    @PostMapping("/{providerId}/validate-config")
    public ResponseEntity<ApiResponse<AdapterConfigValidationResult>> validateConfiguration(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String providerId,
            @RequestBody(required = false) Map<String, Object> configuration) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to validate configuration");
        }

        IntegrationAdapter adapter = adapterRegistry.getRequiredAdapter(providerId);
        AdapterConfigValidationResult result = adapter.validateConfiguration(configuration);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Diagnostic connectivity test against a provider using provided configuration/credentials.
     * Restricted to administrators with TEST_CONNECTION capability.
     */
    @PostMapping("/{providerId}/test-connectivity")
    public ResponseEntity<ApiResponse<AdapterValidationResult>> testConnectivity(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String providerId,
            @RequestBody(required = false) Map<String, Object> payload) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to execute connectivity test");
        }

        Long companyId = authorizationService.resolvePrimaryCompanyId(principal);
        IntegrationScope scope = companyId != null ? IntegrationScope.COMPANY : IntegrationScope.PLATFORM;

        if (!authorizationService.hasCapability(principal, IntegrationCapability.TEST_CONNECTION, scope, companyId)) {
            throw new AccessDeniedException("You do not have permission to execute diagnostic connectivity tests");
        }

        IntegrationAdapter adapter = adapterRegistry.getRequiredAdapter(providerId);

        Map<String, Object> config = payload != null ? payload : Map.of();
        Map<String, String> creds = extractCredentials(config);

        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId(providerId)
                .scope(scope)
                .companyId(companyId)
                .userId(principal.getId())
                .configuration(config)
                .credentials(creds)
                .performedBy(principal.getUsername())
                .build();

        AdapterValidationResult result = adapter.validateConnection(context);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    private Map<String, String> extractCredentials(Map<String, Object> config) {
        if (config == null) return Map.of();
        Map<String, String> creds = new java.util.HashMap<>();
        for (Map.Entry<String, Object> entry : config.entrySet()) {
            String k = entry.getKey().toLowerCase();
            if (k.contains("token") || k.contains("secret") || k.contains("key") || k.contains("password")) {
                creds.put(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
        return creds;
    }
}
