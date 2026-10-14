package com.hyrrapp.modules.integration.docs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.docs.dto.ExplorerExecutionRequest;
import com.hyrrapp.modules.integration.docs.dto.ExplorerExecutionResponse;
import com.hyrrapp.modules.integration.docs.service.IntegrationApiExplorerService;
import com.hyrrapp.modules.integration.docs.service.impl.IntegrationApiExplorerServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 30 — Integration API Explorer Sandbox Security Tests")
class IntegrationApiExplorerServiceTest {

    private IntegrationApiExplorerService explorerService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        explorerService = new IntegrationApiExplorerServiceImpl(objectMapper);
    }

    @Test
    @DisplayName("Explorer blocks SSRF attempts targeting external URLs")
    void testBlockExternalUrlsSsrf() {
        ExplorerExecutionRequest request = ExplorerExecutionRequest.builder()
                .method("GET")
                .path("https://evil-attacker.com/steal-data")
                .build();

        ExplorerExecutionResponse response = explorerService.executeRequest(null, request, null);
        assertNotNull(response);
        assertEquals(400, response.getStatus());
        assertTrue(response.isError());
        assertTrue(response.getErrorMessage().contains("forbidden"));
    }

    @Test
    @DisplayName("Explorer blocks cloud metadata IP targeting")
    void testBlockCloudMetadataSsrf() {
        ExplorerExecutionRequest request = ExplorerExecutionRequest.builder()
                .method("GET")
                .path("http://169.254.169.254/latest/meta-data/")
                .build();

        ExplorerExecutionResponse response = explorerService.executeRequest(null, request, null);
        assertNotNull(response);
        assertEquals(400, response.getStatus());
        assertTrue(response.isError());
    }

    @Test
    @DisplayName("Explorer blocks path traversal attempts")
    void testBlockPathTraversal() {
        ExplorerExecutionRequest request = ExplorerExecutionRequest.builder()
                .method("GET")
                .path("/api/v1/integrations/../../etc/passwd")
                .build();

        ExplorerExecutionResponse response = explorerService.executeRequest(null, request, null);
        assertNotNull(response);
        assertEquals(400, response.getStatus());
        assertTrue(response.isError());
    }

    @Test
    @DisplayName("Explorer blocks paths outside the approved integration API whitelist")
    void testBlockNonWhitelistedPath() {
        ExplorerExecutionRequest request = ExplorerExecutionRequest.builder()
                .method("GET")
                .path("/api/super-admin/billing/cards")
                .build();

        ExplorerExecutionResponse response = explorerService.executeRequest(null, request, null);
        assertNotNull(response);
        assertEquals(403, response.getStatus());
        assertTrue(response.isError());
        assertTrue(response.getErrorMessage().contains("approved domains"));
    }

    @Test
    @DisplayName("Explorer rejects state-mutating requests when confirmation flag is absent")
    void testRejectUnconfirmedMutatingRequest() {
        ExplorerExecutionRequest request = ExplorerExecutionRequest.builder()
                .method("POST")
                .path("/api/v1/integrations")
                .confirmedMutation(false)
                .body("{\"connectorId\":1}")
                .build();

        ExplorerExecutionResponse response = explorerService.executeRequest(null, request, null);
        assertNotNull(response);
        assertEquals(400, response.getStatus());
        assertTrue(response.isError());
        assertTrue(response.getStatusText().contains("Confirmation") || response.getErrorMessage().contains("confirmation"));
    }
}
