package com.hyrrapp.modules.integration.adapter.providers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.AdapterErrorCode;
import com.hyrrapp.modules.integration.adapter.core.AdapterExecutionContext;
import com.hyrrapp.modules.integration.adapter.core.AdapterValidationResult;
import com.hyrrapp.modules.integration.adapter.http.AdapterHttpClient;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.Map;
import java.util.List;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GreenhouseAtsAdapterTest {

    private AdapterHttpClient httpClient;
    private ObjectMapper objectMapper;
    private GreenhouseAtsAdapter adapter;

    @BeforeEach
    void setUp() {
        httpClient = mock(AdapterHttpClient.class);
        objectMapper = new ObjectMapper();
        adapter = new GreenhouseAtsAdapter(httpClient, objectMapper);
    }

    @Test
    @DisplayName("validateConnection fails when Harvest v3 OAuth access token is missing")
    void testValidateConnectionMissingAccessToken() {
        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId("greenhouse-ats")
                .scope(IntegrationScope.COMPANY)
                .credentials(Map.of())
                .configuration(Map.of())
                .build();

        AdapterValidationResult result = adapter.validateConnection(context);
        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.MISSING_CREDENTIALS);
    }

    @Test
    @DisplayName("validateConnection succeeds when Harvest API responds 200 OK")
    void testValidateConnectionSuccess() throws Exception {
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn("[{\"id\": 1, \"name\": \"Admin User\"}]");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(mockResponse);

        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId("greenhouse-ats")
                .scope(IntegrationScope.COMPANY)
                .credentials(Map.of("accessToken", "test-harvest-v3-access-token"))
                .configuration(Map.of())
                .build();

        AdapterValidationResult result = adapter.validateConnection(context);
        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.getStatusMessage()).contains("Greenhouse Harvest v3 API");
    }

    @Test
    @DisplayName("READ_JOBS safely handles empty pages and next cursor headers")
    void testReadJobsPaginationAndEmptyPage() throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("[]");
        when(response.headers()).thenReturn(java.net.http.HttpHeaders.of(
                Map.of("Link", List.of("<https://harvest.greenhouse.io/v3/job_posts?cursor=next-1>; rel=next")), (a, b) -> true));
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(response);
        var result = adapter.executeOperation("READ_JOBS", context(), Map.of());
        assertThat(result.isSuccessful()).isTrue();
        assertThat((Map<String, Object>) result.getData()).containsEntry("recordCount", 0).containsEntry("nextCursor", "next-1");
    }

    @Test
    @DisplayName("READ_CANDIDATES classifies provider rate limits without exposing credentials")
    void testRateLimit() {
        when(httpClient.execute(any(), any(), any(), any(), any()))
                .thenThrow(new com.hyrrapp.modules.integration.adapter.core.AdapterRateLimitException("greenhouse-ats", "Provider rate limit exceeded", Duration.ofSeconds(30), "corr"));
        var result = adapter.executeOperation("READ_CANDIDATES", context(), Map.of());
        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.RATE_LIMITED);
        assertThat(result.getMessage()).doesNotContain("test-harvest-v3-access-token");
    }

    private AdapterExecutionContext context() {
        return AdapterExecutionContext.builder().providerId("greenhouse-ats").scope(IntegrationScope.COMPANY)
                .credentials(Map.of("accessToken", "test-harvest-v3-access-token")).configuration(Map.of()).build();
    }
}
