package com.hyrrapp.modules.integration.docs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.docs.dto.*;
import com.hyrrapp.modules.integration.docs.service.IntegrationApiCatalogService;
import com.hyrrapp.modules.integration.docs.service.IntegrationApiExplorerService;
import com.hyrrapp.modules.integration.docs.service.WebhookDeveloperDocService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/integrations/docs", "/api/v1/integrations/portal"})
@RequiredArgsConstructor
public class IntegrationDeveloperPortalController {

    private final IntegrationApiCatalogService catalogService;
    private final WebhookDeveloperDocService webhookDocService;
    private final IntegrationApiExplorerService explorerService;

    /**
     * Retrieves the structured API Domain and Endpoint catalog.
     */
    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<List<ApiDomainCatalogDto>>> getCatalog() {
        List<ApiDomainCatalogDto> catalog = catalogService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("API catalog retrieved successfully", catalog));
    }

    /**
     * Retrieves details and schema for a specific endpoint.
     */
    @GetMapping("/endpoints/{id}")
    public ResponseEntity<ApiResponse<ApiEndpointDocDto>> getEndpointById(@PathVariable String id) {
        ApiEndpointDocDto endpoint = catalogService.getEndpointById(id);
        if (endpoint == null) {
            return ResponseEntity.status(404)
                    .body(ApiResponse.error("Endpoint not found: " + id));
        }
        return ResponseEntity.ok(ApiResponse.success("Endpoint retrieved successfully", endpoint));
    }

    /**
     * Retrieves developer portal KPI metrics.
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<ApiDocsMetricsDto>> getStats() {
        ApiDocsMetricsDto stats = catalogService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Portal metrics retrieved successfully", stats));
    }

    /**
     * Returns compliant OpenAPI 3.0.3 specification JSON.
     */
    @GetMapping(value = {"/openapi", "/openapi.json"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> getOpenApiSpec() {
        String specJson = catalogService.generateOpenApiSpecJson();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"openapi.json\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(specJson.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /**
     * Retrieves webhook developer documentation, signing rules, and supported event specifications.
     */
    @GetMapping("/webhooks")
    public ResponseEntity<ApiResponse<WebhookDeveloperDocDto>> getWebhookDocs() {
        WebhookDeveloperDocDto doc = webhookDocService.getWebhookDocumentation();
        return ResponseEntity.ok(ApiResponse.success("Webhook developer documentation retrieved successfully", doc));
    }

    /**
     * Verifies or calculates an HMAC-SHA256 signature for a webhook payload.
     */
    @PostMapping("/webhooks/verify-signature")
    public ResponseEntity<ApiResponse<WebhookSignatureVerifyResponse>> verifyWebhookSignature(
            @Valid @RequestBody WebhookSignatureVerifyRequest request) {
        WebhookSignatureVerifyResponse response = webhookDocService.verifySignature(request);
        return ResponseEntity.ok(ApiResponse.success("Signature verified successfully", response));
    }

    /**
     * Retrieves verified code examples in cURL, JavaScript, Java, and Python.
     */
    @GetMapping("/examples")
    public ResponseEntity<ApiResponse<List<ApiCodeExampleDto>>> getCodeExamples(
            @RequestParam(required = false, defaultValue = "catalog") String domain) {
        List<ApiCodeExampleDto> examples = catalogService.getCodeExamples(domain);
        return ResponseEntity.ok(ApiResponse.success("Code examples retrieved successfully", examples));
    }

    /**
     * Safely executes an API request within the approved sandbox boundary with SSRF defense and secret redaction.
     */
    @PostMapping("/explorer/execute")
    public ResponseEntity<ApiResponse<ExplorerExecutionResponse>> executeExplorerRequest(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ExplorerExecutionRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        ExplorerExecutionResponse response = explorerService.executeRequest(principal, request, authHeader);
        return ResponseEntity.ok(ApiResponse.success("Request executed by API Explorer", response));
    }
}
