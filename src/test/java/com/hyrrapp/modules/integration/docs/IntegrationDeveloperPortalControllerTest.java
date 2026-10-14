package com.hyrrapp.modules.integration.docs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.docs.controller.IntegrationDeveloperPortalController;
import com.hyrrapp.modules.integration.docs.dto.*;
import com.hyrrapp.modules.integration.docs.service.IntegrationApiCatalogService;
import com.hyrrapp.modules.integration.docs.service.IntegrationApiExplorerService;
import com.hyrrapp.modules.integration.docs.service.WebhookDeveloperDocService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 30 — Integration Developer Portal REST Controller Unit Tests")
class IntegrationDeveloperPortalControllerTest {

    @Mock
    private IntegrationApiCatalogService catalogService;

    @Mock
    private WebhookDeveloperDocService webhookDocService;

    @Mock
    private IntegrationApiExplorerService explorerService;

    @InjectMocks
    private IntegrationDeveloperPortalController controller;

    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("developer@company.com")
                .role(com.hyrrapp.modules.auth.entity.Role.COMPANY_ADMIN)
                .build();
    }

    @Test
    @DisplayName("GET /catalog returns 200 with domain catalog list")
    void testGetCatalog() {
        ApiDomainCatalogDto domain = ApiDomainCatalogDto.builder()
                .id("catalog")
                .name("Integration Catalog")
                .endpointCount(3)
                .endpoints(Collections.emptyList())
                .build();

        when(catalogService.getCatalog()).thenReturn(List.of(domain));

        ResponseEntity<ApiResponse<List<ApiDomainCatalogDto>>> response = controller.getCatalog();
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals(1, response.getBody().getData().size());
    }

    @Test
    @DisplayName("GET /endpoints/{id} returns 200 when found")
    void testGetEndpointFound() {
        ApiEndpointDocDto ep = ApiEndpointDocDto.builder()
                .id("cat_list")
                .method("GET")
                .path("/api/v1/integrations/catalog")
                .build();

        when(catalogService.getEndpointById("cat_list")).thenReturn(ep);

        ResponseEntity<ApiResponse<ApiEndpointDocDto>> response = controller.getEndpointById("cat_list");
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("cat_list", response.getBody().getData().getId());
    }

    @Test
    @DisplayName("GET /endpoints/{id} returns 404 when endpoint does not exist")
    void testGetEndpointNotFound() {
        when(catalogService.getEndpointById("non_existent")).thenReturn(null);

        ResponseEntity<ApiResponse<ApiEndpointDocDto>> response = controller.getEndpointById("non_existent");
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isSuccess());
    }

    @Test
    @DisplayName("GET /openapi returns 200 with OpenAPI JSON byte array")
    void testGetOpenApiSpec() {
        String json = "{\"openapi\":\"3.0.3\"}";
        when(catalogService.generateOpenApiSpecJson()).thenReturn(json);

        ResponseEntity<byte[]> response = controller.getOpenApiSpec();
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        String returned = new String(response.getBody());
        assertTrue(returned.contains("3.0.3"));
    }

    @Test
    @DisplayName("GET /webhooks returns 200 with webhook developer documentation")
    void testGetWebhookDocs() {
        WebhookDeveloperDocDto doc = WebhookDeveloperDocDto.builder()
                .signatureHeader("X-Hyrr-Signature")
                .signatureAlgorithm("HmacSHA256")
                .build();

        when(webhookDocService.getWebhookDocumentation()).thenReturn(doc);

        ResponseEntity<ApiResponse<WebhookDeveloperDocDto>> response = controller.getWebhookDocs();
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("X-Hyrr-Signature", response.getBody().getData().getSignatureHeader());
    }

    @Test
    @DisplayName("POST /webhooks/verify-signature returns verification results")
    void testVerifyWebhookSignature() {
        WebhookSignatureVerifyRequest req = WebhookSignatureVerifyRequest.builder()
                .secret("whsec_123")
                .payload("{\"test\":true}")
                .build();

        WebhookSignatureVerifyResponse res = WebhookSignatureVerifyResponse.builder()
                .valid(true)
                .computedSignature("v1=abcdef")
                .build();

        when(webhookDocService.verifySignature(any())).thenReturn(res);

        ResponseEntity<ApiResponse<WebhookSignatureVerifyResponse>> response = controller.verifyWebhookSignature(req);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().getData().isValid());
    }

    @Test
    @DisplayName("POST /explorer/execute delegates to ExplorerService with principal")
    void testExecuteExplorerRequest() {
        ExplorerExecutionRequest req = ExplorerExecutionRequest.builder()
                .method("GET")
                .path("/api/v1/integrations/catalog")
                .build();

        ExplorerExecutionResponse expRes = ExplorerExecutionResponse.builder()
                .status(200)
                .statusText("HTTP 200")
                .durationMs(45)
                .responseBody(Map.of("success", true))
                .build();

        when(explorerService.executeRequest(eq(testPrincipal), eq(req), any())).thenReturn(expRes);

        ResponseEntity<ApiResponse<ExplorerExecutionResponse>> response = controller.executeExplorerRequest(testPrincipal, req, "Bearer token123");
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(200, response.getBody().getData().getStatus());
    }
}
