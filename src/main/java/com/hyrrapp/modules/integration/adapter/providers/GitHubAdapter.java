package com.hyrrapp.modules.integration.adapter.providers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.http.AdapterHttpClient;
import com.hyrrapp.modules.integration.dto.ConfigFieldSchemaDto;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;

@Slf4j
@Component
public class GitHubAdapter extends AbstractIntegrationAdapter {

    public static final String PROVIDER_ID = "github";
    private static final List<String> ALLOWED_DOMAINS = List.of("api.github.com", "github.com");

    private final AdapterHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public GitHubAdapter(AdapterHttpClient httpClient, ObjectMapper objectMapper) {
        super(buildMetadata());
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    private static AdapterMetadata buildMetadata() {
        List<ConfigFieldSchemaDto> fields = List.of(
                ConfigFieldSchemaDto.builder()
                        .key("defaultBranch")
                        .label("Default Git Branch")
                        .fieldType("TEXT")
                        .required(false)
                        .placeholder("main")
                        .helpText("Default repository branch to inspect")
                        .build()
        );

        return AdapterMetadata.builder()
                .providerId(PROVIDER_ID)
                .name("GitHub Code & Developer Sync")
                .version("1.0.0")
                .category(IntegrationCategory.PRODUCTIVITY_STORAGE)
                .authType(IntegrationAuthType.OAUTH2)
                .supportedCapabilities(Set.of(
                        IntegrationCapability.VIEW_CATALOG,
                        IntegrationCapability.CONNECT_ACCOUNT,
                        IntegrationCapability.TEST_CONNECTION,
                        IntegrationCapability.TOGGLE_STATUS,
                        IntegrationCapability.DISCONNECT,
                        IntegrationCapability.VIEW_DETAILS,
                        IntegrationCapability.CONFIGURE_INTEGRATION
                ))
                .supportedOperations(Set.of("TEST_CONNECTION"))
                .configFields(fields)
                .interactiveAuthRequired(true)
                .connectionValidationSupported(true)
                .healthCheckSupported(true)
                .requiredExternalPermissions(List.of("read:user", "repo"))
                .allowedDomains(ALLOWED_DOMAINS)
                .build();
    }

    @Override
    public AdapterValidationResult validateConnection(AdapterExecutionContext context) {
        long start = System.currentTimeMillis();
        String token = context.getCredential("accessToken");
        if (token == null) token = context.getCredential("apiKey");

        if (token == null || token.isBlank()) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.MISSING_CREDENTIALS,
                    "GitHub Personal Access Token or OAuth token is missing.", System.currentTimeMillis() - start);
        }

        try {
            URI uri = URI.create("https://api.github.com/user");
            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .GET()
                    .header("Authorization", "Bearer " + token.trim())
                    .header("Accept", "application/vnd.github.v3+json")
                    .header("User-Agent", "HirrApp-Integration/1.0");

            HttpResponse<String> res = httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
            Map<?, ?> userMap = objectMapper.readValue(res.body(), Map.class);
            String login = String.valueOf(userMap.get("login"));
            long latency = System.currentTimeMillis() - start;

            return AdapterValidationResult.success(PROVIDER_ID,
                    "Successfully authenticated against GitHub as user '" + login + "'", latency);

        } catch (Exception e) {
            AdapterException norm = normalizeError(e, "validateConnection");
            return AdapterValidationResult.failure(PROVIDER_ID, norm.getErrorCode(), norm.getMessage(), System.currentTimeMillis() - start);
        }
    }

    @Override
    public AdapterOperationResult executeOperation(String operation, AdapterExecutionContext context, Map<String, Object> parameters) {
        long start = System.currentTimeMillis();
        if ("TEST_CONNECTION".equalsIgnoreCase(operation)) {
            AdapterValidationResult vr = validateConnection(context);
            if (vr.isSuccessful()) {
                return AdapterOperationResult.success(operation, vr.getStatusMessage(), null, vr.getLatencyMs());
            } else {
                return AdapterOperationResult.failure(operation, vr.getErrorCode(), vr.getStatusMessage(), vr.getLatencyMs());
            }
        }

        throw new CapabilityNotSupportedException(PROVIDER_ID, operation);
    }

    @Override
    public AdapterOperationResult disconnect(AdapterExecutionContext context, boolean revokeExternalAuthorization) {
        return AdapterOperationResult.success("DISCONNECT", "GitHub integration disconnected successfully", null, 5L);
    }
}
