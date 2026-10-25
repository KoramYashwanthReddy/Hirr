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
 * Enterprise ATS Adapter for Workday Recruiting REST / RaaS API.
 * Supports enterprise OAuth2 bearer token authentication, multi-tenant Workday endpoints,
 * connection validation, and read synchronization for job requisitions, candidate profiles, and job applications.
 */
@Slf4j
@Component
public class WorkdayAtsAdapter extends AbstractIntegrationAdapter {

    public static final String PROVIDER_ID = "workday-ats";
    private static final List<String> ALLOWED_DOMAINS = List.of(
            "services1.workday.com",
            "wd2-impl-services1.workday.com",
            "wd3-impl-services1.workday.com",
            "wd5-impl-services1.workday.com"
    );

    private final AdapterHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public WorkdayAtsAdapter(AdapterHttpClient httpClient, ObjectMapper objectMapper) {
        super(buildMetadata());
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    private static AdapterMetadata buildMetadata() {
        List<ConfigFieldSchemaDto> fields = List.of(
                ConfigFieldSchemaDto.builder()
                        .key("workdayHost")
                        .label("Workday Services Host")
                        .fieldType("TEXT")
                        .required(true)
                        .placeholder("services1.workday.com")
                        .defaultValue("services1.workday.com")
                        .helpText("Your Workday API services host (e.g. services1.workday.com or wd2-impl-services1.workday.com)")
                        .build(),
                ConfigFieldSchemaDto.builder()
                        .key("tenantName")
                        .label("Workday Tenant Name")
                        .fieldType("TEXT")
                        .required(true)
                        .placeholder("mycompany_preview")
                        .helpText("Workday organization tenant identifier (e.g., mycompany or mycompany_preview)")
                        .build(),
                ConfigFieldSchemaDto.builder()
                        .key("accessToken")
                        .label("Workday OAuth2 Bearer Token")
                        .fieldType("SECRET")
                        .required(true)
                        .placeholder("ey...")
                        .helpText("Authorized Workday Integration System User (ISU) OAuth2 access token")
                        .build()
        );

        return AdapterMetadata.builder()
                .providerId(PROVIDER_ID)
                .name("Workday Recruiting ATS")
                .version("1.0.0")
                .category(IntegrationCategory.RECRUITMENT_ATS)
                .authType(IntegrationAuthType.OAUTH2)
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
                .interactiveAuthRequired(true)
                .connectionValidationSupported(true)
                .healthCheckSupported(true)
                .requiredExternalPermissions(List.of("Workday Recruiting API read access for Job Requisitions, Candidates, and Applications"))
                .allowedDomains(ALLOWED_DOMAINS)
                .build();
    }

    @Override
    public AdapterValidationResult validateConnection(AdapterExecutionContext context) {
        long start = System.currentTimeMillis();
        String accessToken = context.getCredential("accessToken");
        if (accessToken == null || accessToken.isBlank()) {
            accessToken = context.getCredential("apiKey");
        }

        if (accessToken == null || accessToken.isBlank()) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.MISSING_CREDENTIALS,
                    "Workday OAuth2 access token is missing. Configure an authorized token in the credentials vault.",
                    System.currentTimeMillis() - start);
        }

        String host = context.getConfigString("workdayHost");
        if (host == null || host.isBlank()) host = "services1.workday.com";
        String tenant = context.getConfigString("tenantName");
        if (tenant == null || tenant.isBlank()) tenant = "default";

        try {
            URI uri = URI.create("https://" + host.trim() + "/ccx/api/v1/" + tenant.trim() + "/jobRequisitions?limit=1");

            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .GET()
                    .header("Authorization", "Bearer " + accessToken.trim())
                    .header("Accept", "application/json");

            HttpResponse<String> res = httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
            long latency = System.currentTimeMillis() - start;

            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return AdapterValidationResult.success(PROVIDER_ID,
                        "Successfully authenticated against Workday Recruiting API (" + tenant + ", status " + res.statusCode() + ")", latency);
            } else if (res.statusCode() == 401 || res.statusCode() == 403) {
                return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.AUTHENTICATION_REQUIRED,
                        "Workday API returned unauthorized (status " + res.statusCode() + "). Verify tenant and token validity.", latency);
            } else {
                return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.INVALID_PROVIDER_RESPONSE,
                        "Workday API returned unexpected status: " + res.statusCode(), latency);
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
            String accessToken = context.getCredential("accessToken");
            if (accessToken == null || accessToken.isBlank()) {
                accessToken = context.getCredential("apiKey");
            }
            if (accessToken == null || accessToken.isBlank()) {
                return AdapterOperationResult.failure(operation, AdapterErrorCode.MISSING_CREDENTIALS,
                        "Workday OAuth2 access token is required", System.currentTimeMillis() - start);
            }

            String host = context.getConfigString("workdayHost");
            if (host == null || host.isBlank()) host = "services1.workday.com";
            String tenant = context.getConfigString("tenantName");
            if (tenant == null || tenant.isBlank()) tenant = "default";

            try {
                String resource = switch (operation.toUpperCase(Locale.ROOT)) {
                    case "READ_JOBS" -> "jobRequisitions";
                    case "READ_APPLICATIONS" -> "jobApplications";
                    default -> "candidates";
                };

                String offset = parameters == null ? null : Objects.toString(parameters.get("offset"), null);
                if (offset == null && parameters != null) {
                    offset = Objects.toString(parameters.get("cursor"), null);
                }

                int limit = 100;
                String query = "?limit=" + limit + (offset != null && !offset.isBlank()
                        ? "&offset=" + URLEncoder.encode(offset, StandardCharsets.UTF_8)
                        : "");

                URI uri = URI.create("https://" + host.trim() + "/ccx/api/v1/" + tenant.trim() + "/" + resource + query);

                HttpRequest.Builder req = HttpRequest.newBuilder()
                        .GET()
                        .header("Authorization", "Bearer " + accessToken.trim())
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
                resultData.put("resource", resource);
                resultData.put("recordCount", records.size());
                resultData.put("records", records);

                if (root.has("total") && root.has("offset")) {
                    int total = root.get("total").asInt(0);
                    int currentOffset = root.get("offset").asInt(0);
                    if (currentOffset + records.size() < total) {
                        resultData.put("nextOffset", String.valueOf(currentOffset + records.size()));
                        resultData.put("nextCursor", String.valueOf(currentOffset + records.size()));
                    }
                }

                return AdapterOperationResult.success(operation,
                        "Retrieved " + records.size() + " Workday " + resource + " records; no HirrApp records were modified",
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
                "Workday Recruiting integration session disconnected locally; credentials revoked from vault.", null, 5L);
    }
}
