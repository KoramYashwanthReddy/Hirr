package com.hyrrapp.modules.integration.docs.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.docs.dto.ExplorerExecutionRequest;
import com.hyrrapp.modules.integration.docs.dto.ExplorerExecutionResponse;
import com.hyrrapp.modules.integration.docs.service.IntegrationApiExplorerService;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.governance.service.IntegrationGovernanceAuditService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
public class IntegrationApiExplorerServiceImpl implements IntegrationApiExplorerService {

    private static final int MAX_RESPONSE_BYTES = 64 * 1024; // 64 KiB
    private static final Set<String> ALLOWED_PREFIXES = Set.of(
            "/api/v1/integrations",
            "/api/v1/webhooks",
            "/api/v1/automation",
            "/api/v1/eventbus"
    );

    private static final Set<String> SENSITIVE_FIELD_NAMES = Set.of(
            "password", "secret", "rawkey", "rawapikey", "token", "accesstoken",
            "refreshtoken", "privatekey", "clientsecret", "authorization",
            "credential", "cvv"
    );

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired(required = false)
    private IntegrationGovernanceAuditService auditService;

    @Value("${server.port:8080}")
    private int serverPort;

    public IntegrationApiExplorerServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public ExplorerExecutionResponse executeRequest(UserPrincipal principal, ExplorerExecutionRequest request, String callerAuthHeader) {
        long startTime = System.currentTimeMillis();

        if (request == null || request.getMethod() == null || request.getPath() == null) {
            return buildErrorResponse(400, "Bad Request", "HTTP method and path are strictly required", startTime);
        }

        String method = request.getMethod().trim().toUpperCase();
        String path = request.getPath().trim();

        // 1. SSRF & Path Security Enforcement
        if (path.contains("://") || path.startsWith("//") || path.contains("..") || path.contains("file:") || path.contains("localhost") || path.contains("127.0.0.1")) {
            log.warn("Blocked SSRF/invalid path attempt in API Explorer: {}", path);
            return buildErrorResponse(400, "Invalid Path", "Absolute URLs and path traversal sequences are strictly forbidden. Only relative API paths are allowed.", startTime);
        }

        if (!path.startsWith("/")) {
            path = "/" + path;
        }

        final String normalizedPath = path;
        boolean allowedPath = ALLOWED_PREFIXES.stream().anyMatch(prefix -> normalizedPath.equals(prefix) || normalizedPath.startsWith(prefix + "/"));
        if (!allowedPath) {
            log.warn("Path outside approved API Explorer whitelist: {}", normalizedPath);
            return buildErrorResponse(403, "Forbidden Path", "Path must belong to approved domains: /api/v1/integrations/, /api/v1/webhooks/, /api/v1/automation/, or /api/v1/eventbus/", startTime);
        }

        // 2. State-Mutating Confirmation Enforcement
        boolean isMutating = Set.of("POST", "PUT", "PATCH", "DELETE").contains(method);
        if (isMutating && !request.isConfirmedMutation()) {
            return buildErrorResponse(400, "Confirmation Required", "State-mutating operation (" + method + ") requires explicit confirmation before execution to prevent accidental modifications.", startTime);
        }

        // 3. Build Query Parameters
        StringBuilder urlBuilder = new StringBuilder("http://127.0.0.1:").append(serverPort).append(normalizedPath);
        if (request.getQueryParams() != null && !request.getQueryParams().isEmpty()) {
            urlBuilder.append("?");
            StringJoiner joiner = new StringJoiner("&");
            for (Map.Entry<String, String> entry : request.getQueryParams().entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    joiner.add(urlEncode(entry.getKey()) + "=" + urlEncode(entry.getValue()));
                }
            }
            urlBuilder.append(joiner);
        }

        try {
            HttpRequest.Builder httpReqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(urlBuilder.toString()))
                    .timeout(Duration.ofSeconds(10));

            // Content-Type & Accept
            httpReqBuilder.header("Accept", "application/json");

            // Attach caller authentication
            boolean authSet = false;
            if (request.getHeaders() != null) {
                for (Map.Entry<String, String> h : request.getHeaders().entrySet()) {
                    if (h.getKey() != null && h.getValue() != null && !h.getKey().equalsIgnoreCase("Host")) {
                        httpReqBuilder.header(h.getKey(), h.getValue());
                        if (h.getKey().equalsIgnoreCase("Authorization") || h.getKey().equalsIgnoreCase("X-API-KEY")) {
                            authSet = true;
                        }
                    }
                }
            }

            if (!authSet && callerAuthHeader != null && !callerAuthHeader.isBlank()) {
                httpReqBuilder.header("Authorization", callerAuthHeader);
            }

            // HTTP Method & Body
            HttpRequest.BodyPublisher bodyPublisher = HttpRequest.BodyPublishers.noBody();
            if (isMutating && request.getBody() != null && !request.getBody().isBlank()) {
                httpReqBuilder.header("Content-Type", "application/json");
                bodyPublisher = HttpRequest.BodyPublishers.ofString(request.getBody(), StandardCharsets.UTF_8);
            }

