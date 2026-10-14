package com.hyrrapp.modules.integration.adapter.providers;

import com.hyrrapp.modules.integration.adapter.core.AdapterConfigValidationResult;
import com.hyrrapp.modules.integration.adapter.core.AdapterErrorCode;
import com.hyrrapp.modules.integration.adapter.core.AdapterExecutionContext;
import com.hyrrapp.modules.integration.adapter.core.AdapterValidationResult;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SmtpRelayAdapterTest {

    private SmtpRelayAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new SmtpRelayAdapter();
    }

    @Test
    @DisplayName("Configuration validation blocks localhost, loopbacks, and invalid ports")
    void testConfigurationValidationBlocksLocalhost() {
        AdapterConfigValidationResult res = adapter.validateConfiguration(Map.of(
                "smtpHost", "127.0.0.1",
                "smtpPort", "99999",
                "fromEmail", "invalid-email"
        ));

        assertThat(res.isValid()).isFalse();
        assertThat(res.getFieldErrors()).containsKey("smtpHost");
        assertThat(res.getFieldErrors()).containsKey("smtpPort");
        assertThat(res.getFieldErrors()).containsKey("fromEmail");
    }

    @Test
    @DisplayName("validateConnection returns SSRF_BLOCKED when host is localhost")
    void testValidateConnectionBlocksSsrf() {
        AdapterExecutionContext context = AdapterExecutionContext.builder()
                .providerId("smtp-relay")
                .scope(IntegrationScope.COMPANY)
                .configuration(Map.of("smtpHost", "localhost", "smtpPort", "25"))
                .build();

        AdapterValidationResult result = adapter.validateConnection(context);
        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(AdapterErrorCode.SSRF_BLOCKED);
    }
}
