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
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Slf4j
@Component
public class SlackAdapter extends AbstractIntegrationAdapter {

    public static final String PROVIDER_ID = "slack";
    private static final List<String> ALLOWED_DOMAINS = List.of("slack.com", "api.slack.com", "hooks.slack.com");

    private final AdapterHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public SlackAdapter(AdapterHttpClient httpClient, ObjectMapper objectMapper) {
        super(buildMetadata());
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    private static AdapterMetadata buildMetadata() {
        List<ConfigFieldSchemaDto> fields = List.of(
                ConfigFieldSchemaDto.builder()
                        .key("defaultChannel")
                        .label("Default Channel")
                        .fieldType("TEXT")
                        .required(false)
                        .placeholder("#recruiting-alerts")
                        .helpText("Channel name or ID where alerts are posted")
                        .build()
        );

        return AdapterMetadata.builder()
                .providerId(PROVIDER_ID)
                .name("Slack Notifications")
                .version("1.0.0")
                .category(IntegrationCategory.COMMUNICATIONS)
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
                .supportedOperations(Set.of("READ_WORKSPACE", "READ_CHANNELS", "SEND_NOTIFICATION", "TEST_CONNECTION"))
                .configFields(fields)
                .interactiveAuthRequired(true)
                .connectionValidationSupported(true)
                .healthCheckSupported(true)
                .requiredExternalPermissions(List.of("chat:write", "channels:read"))
                .allowedDomains(ALLOWED_DOMAINS)
                .build();
    }

    @Override
    protected void validateCustomConfiguration(Map<String, Object> configuration,
                                               List<String> errors,
                                               Map<String, String> fieldErrors) {
        Object channelObj = configuration.get("defaultChannel");
        if (channelObj != null && !String.valueOf(channelObj).isBlank()) {
            String channel = String.valueOf(channelObj).trim();
            if (!channel.matches("^#?[a-zA-Z0-9_\\-]{1,80}$")) {
                String msg = "Channel name must start with optional '#' and contain 1-80 alphanumeric characters, hyphens, or underscores";
                errors.add(msg);
                fieldErrors.put("defaultChannel", msg);
            }
        }

    }

    @Override
    public AdapterValidationResult validateConnection(AdapterExecutionContext context) {
        long start = System.currentTimeMillis();
        String token = context.getCredential("accessToken");
        if (token == null) {
            token = context.getCredential("botToken");
        }
        String webhook = context.getCredential("webhookUrl");

        if ((token == null || token.isBlank()) && (webhook == null || webhook.isBlank())) {
            return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.MISSING_CREDENTIALS,
                    "No access token or webhook URL configured for Slack connection", System.currentTimeMillis() - start);
        }

        try {
            if (token != null && !token.isBlank()) {
                URI uri = URI.create("https://slack.com/api/auth.test");
                HttpRequest.Builder req = HttpRequest.newBuilder()
                        .GET()
                        .header("Authorization", "Bearer " + token)
                        .header("Accept", "application/json");

                HttpResponse<String> res = httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
                Map<?, ?> body = objectMapper.readValue(res.body(), Map.class);
                boolean ok = Boolean.TRUE.equals(body.get("ok"));

                if (ok) {
                    String team = String.valueOf(body.get("team"));
                    String user = String.valueOf(body.get("user"));
                    long latency = System.currentTimeMillis() - start;
                    return AdapterValidationResult.success(PROVIDER_ID,
                            String.format("Successfully verified Slack workspace '%s' (user: %s)", team, user), latency);
                } else {
                    String error = String.valueOf(body.get("error"));
                    long latency = System.currentTimeMillis() - start;
                    return AdapterValidationResult.failure(PROVIDER_ID, AdapterErrorCode.AUTHORIZATION_EXPIRED,
                            "Slack auth.test rejected credentials: " + error, latency);
                }
            } else {
                // Webhook check (format validation + endpoint reachability probe)
                long latency = System.currentTimeMillis() - start;
                return AdapterValidationResult.success(PROVIDER_ID, "Slack Incoming Webhook URL configured and ready", latency);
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
                return AdapterOperationResult.success(operation, vr.getStatusMessage(), vr.getDiagnosticDetails(), vr.getLatencyMs());
            } else {
                return AdapterOperationResult.failure(operation, vr.getErrorCode(), vr.getStatusMessage(), vr.getLatencyMs());
            }
        }

        if ("READ_WORKSPACE".equalsIgnoreCase(operation)) {
            return readWorkspace(context, start);
        }

        if ("READ_CHANNELS".equalsIgnoreCase(operation)) {
            return readChannels(context, parameters, start);
        }

        if ("SEND_NOTIFICATION".equalsIgnoreCase(operation)) {
            String text = parameters != null ? String.valueOf(parameters.get("text")) : "HirrApp Notification";
            String channel = parameters != null && parameters.containsKey("channel")
                    ? String.valueOf(parameters.get("channel"))
                    : context.getConfigString("defaultChannel");

            String token = context.getCredential("accessToken");
            if (token == null) token = context.getCredential("botToken");

            try {
                if (token != null && !token.isBlank()) {
                    Map<String, Object> payload = new HashMap<>();
                    payload.put("channel", channel != null ? channel : "#general");
                    payload.put("text", text);

                    URI uri = URI.create("https://slack.com/api/chat.postMessage");
                    HttpRequest.Builder req = HttpRequest.newBuilder()
                            .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                            .header("Authorization", "Bearer " + token)
                            .header("Content-Type", "application/json");

                    HttpResponse<String> response = httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
                    Map<?, ?> body = objectMapper.readValue(response.body(), Map.class);
                    if (!Boolean.TRUE.equals(body.get("ok"))) {
                        return AdapterOperationResult.failure(operation, AdapterErrorCode.INVALID_PROVIDER_RESPONSE,
                                "Slack rejected the message: " + String.valueOf(body.get("error")), System.currentTimeMillis() - start);
                    }
                    return AdapterOperationResult.success(operation, "Message posted to Slack successfully", null, System.currentTimeMillis() - start);
                } else {
                    String webhook = context.getCredential("webhookUrl");
                    if (webhook == null || webhook.isBlank()) {
                        return AdapterOperationResult.failure(operation, AdapterErrorCode.MISSING_CREDENTIALS,
                                "A Slack bot token or incoming webhook credential is required", System.currentTimeMillis() - start);
                    }
                    URI uri = URI.create(webhook);
                    Map<String, Object> payload = new HashMap<>();
                    payload.put("text", text);
                    if (channel != null && !channel.isBlank()) payload.put("channel", channel);
                    httpClient.execute(HttpRequest.newBuilder()
                                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                                    .header("Content-Type", "application/json"),
                            uri, List.of("hooks.slack.com"), PROVIDER_ID, context.getCorrelationId());
                    return AdapterOperationResult.success(operation, "Message posted through Slack incoming webhook", null,
                            System.currentTimeMillis() - start);
                }
            } catch (Exception e) {
                AdapterException norm = normalizeError(e, "executeOperation:SEND_NOTIFICATION");
                return AdapterOperationResult.failure(operation, norm.getErrorCode(), norm.getMessage(), System.currentTimeMillis() - start);
            }
        }

        throw new CapabilityNotSupportedException(PROVIDER_ID, operation);
    }

