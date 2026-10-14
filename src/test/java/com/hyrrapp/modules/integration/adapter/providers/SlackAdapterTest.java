package com.hyrrapp.modules.integration.adapter.providers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.http.AdapterHttpClient;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SlackAdapterTest {

    private AdapterHttpClient httpClient;
    private ObjectMapper objectMapper;
    private SlackAdapter adapter;

    @BeforeEach
    void setUp() {
        httpClient = mock(AdapterHttpClient.class);
        objectMapper = new ObjectMapper();
        adapter = new SlackAdapter(httpClient, objectMapper);
    }

    @Test
    @DisplayName("Metadata reports expected capabilities and supported operations")
    void testMetadata() {
        AdapterMetadata meta = adapter.getMetadata();
        assertThat(meta.getProviderId()).isEqualTo("slack");
        assertThat(meta.getSupportedCapabilities()).contains(
                IntegrationCapability.TEST_CONNECTION,
                IntegrationCapability.DISCONNECT,
                IntegrationCapability.TOGGLE_STATUS
        );
        assertThat(meta.getSupportedOperations()).contains("SEND_NOTIFICATION", "READ_WORKSPACE", "READ_CHANNELS", "TEST_CONNECTION");
        assertThat(adapter.supportsOperation("SEND_NOTIFICATION")).isTrue();
        assertThat(adapter.supportsOperation("UNSUPPORTED_OP")).isFalse();
    }

    @Test
    @DisplayName("Configuration validation detects invalid channel formats without accepting webhook secrets in metadata")
    void testConfigurationValidation() {
        // Valid configuration
        AdapterConfigValidationResult validRes = adapter.validateConfiguration(Map.of(
                "defaultChannel", "#recruiting-alerts"
        ));
        assertThat(validRes.isValid()).isTrue();
        assertThat(validRes.getErrors()).isEmpty();

        // Invalid configuration
        AdapterConfigValidationResult invalidRes = adapter.validateConfiguration(Map.of(
                "defaultChannel", "invalid channel with spaces!!"
        ));
        assertThat(invalidRes.isValid()).isFalse();
        assertThat(invalidRes.getFieldErrors()).containsKey("defaultChannel");
        assertThat(invalidRes.getFieldErrors()).doesNotContainKey("webhookUrl");
    }

    @Test
    @DisplayName("validateConnection returns failure when no token or webhook is present")
    void testValidateConnectionMissingCredentials() {
        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId("slack")
                .scope(IntegrationScope.COMPANY)
                .credentials(Map.of())
                .configuration(Map.of())
                .build();

        AdapterValidationResult result = adapter.validateConnection(context);
        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.MISSING_CREDENTIALS);
    }

    @Test
    @DisplayName("validateConnection returns success on valid Slack auth.test response")
    void testValidateConnectionSuccess() throws Exception {
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn("{\"ok\": true, \"team\": \"Acme Corp\", \"user\": \"U12345\"}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(mockResponse);

        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId("slack")
                .scope(IntegrationScope.COMPANY)
                .credentials(Map.of("accessToken", "xoxb-valid-token-123"))
                .configuration(Map.of())
                .build();

        AdapterValidationResult result = adapter.validateConnection(context);
        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.getStatusMessage()).contains("Acme Corp");
    }

    @Test
    @DisplayName("validateConnection returns failure on Slack auth.test error response")
    void testValidateConnectionAuthFailure() throws Exception {
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn("{\"ok\": false, \"error\": \"invalid_auth\"}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(mockResponse);

        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId("slack")
                .scope(IntegrationScope.COMPANY)
                .credentials(Map.of("accessToken", "xoxb-expired-token"))
                .configuration(Map.of())
                .build();

        AdapterValidationResult result = adapter.validateConnection(context);
        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.AUTHORIZATION_EXPIRED);
        assertThat(result.getStatusMessage()).contains("invalid_auth");
    }

    @Test
    @DisplayName("executeOperation throws CapabilityNotSupportedException for unknown operations")
    void testExecuteUnsupportedOperation() {
        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId("slack")
                .scope(IntegrationScope.COMPANY)
                .build();

        assertThatThrownBy(() -> adapter.executeOperation("NON_EXISTENT_OP", context, Map.of()))
                .isInstanceOf(CapabilityNotSupportedException.class);
    }

    @Test
    @DisplayName("Bot-token send reports Slack's ok:false response as a safe failure")
    void testBotTokenSendRejectedBySlack() throws Exception {
        HttpResponse<String> mockResponse = mock(HttpResponse.class);
        when(mockResponse.statusCode()).thenReturn(200);
        when(mockResponse.body()).thenReturn("{\"ok\":false,\"error\":\"channel_not_found\"}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(mockResponse);

        AdapterOperationResult result = adapter.executeOperation("SEND_NOTIFICATION",
                AdapterExecutionContext.builder().providerId("slack").scope(IntegrationScope.COMPANY)
                        .credentials(Map.of("botToken", "xoxb-test-token")).build(),
                Map.of("channel", "#missing", "text", "safe test"));

        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.INVALID_PROVIDER_RESPONSE);
        assertThat(result.getMessage()).contains("channel_not_found");
    }

    @Test
    @DisplayName("READ_CHANNELS maps Slack pagination without following provider URLs")
    void testReadChannelsWithCursor() throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("{\"ok\":true,\"channels\":[{\"id\":\"C1\",\"name\":\"recruiting\"}],\"response_metadata\":{\"next_cursor\":\"next-1\"}}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(response);

        AdapterOperationResult result = adapter.executeOperation("READ_CHANNELS",
                AdapterExecutionContext.builder().providerId("slack").scope(IntegrationScope.COMPANY)
                        .credentials(Map.of("accessToken", "xoxb-safe-test-token")).build(), Map.of("cursor", "prior"));

        assertThat(result.isSuccessful()).isTrue();
        Map<String, Object> data = (Map<String, Object>) result.getData();
        assertThat(data).containsEntry("recordCount", 1).containsEntry("nextCursor", "next-1");
        verify(httpClient).execute(any(), any(java.net.URI.class), any(), eq("slack"), any());
    }

    @Test
    @DisplayName("READ_WORKSPACE returns safe workspace metadata from auth.test")
    void testReadWorkspace() throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("{\"ok\":true,\"team_id\":\"T1\",\"team\":\"Hiring\",\"user_id\":\"U1\",\"user\":\"bot\"}");
        when(httpClient.execute(any(), any(), any(), any(), any())).thenReturn(response);
        AdapterOperationResult result = adapter.executeOperation("READ_WORKSPACE",
                AdapterExecutionContext.builder().providerId("slack").scope(IntegrationScope.COMPANY)
                        .credentials(Map.of("accessToken", "xoxb-safe-test-token")).build(), Map.of());
        assertThat(result.isSuccessful()).isTrue();
        assertThat((Map<String, Object>) result.getData()).containsEntry("recordCount", 1);
    }
}
