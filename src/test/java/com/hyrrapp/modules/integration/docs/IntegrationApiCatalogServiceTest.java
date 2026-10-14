package com.hyrrapp.modules.integration.docs;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.docs.dto.*;
import com.hyrrapp.modules.integration.docs.service.IntegrationApiCatalogService;
import com.hyrrapp.modules.integration.docs.service.impl.IntegrationApiCatalogServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 30 — Integration API Catalog & OpenAPI Specification Tests")
class IntegrationApiCatalogServiceTest {

    private IntegrationApiCatalogService catalogService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        IntegrationApiCatalogServiceImpl serviceImpl = new IntegrationApiCatalogServiceImpl(objectMapper);
        serviceImpl.init();
        catalogService = serviceImpl;
    }

    @Test
    @DisplayName("Catalog contains comprehensive domains from Modules 5 to 29")
    void testCatalogDomainCompleteness() {
        List<ApiDomainCatalogDto> catalog = catalogService.getCatalog();
        assertNotNull(catalog);
        assertFalse(catalog.isEmpty());
        assertTrue(catalog.size() >= 10, "Expected at least 10 documented domains");

        // Verify key domain IDs are present
        List<String> domainIds = catalog.stream().map(ApiDomainCatalogDto::getId).toList();
        assertTrue(domainIds.contains("catalog"));
        assertTrue(domainIds.contains("core"));
        assertTrue(domainIds.contains("credentials"));
        assertTrue(domainIds.contains("apikeys"));
        assertTrue(domainIds.contains("webhooks"));
        assertTrue(domainIds.contains("workflows"));
        assertTrue(domainIds.contains("health"));
        assertTrue(domainIds.contains("alerts"));
        assertTrue(domainIds.contains("environments"));
        assertTrue(domainIds.contains("versioning"));
        assertTrue(domainIds.contains("governance"));
    }

    @Test
    @DisplayName("Endpoint lookup by ID returns accurate endpoint metadata")
    void testEndpointLookupById() {
        ApiEndpointDocDto endpoint = catalogService.getEndpointById("wh_create");
        assertNotNull(endpoint);
        assertEquals("POST", endpoint.getMethod());
        assertEquals("/api/v1/webhooks/endpoints", endpoint.getPath());
        assertEquals("Webhooks", endpoint.getDomain());
        assertTrue(endpoint.isMutating());
        assertNotNull(endpoint.getRequestSchema());
        assertNotNull(endpoint.getSampleRequest());
        assertTrue(endpoint.getRequiredRoles().contains("COMPANY_ADMIN"));
    }

    @Test
    @DisplayName("OpenAPI 3.0.3 specification JSON is valid and structurally compliant")
    void testGenerateOpenApiSpecJson() throws Exception {
        String json = catalogService.generateOpenApiSpecJson();
        assertNotNull(json);
        assertFalse(json.isBlank());

        JsonNode root = objectMapper.readTree(json);
        assertEquals("3.0.3", root.path("openapi").asText());
        assertEquals("HirrApp Enterprise Integration Platform API", root.path("info").path("title").asText());
        assertEquals("1.0.0", root.path("info").path("version").asText());

        // Check servers
        assertTrue(root.path("servers").isArray());
        assertTrue(root.path("servers").size() >= 2);

        // Check components securitySchemes
        JsonNode securitySchemes = root.path("components").path("securitySchemes");
        assertTrue(securitySchemes.has("BearerAuth"));
        assertTrue(securitySchemes.has("ApiKeyAuth"));
        assertEquals("http", securitySchemes.path("BearerAuth").path("type").asText());
        assertEquals("bearer", securitySchemes.path("BearerAuth").path("scheme").asText());
        assertEquals("apiKey", securitySchemes.path("ApiKeyAuth").path("type").asText());
        assertEquals("X-API-KEY", securitySchemes.path("ApiKeyAuth").path("name").asText());

        // Check paths
        JsonNode paths = root.path("paths");
        assertTrue(paths.has("/api/v1/integrations"));
        assertTrue(paths.has("/api/v1/webhooks/endpoints"));
        assertTrue(paths.has("/api/v1/integrations/governance/summary"));
    }

    @Test
    @DisplayName("Metrics aggregation calculates accurate endpoint and domain totals")
    void testMetricsAggregation() {
        ApiDocsMetricsDto metrics = catalogService.getMetrics();
        assertNotNull(metrics);
        assertTrue(metrics.getTotalEndpoints() >= 20);
        assertTrue(metrics.getTotalDomains() >= 10);
        assertTrue(metrics.getMutatingEndpointsCount() > 0);
        assertTrue(metrics.getReadEndpointsCount() > 0);
        assertEquals(metrics.getTotalEndpoints(), metrics.getMutatingEndpointsCount() + metrics.getReadEndpointsCount());
        assertEquals("3.0.3", metrics.getOpenApiVersion());
    }

    @Test
    @DisplayName("Code examples generate valid snippets in cURL, JavaScript, Java, and Python")
    void testCodeExamplesGeneration() {
        List<ApiCodeExampleDto> examples = catalogService.getCodeExamples("catalog");
        assertNotNull(examples);
        assertEquals(4, examples.size());

        List<String> languages = examples.stream().map(ApiCodeExampleDto::getLanguage).toList();
        assertTrue(languages.contains("curl"));
        assertTrue(languages.contains("javascript"));
        assertTrue(languages.contains("java"));
        assertTrue(languages.contains("python"));

        for (ApiCodeExampleDto ex : examples) {
            assertNotNull(ex.getCode());
            assertFalse(ex.getCode().isBlank());
            assertTrue(ex.getCode().toLowerCase().contains("token") || ex.getCode().contains("YOUR_ACCESS_TOKEN"));
        }
    }
}