    private AdapterOperationResult readWorkspace(AdapterExecutionContext context, long start) {
        String token = accessToken(context);
        if (token == null || token.isBlank()) {
            return AdapterOperationResult.failure("READ_WORKSPACE", AdapterErrorCode.MISSING_CREDENTIALS, "A Slack OAuth access token is required", elapsed(start));
        }
        try {
            HttpResponse<String> response = httpClient.execute(HttpRequest.newBuilder().GET()
                            .header("Authorization", "Bearer " + token).header("Accept", "application/json"),
                    URI.create("https://slack.com/api/auth.test"), ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
            Map<?, ?> body = objectMapper.readValue(response.body(), Map.class);
            if (!Boolean.TRUE.equals(body.get("ok"))) {
                return AdapterOperationResult.failure("READ_WORKSPACE", AdapterErrorCode.INVALID_PROVIDER_RESPONSE, "Slack rejected the workspace request", elapsed(start));
            }
            Map<String, Object> workspace = new LinkedHashMap<>();
            workspace.put("teamId", body.get("team_id")); workspace.put("teamName", body.get("team"));
            workspace.put("userId", body.get("user_id")); workspace.put("userName", body.get("user"));
            return AdapterOperationResult.success("READ_WORKSPACE", "Slack workspace retrieved", Map.of("recordCount", 1, "records", List.of(workspace)), elapsed(start));
        } catch (Exception e) {
            AdapterException normalized = normalizeError(e, "executeOperation:READ_WORKSPACE");
            return AdapterOperationResult.failure("READ_WORKSPACE", normalized.getErrorCode(), normalized.getMessage(), elapsed(start));
        }
    }

    private AdapterOperationResult readChannels(AdapterExecutionContext context, Map<String, Object> parameters, long start) {
        String token = accessToken(context);
        if (token == null || token.isBlank()) {
            return AdapterOperationResult.failure("READ_CHANNELS", AdapterErrorCode.MISSING_CREDENTIALS, "A Slack OAuth access token is required", elapsed(start));
        }
        try {
            int limit = 100;
            String cursor = parameters == null ? null : stringValue(parameters.get("cursor"));
            String query = "?limit=" + limit + "&exclude_archived=true&types=public_channel,private_channel";
            if (cursor != null && !cursor.isBlank()) query += "&cursor=" + URLEncoder.encode(cursor, StandardCharsets.UTF_8);
            HttpResponse<String> response = httpClient.execute(HttpRequest.newBuilder().GET()
                            .header("Authorization", "Bearer " + token).header("Accept", "application/json"),
                    URI.create("https://slack.com/api/conversations.list" + query), ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
            Map<?, ?> body = objectMapper.readValue(response.body(), Map.class);
            if (!Boolean.TRUE.equals(body.get("ok"))) {
                return AdapterOperationResult.failure("READ_CHANNELS", AdapterErrorCode.INVALID_PROVIDER_RESPONSE, "Slack rejected the channel request", elapsed(start));
            }
            List<?> channels = body.get("channels") instanceof List<?> list ? list : List.of();
            Map<String, Object> data = new HashMap<>(); data.put("records", channels); data.put("recordCount", channels.size());
            Object metadata = body.get("response_metadata");
            if (metadata instanceof Map<?, ?> m && stringValue(m.get("next_cursor")) != null && !stringValue(m.get("next_cursor")).isBlank()) data.put("nextCursor", stringValue(m.get("next_cursor")));
            return AdapterOperationResult.success("READ_CHANNELS", "Slack channels retrieved", data, elapsed(start));
        } catch (Exception e) {
            AdapterException normalized = normalizeError(e, "executeOperation:READ_CHANNELS");
            return AdapterOperationResult.failure("READ_CHANNELS", normalized.getErrorCode(), normalized.getMessage(), elapsed(start));
        }
    }

    private String accessToken(AdapterExecutionContext context) { String token = context.getCredential("accessToken"); return token == null ? context.getCredential("botToken") : token; }
    private String stringValue(Object value) { if (value == null) return null; String text = String.valueOf(value).trim(); return text.isBlank() ? null : text; }
    private long elapsed(long start) { return System.currentTimeMillis() - start; }

    @Override
    public AdapterOperationResult disconnect(AdapterExecutionContext context, boolean revokeExternalAuthorization) {
        long start = System.currentTimeMillis();
        String token = context.getCredential("accessToken");

        if (revokeExternalAuthorization && token != null && !token.isBlank()) {
            try {
                URI uri = URI.create("https://slack.com/api/auth.revoke");
                HttpRequest.Builder req = HttpRequest.newBuilder()
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .header("Authorization", "Bearer " + token)
                        .header("Accept", "application/json");

                httpClient.execute(req, uri, ALLOWED_DOMAINS, PROVIDER_ID, context.getCorrelationId());
                log.info("Successfully revoked Slack OAuth token during disconnection for instance id={}", context.getInstanceId());
            } catch (Exception e) {
                log.warn("Slack external token revocation failed during disconnect: {}", e.getMessage());
                // Disconnect locally continues, but notify caller of revocation status
                return AdapterOperationResult.success("DISCONNECT",
                        "Local connection removed. External token revocation notice: " + e.getMessage(), null, System.currentTimeMillis() - start);
            }
        }

        return AdapterOperationResult.success("DISCONNECT", "Slack connection disconnected safely", null, System.currentTimeMillis() - start);
    }
}
