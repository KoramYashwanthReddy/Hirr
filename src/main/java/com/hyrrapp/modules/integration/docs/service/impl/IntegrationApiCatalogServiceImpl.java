package com.hyrrapp.modules.integration.docs.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.hyrrapp.modules.integration.docs.dto.*;
import com.hyrrapp.modules.integration.docs.service.IntegrationApiCatalogService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationApiCatalogServiceImpl implements IntegrationApiCatalogService {

    private final ObjectMapper objectMapper;
    private final List<ApiDomainCatalogDto> domains = new ArrayList<>();
    private final Map<String, ApiEndpointDocDto> endpointIndex = new HashMap<>();

    @PostConstruct
    public void init() {
        buildCatalog();
    }

    @Override
    public List<ApiDomainCatalogDto> getCatalog() {
        return Collections.unmodifiableList(domains);
    }

    @Override
    public ApiEndpointDocDto getEndpointById(String id) {
        return endpointIndex.get(id);
    }

    @Override
    public ApiDocsMetricsDto getMetrics() {
        int total = endpointIndex.size();
        int mutating = (int) endpointIndex.values().stream().filter(ApiEndpointDocDto::isMutating).count();
        int read = total - mutating;

        Map<String, Integer> byDomain = domains.stream()
                .collect(Collectors.toMap(ApiDomainCatalogDto::getName, ApiDomainCatalogDto::getEndpointCount));

        Map<String, Integer> byMethod = endpointIndex.values().stream()
                .collect(Collectors.groupingBy(ApiEndpointDocDto::getMethod, Collectors.collectingAndThen(Collectors.counting(), Long::intValue)));

        return ApiDocsMetricsDto.builder()
                .totalEndpoints(total)
                .totalDomains(domains.size())
                .mutatingEndpointsCount(mutating)
                .readEndpointsCount(read)
                .totalWebhookEvents(5)
                .openApiVersion("3.0.3")
                .platformApiVersion("v1")
                .endpointsByDomain(byDomain)
                .endpointsByMethod(byMethod)
                .build();
    }

    @Override
    public String generateOpenApiSpecJson() {
        try {
            Map<String, Object> openApi = new LinkedHashMap<>();
            openApi.put("openapi", "3.0.3");

            Map<String, Object> info = new LinkedHashMap<>();
            info.put("title", "HirrApp Enterprise Integration Platform API");
            info.put("description", "Comprehensive REST API specification for HirrApp's Enterprise Integration Platform, providing credential vaulting, OAuth account linking, webhook delivery with HMAC-SHA256 signing, environment configuration promotion, version change management, and cryptographic audit governance.");
            info.put("version", "1.0.0");
            info.put("contact", Map.of("name", "HirrApp Developer Platform Team", "email", "integrations@hyrrapp.com"));
            openApi.put("info", info);

            openApi.put("servers", List.of(
                    Map.of("url", "http://localhost:8080", "description", "Local Development Server"),
                    Map.of("url", "https://api.hyrrapp.com", "description", "Production Enterprise Gateway")
            ));

            List<Map<String, String>> tags = domains.stream()
                    .map(d -> Map.of("name", d.getTag(), "description", d.getDescription()))
                    .collect(Collectors.toList());
            openApi.put("tags", tags);

            // Group paths
            Map<String, Map<String, Object>> paths = new LinkedHashMap<>();
            for (ApiEndpointDocDto ep : endpointIndex.values()) {
                String path = ep.getPath();
                paths.computeIfAbsent(path, k -> new LinkedHashMap<>());

                Map<String, Object> operation = new LinkedHashMap<>();
                operation.put("tags", List.of(ep.getDomain()));
                operation.put("summary", ep.getSummary());
                operation.put("description", ep.getDescription());
                operation.put("operationId", ep.getId());

                if (ep.isDeprecated()) {
                    operation.put("deprecated", true);
                }

                // Security requirement
                if ("None".equalsIgnoreCase(ep.getAuthRequirement())) {
                    operation.put("security", Collections.emptyList());
                } else {
                    operation.put("security", List.of(
                            Map.of("BearerAuth", Collections.emptyList()),
                            Map.of("ApiKeyAuth", Collections.emptyList())
                    ));
                }

                // Parameters
                if (ep.getParameters() != null && !ep.getParameters().isEmpty()) {
                    List<Map<String, Object>> params = new ArrayList<>();
                    for (ApiParameterDocDto p : ep.getParameters()) {
                        Map<String, Object> param = new LinkedHashMap<>();
                        param.put("name", p.getName());
                        param.put("in", p.getIn());
                        param.put("required", p.isRequired());
                        param.put("description", p.getDescription());
                        param.put("schema", Map.of("type", p.getType()));
                        if (p.getExample() != null) {
                            param.put("example", p.getExample());
                        }
                        params.add(param);
                    }
                    operation.put("parameters", params);
                }

                // Request Body
                if (ep.isMutating() && ep.getRequestSchema() != null) {
                    Map<String, Object> reqBody = new LinkedHashMap<>();
                    reqBody.put("required", true);
                    reqBody.put("content", Map.of("application/json", Map.of(
                            "schema", ep.getRequestSchema(),
                            "example", ep.getSampleRequest() != null ? ep.getSampleRequest() : "{}"
                    )));
                    operation.put("requestBody", reqBody);
                }

                // Responses
                Map<String, Object> responses = new LinkedHashMap<>();
                Map<String, Object> successRes = new LinkedHashMap<>();
                String mainCode = ep.isMutating() && "POST".equalsIgnoreCase(ep.getMethod()) ? "201" : "200";
                successRes.put("description", ep.getStatusCodes() != null ? ep.getStatusCodes().getOrDefault(mainCode, "Successful operation") : "Successful operation");
                if (ep.getResponseSchema() != null) {
                    successRes.put("content", Map.of("application/json", Map.of(
                            "schema", ep.getResponseSchema(),
                            "example", ep.getSampleResponse() != null ? ep.getSampleResponse() : "{}"
                    )));
                }
                responses.put(mainCode, successRes);

                // Standard error responses
                responses.put("400", Map.of("description", "Bad Request — Invalid parameters or payload validation failure"));
                responses.put("401", Map.of("description", "Unauthorized — Missing or expired Bearer token or API key"));
                responses.put("403", Map.of("description", "Forbidden — Insufficient role permissions or cross-tenant access violation"));
                responses.put("404", Map.of("description", "Not Found — Requested resource does not exist"));
                responses.put("429", Map.of("description", "Too Many Requests — Rate limit threshold exceeded"));
                responses.put("500", Map.of("description", "Internal Server Error — Unhandled server exception"));

                operation.put("responses", responses);
                paths.get(path).put(ep.getMethod().toLowerCase(), operation);
            }
            openApi.put("paths", paths);

            // Components
            Map<String, Object> components = new LinkedHashMap<>();
            Map<String, Object> securitySchemes = new LinkedHashMap<>();
            securitySchemes.put("BearerAuth", Map.of(
                    "type", "http",
                    "scheme", "bearer",
                    "bearerFormat", "JWT",
                    "description", "Standard HirrApp User JWT token passed in Authorization: Bearer <token>"
            ));
            securitySchemes.put("ApiKeyAuth", Map.of(
                    "type", "apiKey",
                    "in", "header",
                    "name", "X-API-KEY",
                    "description", "HirrApp Integration API key passed in X-API-KEY header (e.g. hr_live_...)"
            ));
            components.put("securitySchemes", securitySchemes);
            openApi.put("components", components);

            ObjectMapper mapper = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
            return mapper.writeValueAsString(openApi);
        } catch (Exception e) {
            log.error("Failed to generate OpenAPI specification: {}", e.getMessage(), e);
            return "{\"error\": \"Unable to generate OpenAPI specification: " + e.getMessage() + "\"}";
        }
    }

    @Override
    public List<ApiCodeExampleDto> getCodeExamples(String domain) {
        List<ApiCodeExampleDto> examples = new ArrayList<>();

        examples.add(ApiCodeExampleDto.builder()
                .language("curl")
                .title("cURL — Authentication & Query")
                .description("Sample cURL command using Bearer authentication and standard JSON headers.")
                .code("""
                curl -X GET "https://api.hyrrapp.com/api/v1/integrations" \\
                  -H "Authorization: Bearer YOUR_ACCESS_TOKEN" \\
                  -H "Accept: application/json"
                """)
                .build());

        examples.add(ApiCodeExampleDto.builder()
                .language("javascript")
                .title("JavaScript (Fetch API)")
                .description("Modern asynchronous JavaScript with error handling and Bearer token headers.")
                .code("""
                async function listIntegrations() {
                    const response = await fetch('https://api.hyrrapp.com/api/v1/integrations', {
                        method: 'GET',
                        headers: {
                            'Authorization': 'Bearer YOUR_ACCESS_TOKEN',
                            'Accept': 'application/json'
                        }
                    });
                    
                    if (!response.ok) {
                        const error = await response.json();
                        throw new Error(`API Error [${response.status}]: ${error.message}`);
                    }
                    
                    const data = await response.json();
                    return data.data;
                }
                """)
                .build());

        examples.add(ApiCodeExampleDto.builder()
                .language("java")
                .title("Java 21 — HttpClient")
                .description("Production-grade Java 21 HTTP Client with timeouts and status validation.")
                .code("""
                import java.net.URI;
                import java.net.http.*;
                import java.time.Duration;

                public class HirrAppClient {
                    private final HttpClient client = HttpClient.newBuilder()
                            .connectTimeout(Duration.ofSeconds(5))
                            .build();

                    public String fetchIntegrations(String token) throws Exception {
                        HttpRequest request = HttpRequest.newBuilder()
                                .uri(URI.create("https://api.hyrrapp.com/api/v1/integrations"))
                                .timeout(Duration.ofSeconds(10))
                                .header("Authorization", "Bearer " + token)
                                .header("Accept", "application/json")
                                .GET()
                                .build();

                        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                        if (response.statusCode() != 200) {
                            throw new RuntimeException("API error: " + response.statusCode() + " -> " + response.body());
                        }
                        return response.body();
                    }
                }
                """)
                .build());

        examples.add(ApiCodeExampleDto.builder()
                .language("python")
                .title("Python 3 — Requests")
                .description("Clean Python requests invocation with standard timeout and status code check.")
                .code("""
                import requests

                def get_integrations(api_token: str = "YOUR_ACCESS_TOKEN") -> dict:
                    url = "https://api.hyrrapp.com/api/v1/integrations"
                    headers = {
                        "Authorization": f"Bearer {api_token}",
                        "Accept": "application/json"
                    }
                    response = requests.get(url, headers=headers, timeout=10)
                    response.raise_for_status()
                    return response.json().get("data", {})
                """)
                .build());

        return examples;
    }

    private void buildCatalog() {
        domains.clear();
        endpointIndex.clear();

        // 1. Catalog & Adapters
        addDomain("catalog", "Integration Catalog & Connectors", "Discover platform connectors, categories, and registered adapter implementations.", "Catalog", List.of(
                ApiEndpointDocDto.builder()
                        .id("cat_list")
                        .domain("Catalog")
                        .method("GET")
                        .path("/api/v1/integrations/catalog")
                        .summary("List available integration connectors")
                        .description("Retrieve all supported enterprise integrations (e.g. Workday, Greenhouse, Slack, Google Calendar) with categories, auth types, and capabilities.")
                        .authRequirement("Bearer JWT / API Key")
                        .requiredRoles(List.of("USER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("120 req/min")
                        .parameters(List.of(
                                ApiParameterDocDto.builder().name("category").in("query").type("string").required(false).description("Filter by category (e.g. RECRUITMENT, PRODUCTIVITY, AI)").example("RECRUITMENT").build()
                        ))
                        .responseSchema(Map.of("success", "boolean", "data", "array of IntegrationCatalogDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"message\": \"Catalog retrieved\",\n  \"data\": [\n    {\"id\": 1, \"name\": \"Greenhouse ATS\", \"category\": \"RECRUITMENT\", \"authType\": \"API_KEY\"}\n  ]\n}")
                        .statusCodes(Map.of("200", "Catalog returned successfully"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("cat_get")
                        .domain("Catalog")
                        .method("GET")
                        .path("/api/v1/integrations/catalog/{id}")
                        .summary("Get single connector details")
                        .description("Retrieve full configuration schema, supported scopes, and auth requirements for a specific integration connector.")
                        .authRequirement("Bearer JWT / API Key")
                        .requiredRoles(List.of("USER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("120 req/min")
                        .parameters(List.of(
                                ApiParameterDocDto.builder().name("id").in("path").type("integer").required(true).description("Connector ID").example("1").build()
                        ))
                        .responseSchema(Map.of("success", "boolean", "data", "IntegrationCatalogDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"id\": 1, \"name\": \"Greenhouse ATS\", \"authType\": \"API_KEY\"}\n}")
                        .statusCodes(Map.of("200", "Connector details", "404", "Connector not found"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("cat_adapters")
                        .domain("Catalog")
                        .method("GET")
                        .path("/api/v1/integrations/adapters")
                        .summary("List registered adapter drivers")
                        .description("Lists active backend integration adapter drivers and their runtime execution capabilities.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "array of AdapterInfoDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": [{\"adapterId\": \"workday-ats\", \"version\": \"2.4.0\", \"status\": \"READY\"}]\n}")
                        .statusCodes(Map.of("200", "Adapters returned"))
                        .version("v1")
                        .mutating(false)
                        .build()
        ));

        // 2. Integration Core Instances
        addDomain("core", "Integration Management", "Manage active integration instances, tenant configuration, and lifecycle states.", "Core", List.of(
                ApiEndpointDocDto.builder()
                        .id("core_list")
                        .domain("Core")
                        .method("GET")
                        .path("/api/v1/integrations")
                        .summary("List active integrations for current tenant")
                        .description("Returns configured integration instances scoped to the caller's authorized company boundary.")
                        .authRequirement("Bearer JWT / API Key")
                        .requiredRoles(List.of("COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                        .rateLimit("120 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "array of IntegrationInstanceDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": [\n    {\"id\": 10, \"name\": \"Company Slack\", \"provider\": \"SLACK\", \"status\": \"ACTIVE\"}\n  ]\n}")
                        .statusCodes(Map.of("200", "Active integrations returned"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("core_create")
                        .domain("Core")
                        .method("POST")
                        .path("/api/v1/integrations")
                        .summary("Register new integration instance")
                        .description("Configures and binds an integration connector to the company. Automatically audits creation.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                        .rateLimit("30 req/min")
                        .requestSchema(Map.of("connectorId", "integer", "name", "string", "config", "object"))
                        .sampleRequest("{\n  \"connectorId\": 1,\n  \"name\": \"Engineering Greenhouse ATS\",\n  \"config\": {\"environment\": \"PRODUCTION\"}\n}")
                        .responseSchema(Map.of("success", "boolean", "data", "IntegrationInstanceDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"message\": \"Integration registered\",\n  \"data\": {\"id\": 11, \"status\": \"CONFIGURED\"}\n}")
                        .statusCodes(Map.of("201", "Integration registered", "400", "Invalid config", "409", "Conflict"))
                        .version("v1")
                        .mutating(true)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("core_test")
                        .domain("Core")
                        .method("POST")
                        .path("/api/v1/integrations/{id}/test")
                        .summary("Test integration connectivity")
                        .description("Executes a live ping test to the configured provider API to verify credentials and connectivity.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("20 req/min")
                        .parameters(List.of(
                                ApiParameterDocDto.builder().name("id").in("path").type("integer").required(true).description("Integration Instance ID").example("10").build()
                        ))
                        .responseSchema(Map.of("success", "boolean", "data", "TestConnectionResultDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"connected\": true, \"latencyMs\": 142, \"providerStatus\": \"HEALTHY\"}\n}")
                        .statusCodes(Map.of("200", "Test completed successfully", "404", "Integration not found"))
                        .version("v1")
                        .mutating(true)
                        .build()
        ));

        // 3. Credential Vault & OAuth
        addDomain("credentials", "Credential Vault & OAuth", "Secure AES-256-GCM envelope credential storage, key rotation, and OAuth 2.0 account linking.", "Credentials", List.of(
                ApiEndpointDocDto.builder()
                        .id("vault_store")
                        .domain("Credentials")
                        .method("POST")
                        .path("/api/v1/integrations/credentials")
                        .summary("Store encrypted credential")
                        .description("Encrypts sensitive secrets using envelope encryption before persistent storage. Raw secret is never logged.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("20 req/min")
                        .requestSchema(Map.of("integrationId", "integer", "credentialType", "string", "secretValue", "string"))
                        .sampleRequest("{\n  \"integrationId\": 10,\n  \"credentialType\": \"API_KEY\",\n  \"secretValue\": \"YOUR_SECRET_TOKEN\"\n}")
                        .responseSchema(Map.of("success", "boolean", "data", "CredentialMetadataDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"id\": 50, \"credentialType\": \"API_KEY\", \"maskedValue\": \"****TOKEN\", \"version\": 1}\n}")
                        .statusCodes(Map.of("201", "Credential vaulted securely"))
                        .version("v1")
                        .mutating(true)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("oauth_auth")
                        .domain("Credentials")
                        .method("GET")
                        .path("/api/v1/integrations/oauth/authorize")
                        .summary("Generate OAuth 2.0 authorization URL")
                        .description("Initiates OAuth 2.0 authorization code flow with secure state nonce to prevent CSRF.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("USER", "COMPANY_ADMIN"))
                        .rateLimit("60 req/min")
                        .parameters(List.of(
                                ApiParameterDocDto.builder().name("provider").in("query").type("string").required(true).description("OAuth Provider name (e.g. SLACK, GOOGLE, WORKDAY)").example("SLACK").build()
                        ))
                        .responseSchema(Map.of("success", "boolean", "data", "OAuthAuthorizeUrlDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"authorizationUrl\": \"https://slack.com/oauth/v2/authorize?client_id=...&state=...\", \"state\": \"abc123nonce\"}\n}")
                        .statusCodes(Map.of("200", "Authorization URL generated"))
                        .version("v1")
                        .mutating(false)
                        .build()
        ));

        // 4. Platform API Keys
        addDomain("apikeys", "Platform API Keys", "Generate, scope, rotate, and revoke high-performance API keys (`hr_live_...`) for server-to-server integration.", "ApiKeys", List.of(
                ApiEndpointDocDto.builder()
                        .id("apikey_create")
                        .domain("ApiKeys")
                        .method("POST")
                        .path("/api/v1/integrations/api-keys")
                        .summary("Generate new Platform API Key")
                        .description("Issues a scoped API key prefixed with `hr_live_`. The raw secret is returned exactly once at creation and never displayed again.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("10 req/min")
                        .requestSchema(Map.of("name", "string", "scope", "string", "rateLimitPerMinute", "integer", "expiresAt", "string (ISO-8601)"))
                        .sampleRequest("{\n  \"name\": \"Backend Microservice Worker\",\n  \"scope\": \"COMPANY\",\n  \"rateLimitPerMinute\": 120,\n  \"expiresAt\": \"2027-10-13T00:00:00Z\"\n}")
                        .responseSchema(Map.of("success", "boolean", "data", "CreateApiKeyResponse"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"id\": 30, \"name\": \"Backend Microservice Worker\", \"rawApiKey\": \"hr_live_9f8e7d6c5b4a3...\", \"keyPrefix\": \"hr_live_9f8e\"}\n}")
                        .statusCodes(Map.of("201", "API key created successfully"))
                        .version("v1")
                        .mutating(true)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("apikey_list")
                        .domain("ApiKeys")
                        .method("GET")
                        .path("/api/v1/integrations/api-keys")
                        .summary("List API keys metadata")
                        .description("Retrieves active and expired API keys with masked key prefix and rate limit metadata.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "PageResponse<ApiKeyMetadataDto>"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"content\": [{\"id\": 30, \"name\": \"Backend Worker\", \"keyPrefix\": \"hr_live_9f8e\", \"status\": \"ACTIVE\"}], \"totalElements\": 1}\n}")
                        .statusCodes(Map.of("200", "API keys retrieved"))
                        .version("v1")
                        .mutating(false)
                        .build()
        ));

        // 5. Webhooks & Recovery
        addDomain("webhooks", "Webhooks & Delivery Engine", "Manage webhook endpoint subscriptions, event delivery attempts, and dead-letter recovery.", "Webhooks", List.of(
                ApiEndpointDocDto.builder()
                        .id("wh_create")
                        .domain("Webhooks")
                        .method("POST")
                        .path("/api/v1/webhooks/endpoints")
                        .summary("Register webhook destination endpoint")
                        .description("Creates a webhook receiver endpoint subscription with an auto-generated HMAC-SHA256 signing secret.")
                        .authRequirement("Bearer JWT / API Key")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("20 req/min")
                        .requestSchema(Map.of("url", "string (https://...)", "subscribedEvents", "array of string"))
                        .sampleRequest("{\n  \"url\": \"https://example.com/webhooks/hyrrapp\",\n  \"subscribedEvents\": [\"INTEGRATION_SYNC_COMPLETED\", \"SECURITY_ALERT_FIRED\"]\n}")
                        .responseSchema(Map.of("success", "boolean", "data", "WebhookEndpointResponse"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"id\": 5, \"url\": \"https://example.com/webhooks/hyrrapp\", \"secret\": \"whsec_98a7b6c5d4...\", \"active\": true}\n}")
                        .statusCodes(Map.of("201", "Webhook endpoint registered"))
                        .version("v1")
                        .mutating(true)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("wh_events")
                        .domain("Webhooks")
                        .method("GET")
                        .path("/api/v1/webhooks/events")
                        .summary("Catalog of supported webhook event types")
                        .description("Lists all available domain and integration event types available for subscription.")
                        .authRequirement("None / Public")
                        .requiredRoles(Collections.emptyList())
                        .rateLimit("120 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "WebhookEventCatalogResponse"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"events\": [{\"eventType\": \"INTEGRATION_SYNC_COMPLETED\", \"category\": \"SYNC\"}]}\n}")
                        .statusCodes(Map.of("200", "Events returned"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("wh_deliveries")
                        .domain("Webhooks")
                        .method("GET")
                        .path("/api/v1/webhooks/endpoints/{endpointId}/deliveries")
                        .summary("List delivery attempts for endpoint")
                        .description("Lists recent delivery attempts, HTTP response status codes, latency, and failure codes.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .parameters(List.of(
                                ApiParameterDocDto.builder().name("endpointId").in("path").type("integer").required(true).description("Webhook Endpoint ID").example("5").build()
                        ))
                        .responseSchema(Map.of("success", "boolean", "data", "PageResponse<WebhookDeliveryResponse>"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"content\": [{\"deliveryId\": \"del_123\", \"status\": \"SUCCEEDED\", \"lastHttpStatus\": 200, \"attemptCount\": 1}]}\n}")
                        .statusCodes(Map.of("200", "Deliveries retrieved"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("wh_replay")
                        .domain("Webhooks")
                        .method("POST")
                        .path("/api/v1/webhooks/recovery/replay")
                        .summary("Replay dead-lettered webhook delivery")
                        .description("Re-enqueues a dead-lettered delivery for fresh delivery execution using current endpoint configuration.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("30 req/min")
                        .requestSchema(Map.of("deliveryId", "string"))
                        .sampleRequest("{\n  \"deliveryId\": \"del_123\"\n}")
                        .responseSchema(Map.of("success", "boolean", "data", "WebhookRecoveryResponse"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"deliveryId\": \"del_123\", \"status\": \"REPLAY_QUEUED\"}\n}")
                        .statusCodes(Map.of("200", "Replay queued"))
                        .version("v1")
                        .mutating(true)
                        .build()
        ));

        // 6. Workflow Automation & Event Bus
        addDomain("workflows", "Workflow Automation & Event Bus", "Rule-based trigger automation, action execution, and internal event bus dispatch.", "Workflows", List.of(
                ApiEndpointDocDto.builder()
                        .id("wf_list")
                        .domain("Workflows")
                        .method("GET")
                        .path("/api/v1/automation/workflows")
                        .summary("List automation workflows")
                        .description("Lists active trigger-action workflow automation rules.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "array of WorkflowResponse"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": [{\"id\": 1, \"name\": \"Candidate Hired -> Slack Broadcast\", \"active\": true}]\n}")
                        .statusCodes(Map.of("200", "Workflows returned"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("bus_publish")
                        .domain("Workflows")
                        .method("POST")
                        .path("/api/v1/eventbus/publish")
                        .summary("Publish domain event to internal bus")
                        .description("Dispatches an internal domain event through the high-throughput asynchronous event bus.")
                        .authRequirement("Bearer JWT / API Key")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("100 req/min")
                        .requestSchema(Map.of("eventType", "string", "payload", "object"))
                        .sampleRequest("{\n  \"eventType\": \"APPLICATION_STATUS_UPDATED\",\n  \"payload\": {\"candidateId\": 402, \"status\": \"INTERVIEW_SCHEDULED\"}\n}")
                        .responseSchema(Map.of("success", "boolean", "data", "PublishResultDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"published\": true, \"eventId\": \"evt_777\"}\n}")
                        .statusCodes(Map.of("200", "Event published"))
                        .version("v1")
                        .mutating(true)
                        .build()
        ));

        // 7. Health, Telemetry & Diagnostics
        addDomain("health", "Health & Telemetry", "Monitor connector health, latency percentiles, error rates, and diagnostic probes.", "Health", List.of(
                ApiEndpointDocDto.builder()
                        .id("health_overview")
                        .domain("Health")
                        .method("GET")
                        .path("/api/v1/integrations/health")
                        .summary("Get overall integration health status")
                        .description("Aggregates connectivity, error spikes, and circuit health across all active connectors.")
                        .authRequirement("Bearer JWT / API Key")
                        .requiredRoles(List.of("USER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("120 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "IntegrationHealthOverviewDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"status\": \"HEALTHY\", \"totalIntegrations\": 8, \"healthy\": 8, \"failing\": 0}\n}")
                        .statusCodes(Map.of("200", "Health overview"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("analytics_overview")
                        .domain("Health")
                        .method("GET")
                        .path("/api/v1/integrations/analytics/overview")
                        .summary("Integration volume and latency analytics")
                        .description("Provides 24h/7d throughput, average latency, p95 latency, and error rate telemetry.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "AnalyticsOverviewDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"totalCalls\": 145000, \"errorRatePercent\": 0.12, \"avgLatencyMs\": 84.5}\n}")
                        .statusCodes(Map.of("200", "Analytics retrieved"))
                        .version("v1")
                        .mutating(false)
                        .build()
        ));

        // 8. Alerts & Incidents
        addDomain("alerts", "Alerts & Incident Management", "Rule-based anomaly detection, incident alerting, acknowledgment, and resolution workflows.", "Alerts", List.of(
                ApiEndpointDocDto.builder()
                        .id("alert_rules")
                        .domain("Alerts")
                        .method("GET")
                        .path("/api/v1/integrations/alerts/rules")
                        .summary("List configured alert rules")
                        .description("Lists alert condition rules (failure spike, latency threshold, auth breach).")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "array of AlertRuleDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": [{\"id\": 1, \"name\": \"Sync Failure Alert\", \"condition\": \"INTEGRATION_FAILURE_SPIKE\", \"severity\": \"ERROR\"}]\n}")
                        .statusCodes(Map.of("200", "Rules retrieved"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("alert_incidents")
                        .domain("Alerts")
                        .method("GET")
                        .path("/api/v1/integrations/alerts/incidents")
                        .summary("List active alert incidents")
                        .description("Returns triggered incidents requiring attention or acknowledgment.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "PageResponse<AlertIncidentDto>"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"content\": [{\"id\": 10, \"title\": \"Provider Rate Limit Warning\", \"status\": \"ACTIVE\", \"severity\": \"WARNING\"}]}\n}")
                        .statusCodes(Map.of("200", "Incidents retrieved"))
                        .version("v1")
                        .mutating(false)
                        .build()
        ));

        // 9. Environment Configuration & Promotion
        addDomain("environments", "Environment & Configuration Management", "Multi-tenant environment isolation (DEVELOPMENT, STAGING, PRODUCTION) and promotion pipelines.", "Environments", List.of(
                ApiEndpointDocDto.builder()
                        .id("env_list")
                        .domain("Environments")
                        .method("GET")
                        .path("/api/v1/integrations/environments")
                        .summary("List company environments")
                        .description("Lists configured execution environments with promotion rules.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "array of EnvironmentDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": [{\"environmentType\": \"PRODUCTION\", \"active\": true, \"requiresApproval\": true}]\n}")
                        .statusCodes(Map.of("200", "Environments retrieved"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("env_promote")
                        .domain("Environments")
                        .method("POST")
                        .path("/api/v1/integrations/environments/promote")
                        .summary("Promote configuration between environments")
                        .description("Safely validates and promotes integration configuration from source (e.g. STAGING) to target (e.g. PRODUCTION).")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_OWNER", "SUPER_ADMIN"))
                        .rateLimit("15 req/min")
                        .requestSchema(Map.of("sourceEnv", "string", "targetEnv", "string", "versionId", "integer", "justification", "string"))
                        .sampleRequest("{\n  \"sourceEnv\": \"STAGING\",\n  \"targetEnv\": \"PRODUCTION\",\n  \"versionId\": 14,\n  \"justification\": \"Q4 ATS connector upgrade validated\"\n}")
                        .responseSchema(Map.of("success", "boolean", "data", "PromotionResultDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"promotionId\": 101, \"status\": \"PROMOTED\", \"targetVersion\": 15}\n}")
                        .statusCodes(Map.of("200", "Configuration promoted", "400", "Validation failed", "403", "Approval required"))
                        .version("v1")
                        .mutating(true)
                        .build()
        ));

        // 10. Versioning & Change Approvals
        addDomain("versioning", "Versioning & Change Approvals", "Immutable configuration revisions, SHA-256 checksums, and separation-of-duties change gatekeeping.", "Versioning", List.of(
                ApiEndpointDocDto.builder()
                        .id("ver_list")
                        .domain("Versioning")
                        .method("GET")
                        .path("/api/v1/integrations/versions")
                        .summary("List configuration versions")
                        .description("Retrieves immutable configuration revisions with SHA-256 integrity checksums.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "PageResponse<VersionDto>"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"content\": [{\"versionNumber\": 2, \"checksum\": \"7f83b1657ff1...\", \"status\": \"ACTIVE\"}]}\n}")
                        .statusCodes(Map.of("200", "Versions retrieved"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("ver_compare")
                        .domain("Versioning")
                        .method("POST")
                        .path("/api/v1/integrations/versions/compare")
                        .summary("Compare two configuration versions")
                        .description("Computes deterministic deep differences and risk classification between source and target versions.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_ADMIN", "SUPER_ADMIN"))
                        .rateLimit("30 req/min")
                        .requestSchema(Map.of("sourceVersionId", "integer", "targetVersionId", "integer"))
                        .sampleRequest("{\n  \"sourceVersionId\": 1,\n  \"targetVersionId\": 2\n}")
                        .responseSchema(Map.of("success", "boolean", "data", "VersionDiffDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"riskLevel\": \"MEDIUM\", \"changedKeys\": [\"webhook.url\"], \"diff\": \"...\"}\n}")
                        .statusCodes(Map.of("200", "Comparison computed"))
                        .version("v1")
                        .mutating(true)
                        .build()
        ));

        // 11. Audit, Compliance & Security Governance
        addDomain("governance", "Audit, Compliance & Security Governance", "SOC2/GDPR compliance logging, cryptographic SHA-256 hash chaining, policy enforcement, and neutralized evidence export.", "Governance", List.of(
                ApiEndpointDocDto.builder()
                        .id("gov_summary")
                        .domain("Governance")
                        .method("GET")
                        .path("/api/v1/integrations/governance/summary")
                        .summary("Governance overview KPI metrics")
                        .description("Returns total audit records, legal hold count, policy counts, and last hash chain verification status.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_OWNER", "SUPER_ADMIN"))
                        .rateLimit("60 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "GovernanceSummaryDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"totalAuditLogs\": 2480, \"legalHoldsCount\": 4, \"activePoliciesCount\": 6, \"lastIntegrityStatus\": \"VERIFIED\"}\n}")
                        .statusCodes(Map.of("200", "Summary retrieved"))
                        .version("v1")
                        .mutating(false)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("gov_verify")
                        .domain("Governance")
                        .method("POST")
                        .path("/api/v1/integrations/governance/integrity/verify")
                        .summary("Verify cryptographic audit hash chain")
                        .description("Executes sequential SHA-256 integrity verification across the entire audit chain to detect record tampering or gaps.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_OWNER", "SUPER_ADMIN"))
                        .rateLimit("10 req/min")
                        .responseSchema(Map.of("success", "boolean", "data", "IntegrityVerificationResultDto"))
                        .sampleResponse("{\n  \"success\": true,\n  \"data\": {\"verified\": true, \"recordsScanned\": 2480, \"tamperedRecordsCount\": 0, \"status\": \"VERIFIED\"}\n}")
                        .statusCodes(Map.of("200", "Verification completed"))
                        .version("v1")
                        .mutating(true)
                        .build(),
                ApiEndpointDocDto.builder()
                        .id("gov_export")
                        .domain("Governance")
                        .method("POST")
                        .path("/api/v1/integrations/governance/reports/export")
                        .summary("Export neutralized compliance evidence")
                        .description("Exports audit history in CSV or JSON with automatic spreadsheet formula injection defense and credential redaction.")
                        .authRequirement("Bearer JWT")
                        .requiredRoles(List.of("COMPANY_OWNER", "SUPER_ADMIN"))
                        .rateLimit("10 req/min")
                        .requestSchema(Map.of("format", "string (CSV/JSON)", "startDate", "string", "endDate", "string"))
                        .sampleRequest("{\n  \"format\": \"CSV\",\n  \"startDate\": \"2026-01-01T00:00:00Z\",\n  \"endDate\": \"2026-10-13T23:59:59Z\"\n}")
                        .responseSchema(Map.of("content", "binary/text file attachment"))
                        .statusCodes(Map.of("200", "Evidence pack downloaded"))
                        .version("v1")
                        .mutating(true)
                        .build()
        ));
    }

    private void addDomain(String id, String name, String description, String tag, List<ApiEndpointDocDto> endpoints) {
        ApiDomainCatalogDto domain = ApiDomainCatalogDto.builder()
                .id(id)
                .name(name)
                .description(description)
                .tag(tag)
                .endpointCount(endpoints.size())
                .endpoints(endpoints)
                .build();
        domains.add(domain);

        for (ApiEndpointDocDto ep : endpoints) {
            endpointIndex.put(ep.getId(), ep);
        }
    }
}