            switch (method) {
                case "GET" -> httpReqBuilder.GET();
                case "POST" -> httpReqBuilder.POST(bodyPublisher);
                case "PUT" -> httpReqBuilder.PUT(bodyPublisher);
                case "DELETE" -> httpReqBuilder.DELETE();
                case "PATCH" -> httpReqBuilder.method("PATCH", bodyPublisher);
                default -> {
                    return buildErrorResponse(405, "Method Not Allowed", "Unsupported HTTP method: " + method, startTime);
                }
            }

            HttpResponse<InputStream> response = httpClient.send(httpReqBuilder.build(), HttpResponse.BodyHandlers.ofInputStream());
            long durationMs = System.currentTimeMillis() - startTime;

            byte[] rawBytes;
            try (InputStream is = response.body()) {
                rawBytes = readBounded(is);
            }

            String bodyText = new String(rawBytes, StandardCharsets.UTF_8);
            AtomicInteger redactedCount = new AtomicInteger(0);
            Object parsedBody;

            if (bodyText.trim().startsWith("{") || bodyText.trim().startsWith("[")) {
                try {
                    JsonNode node = objectMapper.readTree(bodyText);
                    redactSensitiveFields(node, redactedCount);
                    parsedBody = objectMapper.treeToValue(node, Object.class);
                } catch (Exception e) {
                    parsedBody = bodyText;
                }
            } else {
                parsedBody = bodyText;
            }

            Map<String, String> responseHeaders = new LinkedHashMap<>();
            response.headers().map().forEach((k, v) -> {
                if (!k.equalsIgnoreCase("Set-Cookie") && !k.equalsIgnoreCase("Authorization")) {
                    responseHeaders.put(k, String.join(", ", v));
                }
            });

            // Record audit log if mutating
            if (isMutating && auditService != null && principal != null) {
                try {
                    com.hyrrapp.modules.integration.governance.dto.RecordAuditEventRequest auditReq =
                            com.hyrrapp.modules.integration.governance.dto.RecordAuditEventRequest.builder()
                                    .eventType(GovernanceEventType.INTEGRATION_UPDATED)
                                    .severity(GovernanceEventSeverity.INFO)
                                    .actorUserId(principal.getId())
                                    .actorEmail(principal.getEmail())
                                    .actorRole(principal.getRole() != null ? principal.getRole().name() : null)
                                    .resourceType("API_EXPLORER_MUTATION")
                                    .resourceId(normalizedPath)
                                    .outcome(response.statusCode() < 400 ? GovernanceOutcome.SUCCESS : GovernanceOutcome.FAILURE)
                                    .actionSummary("Executed via Interactive API Explorer: " + method + " " + normalizedPath)
                                    .build();
                    auditService.recordEvent(auditReq);
                } catch (Exception ex) {
                    log.warn("Failed to audit API Explorer execution: {}", ex.getMessage());
                }
            }

            return ExplorerExecutionResponse.builder()
                    .status(response.statusCode())
                    .statusText("HTTP " + response.statusCode())
                    .durationMs(durationMs)
                    .headers(responseHeaders)
                    .responseBody(parsedBody)
                    .redactedCount(redactedCount.get())
                    .error(response.statusCode() >= 400)
                    .errorMessage(response.statusCode() >= 400 ? "Remote endpoint returned status " + response.statusCode() : null)
                    .build();

        } catch (java.net.http.HttpTimeoutException ex) {
            return buildErrorResponse(504, "Gateway Timeout", "Request timed out after 10000ms", startTime);
        } catch (Exception ex) {
            log.error("API Explorer execution error: {}", ex.getMessage(), ex);
            return buildErrorResponse(500, "Internal Server Error", "Execution failed: " + ex.getMessage(), startTime);
        }
    }

    private byte[] readBounded(InputStream input) throws java.io.IOException {
        byte[] buffer = new byte[4096];
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_RESPONSE_BYTES) {
                out.write(buffer, 0, read);
                break;
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private void redactSensitiveFields(JsonNode node, AtomicInteger count) {
        if (node == null) return;

        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            List<String> fieldNames = new ArrayList<>();
            objectNode.fieldNames().forEachRemaining(fieldNames::add);

            for (String fieldName : fieldNames) {
                String lower = fieldName.toLowerCase().replaceAll("[^a-z]", "");
                boolean isSensitive = SENSITIVE_FIELD_NAMES.stream().anyMatch(lower::contains);

                if (isSensitive) {
                    objectNode.put(fieldName, "[REDACTED_BY_EXPLORER]");
                    count.incrementAndGet();
                } else {
                    redactSensitiveFields(objectNode.get(fieldName), count);
                }
            }
        } else if (node.isArray()) {
            ArrayNode arrayNode = (ArrayNode) node;
            for (JsonNode child : arrayNode) {
                redactSensitiveFields(child, count);
            }
        }
    }

    private ExplorerExecutionResponse buildErrorResponse(int status, String statusText, String message, long startTime) {
        return ExplorerExecutionResponse.builder()
                .status(status)
                .statusText(statusText)
                .durationMs(System.currentTimeMillis() - startTime)
                .headers(Map.of("Content-Type", "application/json"))
                .responseBody(Map.of("error", statusText, "message", message))
                .redactedCount(0)
                .error(true)
                .errorMessage(message)
                .build();
    }

    private String urlEncode(String value) {
        try {
            return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return value;
        }
    }
}
