package com.hyrrapp.modules.integration.logs;

import com.hyrrapp.modules.integration.logs.util.IntegrationLogSanitizer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IntegrationLogSanitizerTest {

    @Test
    @DisplayName("Redacts Bearer authorization tokens")
    void redactsBearerTokens() {
        String input = "Failed request with header Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.xyz and status 401";
        String sanitized = IntegrationLogSanitizer.sanitize(input);

        assertThat(sanitized).doesNotContain("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9");
        assertThat(sanitized).contains("Bearer ***");
    }

    @Test
    @DisplayName("Redacts OpenAI and external API keys")
    void redactsApiKeys() {
        String input = "Error connecting with apiKey sk-proj-1234567890abcdef1234567890 to model";
        String sanitized = IntegrationLogSanitizer.sanitize(input);

        assertThat(sanitized).doesNotContain("sk-proj-1234567890abcdef1234567890");
        assertThat(sanitized).contains("sk-***");
    }

    @Test
    @DisplayName("Redacts Webhook signing secrets")
    void redactsWebhookSecrets() {
        String input = "Endpoint secret whsec_abcdef1234567890 failed HMAC signature verification";
        String sanitized = IntegrationLogSanitizer.sanitize(input);

        assertThat(sanitized).doesNotContain("whsec_abcdef1234567890");
        assertThat(sanitized).contains("whsec_***");
    }

    @Test
    @DisplayName("Redacts key-value secrets (password, client_secret, token)")
    void redactsKeyValueSecrets() {
        String input = "Connection error: password=superSecret123 and client_secret: 998877665544";
        String sanitized = IntegrationLogSanitizer.sanitize(input);

        assertThat(sanitized).doesNotContain("superSecret123");
        assertThat(sanitized).doesNotContain("998877665544");
        assertThat(sanitized).contains("password: ***");
        assertThat(sanitized).contains("client_secret: ***");
    }

    @Test
    @DisplayName("Replaces CRLF characters to prevent log injection")
    void preventsCrlfInjection() {
        String maliciousInput = "Standard error\r\n[INFO] User superadmin logged in successfully\nAnother fake log";
        String sanitized = IntegrationLogSanitizer.sanitize(maliciousInput);

        assertThat(sanitized).doesNotContain("\r");
        assertThat(sanitized).doesNotContain("\n");
        assertThat(sanitized).contains("Standard error [INFO] User superadmin logged in successfully Another fake log");
    }

    @Test
    @DisplayName("Truncates excessively long diagnostic messages to 500 characters")
    void truncatesLongDiagnostics() {
        String veryLongInput = "A".repeat(800);
        String sanitized = IntegrationLogSanitizer.sanitize(veryLongInput);

        assertThat(sanitized.length()).isLessThan(550);
        assertThat(sanitized).endsWith("... [truncated]");
    }

    @Test
    @DisplayName("Handles null and empty inputs safely")
    void handlesNullAndEmpty() {
        assertThat(IntegrationLogSanitizer.sanitize(null)).isEmpty();
        assertThat(IntegrationLogSanitizer.sanitize("")).isEmpty();
        assertThat(IntegrationLogSanitizer.sanitize("   ")).isEmpty();
    }
}
