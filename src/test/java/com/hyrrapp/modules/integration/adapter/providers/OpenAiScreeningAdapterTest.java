package com.hyrrapp.modules.integration.adapter.providers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.AdapterConfigValidationResult;
import com.hyrrapp.modules.integration.adapter.core.AdapterErrorCode;
import com.hyrrapp.modules.integration.adapter.core.AdapterExecutionContext;
import com.hyrrapp.modules.integration.adapter.core.AdapterValidationResult;
import com.hyrrapp.modules.integration.adapter.core.AdapterOperationResult;
import com.hyrrapp.modules.integration.adapter.core.AdapterTimeoutException;
import com.hyrrapp.modules.integration.adapter.http.AdapterHttpClient;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.net.http.HttpResponse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class OpenAiScreeningAdapterTest {

    private AdapterHttpClient httpClient;
    private ObjectMapper objectMapper;
    private OpenAiScreeningAdapter adapter;

    @BeforeEach
    void setUp() {
        httpClient = mock(AdapterHttpClient.class);
        objectMapper = new ObjectMapper();
        adapter = new OpenAiScreeningAdapter(httpClient, objectMapper);
    }

    @Test
    @DisplayName("Configuration validation rejects unsupported models and accepts gpt-4o")
    void testConfigurationValidation() {
        AdapterConfigValidationResult invalid = adapter.validateConfiguration(Map.of("model", "unknown-unsupported-model"));
        assertThat(invalid.isValid()).isFalse();
        assertThat(invalid.getFieldErrors()).containsKey("model");

        AdapterConfigValidationResult valid = adapter.validateConfiguration(Map.of("model", "gpt-4o"));
        assertThat(valid.isValid()).isTrue();
    }

    @Test
    @DisplayName("validateConnection fails when API key is missing")
    void testValidateConnectionMissingApiKey() {
        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId("openai-screening")
                .scope(IntegrationScope.COMPANY)
                .credentials(Map.of())
                .configuration(Map.of("model", "gpt-4o"))
                .build();

        AdapterValidationResult result = adapter.validateConnection(context);
        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.MISSING_CREDENTIALS);
    }

    @Test
    @DisplayName("AI_SCREENING performs a real bounded Chat Completions request and maps usage")
    void testScreeningCallsOpenAi() throws Exception {
        HttpResponse<String> response = org.mockito.Mockito.mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("{\"model\":\"gpt-4o\",\"choices\":[{\"message\":{\"content\":\"Evidence-based result\"}}],\"usage\":{\"prompt_tokens\":4,\"completion_tokens\":3}}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(response);
        AdapterOperationResult result = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "Evaluate this bounded text"));
        assertThat(result.isSuccessful()).isTrue();
        assertThat((Map<String, Object>) result.getData()).containsEntry("content", "Evidence-based result");
        org.mockito.Mockito.verify(httpClient).execute(any(), org.mockito.ArgumentMatchers.argThat(uri -> uri.toString().equals("https://api.openai.com/v1/chat/completions")), any(), org.mockito.ArgumentMatchers.eq("openai-screening"), any());
    }

    @Test
    @DisplayName("AI_SCREENING rejects missing and oversized prompts without external calls")
    void testScreeningInputValidation() {
        var missing = adapter.executeOperation("AI_SCREENING", context(), Map.of());
        assertThat(missing.isSuccessful()).isFalse();
        assertThat(missing.getErrorCode()).isEqualTo(AdapterErrorCode.INVALID_CONFIGURATION);
        var oversized = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "x".repeat(12001)));
        assertThat(oversized.isSuccessful()).isFalse();
        org.mockito.Mockito.verifyNoInteractions(httpClient);
    }

    @Test
    @DisplayName("AI_SCREENING classifies invalid API key responses safely")
    void testScreeningUnauthorizedResponse() throws Exception {
        HttpResponse<String> response = response(401, "{\"error\":{\"message\":\"invalid api key test-api-key\"}}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(response);
        AdapterOperationResult result = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"));
        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.AUTHORIZATION_EXPIRED);
        assertThat(result.getMessage()).doesNotContain("test-api-key");
    }

    @Test
    @DisplayName("AI_SCREENING maps rate limits and provider outages")
    void testScreeningProviderFailures() {
        HttpResponse<String> rateLimitResponse = response(429, "rate limited");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(rateLimitResponse);
        AdapterOperationResult rateLimited = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"));
        assertThat(rateLimited.getErrorCode()).isEqualTo(AdapterErrorCode.RATE_LIMITED);

        HttpResponse<String> unavailableResponse = response(503, "provider unavailable");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(unavailableResponse);
        AdapterOperationResult unavailable = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"));
        assertThat(unavailable.getErrorCode()).isEqualTo(AdapterErrorCode.PROVIDER_UNAVAILABLE);

        HttpResponse<String> modelResponse = response(404, "model inaccessible");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(modelResponse);
        AdapterOperationResult modelUnavailable = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"));
        assertThat(modelUnavailable.getErrorCode()).isEqualTo(AdapterErrorCode.INVALID_PROVIDER_RESPONSE);
    }

    @Test
    @DisplayName("AI_SCREENING normalizes connection and read timeouts")
    void testScreeningTimeout() {
        when(httpClient.execute(any(), any(), any(), any(), any()))
                .thenThrow(new AdapterTimeoutException("openai-screening", "timeout", null, "corr-1"));
        AdapterOperationResult result = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"));
        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.CONNECTION_TIMEOUT);
    }

    @Test
    @DisplayName("AI_SCREENING rejects malformed JSON and incomplete result structures")
    void testScreeningMalformedResponses() {
        HttpResponse<String> malformed = response(200, "not-json");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(malformed);
        assertThat(adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"))
                .getErrorCode()).isEqualTo(AdapterErrorCode.INVALID_PROVIDER_RESPONSE);

        HttpResponse<String> noChoices = response(200, "{\"choices\":[]}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(noChoices);
        assertThat(adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"))
                .getErrorCode()).isEqualTo(AdapterErrorCode.INVALID_PROVIDER_RESPONSE);

        HttpResponse<String> noContent = response(200, "{\"choices\":[{\"message\":{}}]}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(noContent);
        assertThat(adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"))
                .getErrorCode()).isEqualTo(AdapterErrorCode.INVALID_PROVIDER_RESPONSE);
    }

    @Test
    @DisplayName("AI_SCREENING accepts valid responses without optional usage metadata")
    void testScreeningWithoutUsageMetadata() {
        HttpResponse<String> withoutUsage = response(200, "{\"model\":\"gpt-4o\",\"choices\":[{\"message\":{\"content\":\"advisory\"}}]}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(withoutUsage);
        AdapterOperationResult result = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"));
        assertThat(result.isSuccessful()).isTrue();
        assertThat((Map<String, Object>) result.getData()).doesNotContainKey("usage");
    }

    @Test
    @DisplayName("AI_SCREENING rejects an oversized provider response")
    void testOversizedProviderResponse() {
        HttpResponse<String> oversized = response(200, "x".repeat(1_000_001));
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(oversized);
        AdapterOperationResult result = adapter.executeOperation("AI_SCREENING", context(), Map.of("prompt", "safe prompt"));
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.INVALID_PROVIDER_RESPONSE);
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> response(int status, String body) {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        return response;
    }

    private AdapterExecutionContext context() {
        return AdapterExecutionContext.builder().providerId("openai-screening").scope(IntegrationScope.COMPANY)
                .credentials(Map.of("apiKey", "test-api-key")).configuration(Map.of("model", "gpt-4o")).build();
    }
}
