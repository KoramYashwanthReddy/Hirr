package com.hyrrapp.modules.integration.adapter.providers;

import com.fasterxml.jackson.databind.JsonNode;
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
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Enterprise ATS Adapter for Lever Hire API v1.
 * Supports secure authentication via API Key / Bearer Token, connection testing,
 * and paginated read synchronization for postings (jobs), opportunities (candidates), and applications.
 */
@Slf4j
@Component
public class LeverAtsAdapter extends AbstractIntegrationAdapter {

    public static final String PROVIDER_ID = "lever-ats";
    private static final List<String> ALLOWED_DOMAINS = List.of("api.lever.co", "api.sandbox.lever.co");

    private final AdapterHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public LeverAtsAdapter(AdapterHttpClient httpClient, ObjectMapper objectMapper) {
        super(buildMetadata());
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    private static AdapterMetadata buildMetadata() {
        List<ConfigFieldSchemaDto> fields = List.of(
                ConfigFieldSchemaDto.builder()
                        .key("environment")
                        .label("Lever Environment")
                        .fieldType("SELECT")
                        .required(true)
                        .placeholder("production")
                        .defaultValue("production")
                        .helpText("Choose Lever Production (api.lever.co) or Sandbox (api.sandbox.lever.co)")
                        .options(List.of("production", "sandbox"))
                        .build(),
                ConfigFieldSchemaDto.builder()
                        .key("apiKey")
                        .label("Lever API Key")
                        .fieldType("SECRET")
                        .required(true)
                        .placeholder("lever_api_key_...")
                        .helpText("Your Lever Hire v1 API Key configured with postings and opportunities read scopes")
                        .build()
        );

        return AdapterMetadata.builder()
                .providerId(PROVIDER_ID)
                .name("Lever Hire ATS")
                .version("1.0.0")
                .category(IntegrationCategory.RECRUITMENT_ATS)
                .authType(IntegrationAuthType.API_KEY)
                .supportedCapabilities(Set.of(
                        IntegrationCapability.VIEW_CATALOG,
                        IntegrationCapability.INITIATE_AUTH,
                        IntegrationCapability.CONNECT_ACCOUNT,
                        IntegrationCapability.TEST_CONNECTION,
                        IntegrationCapability.TOGGLE_STATUS,
                        IntegrationCapability.DISCONNECT,
                        IntegrationCapability.VIEW_DETAILS,
                        IntegrationCapability.CONFIGURE_INTEGRATION
                ))
                .supportedOperations(Set.of("READ_JOBS", "READ_CANDIDATES", "READ_APPLICATIONS", "TEST_CONNECTION"))
                .configFields(fields)
                .interactiveAuthRequired(false)
                .connectionValidationSupported(true)
                .healthCheckSupported(true)
                .requiredExternalPermissions(List.of("v1 read access to postings, opportunities, and applications"))
                .allowedDomains(ALLOWED_DOMAINS)
                .build();
    }

    @Override
    public AdapterValidationResult validateConnection(AdapterExecutionContext context) {
        long start = System.currentTimeMillis();
        String apiKey = context.getCredential("apiKey");
        if (apiKey == null || apiKey.isBlank()) {
            apiKey = context.getCredential("accessToken");
        }

        if (apiKey == null || apiKey.isBlank()) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.MISSING_CREDENTIALS,
                    "Lever API Key is missing. Configure an authorized API key in the credentials vault.",
                    System.currentTimeMillis() - start);
        }

        String env = context.getConfigString("environment");
        if (env == null || env.isBlank()) env = "production";
        String host = "sandbox".equalsIgnoreCase(env) ? "api.sandbox.lever.co" : "api.lever.co";

