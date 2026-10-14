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
import java.net.URLEncoder;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Slf4j
@Component
public class GreenhouseAtsAdapter extends AbstractIntegrationAdapter {

    public static final String PROVIDER_ID = "greenhouse-ats";
    private static final List<String> ALLOWED_DOMAINS = List.of("harvest.greenhouse.io");

    private final AdapterHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public GreenhouseAtsAdapter(AdapterHttpClient httpClient, ObjectMapper objectMapper) {
        super(buildMetadata());
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    private static AdapterMetadata buildMetadata() {
        List<ConfigFieldSchemaDto> fields = List.of(
                ConfigFieldSchemaDto.builder()
                        .key("onBehalfOfUserId")
                        .label("Greenhouse User ID (optional)")
                        .fieldType("TEXT")
                        .required(false)
                        .placeholder("1234567")
                        .helpText("Optional Greenhouse user identity for the partner authorization context; this adapter performs read-only operations")
                        .build()
        );

        return AdapterMetadata.builder()
                .providerId(PROVIDER_ID)
                .name("Greenhouse Recruiting ATS")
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
                .requiredExternalPermissions(List.of("Harvest v3 read access to jobs, candidates, and applications"))
                .allowedDomains(ALLOWED_DOMAINS)
                .build();
    }

    @Override
    public AdapterValidationResult validateConnection(AdapterExecutionContext context) {
        long start = System.currentTimeMillis();
        String accessToken = context.getCredential("accessToken");

        if (accessToken == null || accessToken.isBlank()) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.MISSING_CREDENTIALS,
                    "Greenhouse Harvest v3 OAuth access token is missing. Connect the integration through OAuth.",
                    System.currentTimeMillis() - start);
        }

        try {
            URI uri = URI.create("https://harvest.greenhouse.io/v3/candidates?per_page=1");

            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .GET()
                    .header("Authorization", "Bearer " + accessToken.trim())
                    .header("Accept", "application/json");

            HttpResponse<String> res = httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
            long latency = System.currentTimeMillis() - start;

            return AdapterValidationResult.success(PROVIDER_ID,
                    "Successfully authenticated against Greenhouse Harvest v3 API (status " + res.statusCode() + ")", latency);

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
                return AdapterOperationResult.failure(operation, AdapterErrorCode.MISSING_CREDENTIALS,
                        "Greenhouse Harvest v3 OAuth access token is required", System.currentTimeMillis() - start);
            }
            try {
                String resource = switch (operation.toUpperCase(Locale.ROOT)) {
                    case "READ_JOBS" -> "job_posts";
                    case "READ_APPLICATIONS" -> "applications";
                    default -> "candidates";
                };
                String cursor = parameters == null ? null : Objects.toString(parameters.get("cursor"), null);
                String query = cursor == null || cursor.isBlank() ? "?per_page=100" : "?cursor=" + URLEncoder.encode(cursor, StandardCharsets.UTF_8);
                URI uri = URI.create("https://harvest.greenhouse.io/v3/" + resource + query);

                HttpRequest.Builder req = HttpRequest.newBuilder()
                        .GET()
                        .header("Authorization", "Bearer " + accessToken.trim())
                        .header("Accept", "application/json");

                HttpResponse<String> res = httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
                List<Map<String, Object>> records = objectMapper.readValue(res.body(), List.class);

                Map<String, Object> data = new HashMap<>();
                data.put("resource", resource);
                data.put("recordCount", records.size());
                data.put("records", records);
                extractNextCursor(res).ifPresent(next -> data.put("nextCursor", next));
                return AdapterOperationResult.success(operation,
                        "Retrieved " + records.size() + " Greenhouse " + resource + " records; no HirrApp records were created",
                        data, System.currentTimeMillis() - start);
            } catch (Exception e) {
                AdapterException norm = normalizeError(e, "executeOperation:" + operation);
                return AdapterOperationResult.failure(operation, norm.getErrorCode(), norm.getMessage(), System.currentTimeMillis() - start);
            }
        }

        throw new CapabilityNotSupportedException(PROVIDER_ID, operation);
    }

    private Optional<String> extractNextCursor(HttpResponse<String> response) {
        return response.headers().firstValue("Link").flatMap(link -> {
            try {
                for (String part : link.split(",")) {
                    if (part.contains("rel=\"next\"") || part.contains("rel=next")) {
                        String url = part.substring(part.indexOf('<') + 1, part.indexOf('>'));
                        String query = URI.create(url).getQuery();
                        if (query != null) {
                            for (String item : query.split("&")) {
                                if (item.startsWith("cursor=")) return Optional.of(URLDecoder.decode(item.substring(7), StandardCharsets.UTF_8));
                            }
                        }
                    }
                }
            } catch (Exception ignored) { }
            return Optional.empty();
        });
    }

    @Override
    public AdapterOperationResult disconnect(AdapterExecutionContext context, boolean revokeExternalAuthorization) {
        return AdapterOperationResult.success("DISCONNECT",
                "Greenhouse Harvest OAuth connection removed locally; remote authorization revocation is handled by the existing OAuth lifecycle.",
                null, 10L);
    }
}