        try {
            URI uri = URI.create("https://" + host + "/v1/postings?limit=1");
            String authHeader = apiKey.trim().startsWith("Basic ") || apiKey.trim().startsWith("Bearer ")
                    ? apiKey.trim()
                    : "Basic " + Base64.getEncoder().encodeToString((apiKey.trim() + ":").getBytes(StandardCharsets.UTF_8));

            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .GET()
                    .header("Authorization", authHeader)
                    .header("Accept", "application/json");

            HttpResponse<String> res = httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
            long latency = System.currentTimeMillis() - start;

            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return AdapterValidationResult.success(PROVIDER_ID,
                        "Successfully authenticated against Lever Hire API (" + host + ", status " + res.statusCode() + ")", latency);
            } else if (res.statusCode() == 401 || res.statusCode() == 403) {
                return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.AUTHENTICATION_REQUIRED,
                        "Lever API returned unauthorized (status " + res.statusCode() + "). Verify API key permissions.", latency);
            } else {
                return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.INVALID_PROVIDER_RESPONSE,
                        "Lever API returned unexpected status: " + res.statusCode(), latency);
            }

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

        if (Set.of("READ_JOBS", "READ_CANDIDATES", "READ_APPLICATIONS").contains(operation.toUpperCase(Locale.ROOT))) {
            String apiKey = context.getCredential("apiKey");
            if (apiKey == null || apiKey.isBlank()) {
                apiKey = context.getCredential("accessToken");
            }
            if (apiKey == null || apiKey.isBlank()) {
                return AdapterOperationResult.failure(operation, AdapterErrorCode.MISSING_CREDENTIALS,
                        "Lever API key or access token is required", System.currentTimeMillis() - start);
            }

            String env = context.getConfigString("environment");
            if (env == null || env.isBlank()) env = "production";
            String host = "sandbox".equalsIgnoreCase(env) ? "api.sandbox.lever.co" : "api.lever.co";

            try {
                String endpoint = switch (operation.toUpperCase(Locale.ROOT)) {
                    case "READ_JOBS" -> "postings";
                    case "READ_APPLICATIONS" -> "applications";
                    default -> "opportunities";
                };

                String offset = parameters == null ? null : Objects.toString(parameters.get("offset"), null);
                if (offset == null && parameters != null) {
                    offset = Objects.toString(parameters.get("cursor"), null);
                }

                int limit = 100;
                String query = "?limit=" + limit + (offset != null && !offset.isBlank()
                        ? "&offset=" + URLEncoder.encode(offset, StandardCharsets.UTF_8)
                        : "");

                URI uri = URI.create("https://" + host + "/v1/" + endpoint + query);

                String authHeader = apiKey.trim().startsWith("Basic ") || apiKey.trim().startsWith("Bearer ")
                        ? apiKey.trim()
                        : "Basic " + Base64.getEncoder().encodeToString((apiKey.trim() + ":").getBytes(StandardCharsets.UTF_8));

                HttpRequest.Builder req = HttpRequest.newBuilder()
                        .GET()
                        .header("Authorization", authHeader)
                        .header("Accept", "application/json");

                HttpResponse<String> res = httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());

                JsonNode root = objectMapper.readTree(res.body());
                JsonNode dataNode = root.has("data") ? root.get("data") : root;
                List<Map<String, Object>> records = new ArrayList<>();

                if (dataNode.isArray()) {
                    for (JsonNode item : dataNode) {
                        records.add(objectMapper.convertValue(item, Map.class));
                    }
                }

                Map<String, Object> resultData = new HashMap<>();
                resultData.put("resource", endpoint);
                resultData.put("recordCount", records.size());
                resultData.put("records", records);

                if (root.has("hasNext") && root.get("hasNext").asBoolean(false) && root.has("next")) {
                    resultData.put("nextOffset", root.get("next").asText());
                    resultData.put("nextCursor", root.get("next").asText());
                }

                return AdapterOperationResult.success(operation,
                        "Retrieved " + records.size() + " Lever " + endpoint + " records; no HirrApp records were modified",
                        resultData, System.currentTimeMillis() - start);

            } catch (Exception e) {
                AdapterException norm = normalizeError(e, "executeOperation:" + operation);
                return AdapterOperationResult.failure(operation, norm.getErrorCode(), norm.getMessage(), System.currentTimeMillis() - start);
            }
        }

        throw new CapabilityNotSupportedException(PROVIDER_ID, operation);
    }

    @Override
    public AdapterOperationResult disconnect(AdapterExecutionContext context, boolean revokeExternalAuthorization) {
        return AdapterOperationResult.success("DISCONNECT",
                "Lever Hire integration credentials purged locally from vault.", null, 5L);
    }
}
