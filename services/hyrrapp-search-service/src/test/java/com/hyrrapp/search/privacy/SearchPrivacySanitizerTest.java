package com.hyrrapp.search.privacy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SearchPrivacySanitizer Unit Tests (Module 44)")
class SearchPrivacySanitizerTest {

    @Test
    @DisplayName("Should mask email addresses in text")
    void shouldMaskEmailAddresses() {
        String input = "Candidate application submitted by john.doe@example.com for job 100";
        String masked = SearchPrivacySanitizer.maskSensitiveText(input);

        assertThat(masked).isEqualTo("Candidate application submitted by [REDACTED_EMAIL] for job 100");
    }

    @Test
    @DisplayName("Should mask phone numbers in various formats")
    void shouldMaskPhoneNumbers() {
        String input1 = "Call candidate at +1-555-123-4567 regarding offer";
        String input2 = "Direct line: (555) 234-5678";

        assertThat(SearchPrivacySanitizer.maskSensitiveText(input1))
                .contains("[REDACTED_PHONE]")
                .doesNotContain("555-123-4567");

        assertThat(SearchPrivacySanitizer.maskSensitiveText(input2))
                .contains("[REDACTED_PHONE]")
                .doesNotContain("234-5678");
    }

    @Test
    @DisplayName("Should mask US Social Security Numbers (SSN)")
    void shouldMaskSsn() {
        String input = "Background verification ssn: 123-45-6789 verified";
        String masked = SearchPrivacySanitizer.maskSensitiveText(input);

        assertThat(masked).contains("[REDACTED_SSN]").doesNotContain("123-45-6789");
    }

    @Test
    @DisplayName("Should mask Bearer JWT tokens")
    void shouldMaskBearerTokens() {
        String input = "Authorization failed with header: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.e30.t-ID";
        String masked = SearchPrivacySanitizer.maskSensitiveText(input);

        assertThat(masked).isEqualTo("Authorization failed with header: Bearer [REDACTED_TOKEN]");
    }

    @Test
    @DisplayName("Should mask explicit password, secret, and apikey parameters")
    void shouldMaskExplicitSecretParameters() {
        String input = "Failed connection to redis://auth:password=SuperSecret123!@localhost:6379?apiKey=abcdef123456";
        String masked = SearchPrivacySanitizer.maskSensitiveText(input);

        assertThat(masked)
                .contains("password=[REDACTED_SECRET]")
                .contains("apiKey=[REDACTED_SECRET]")
                .doesNotContain("SuperSecret123!")
                .doesNotContain("abcdef123456");
    }

    @Test
    @DisplayName("Should leave non-sensitive search terms intact")
    void shouldLeaveNonSensitiveSearchTermsIntact() {
        String query = "Principal Java Engineer Spring Boot AWS Microservices";
        String masked = SearchPrivacySanitizer.maskSensitiveText(query);

        assertThat(masked).isEqualTo(query);
    }

    @Test
    @DisplayName("Should correctly identify whether text contains PII")
    void shouldDetectPii() {
        assertThat(SearchPrivacySanitizer.containsPii("john@example.com")).isTrue();
        assertThat(SearchPrivacySanitizer.containsPii("123-45-6789")).isTrue();
        assertThat(SearchPrivacySanitizer.containsPii("+1 555-432-1098")).isTrue();

        assertThat(SearchPrivacySanitizer.containsPii("Software Engineer")).isFalse();
        assertThat(SearchPrivacySanitizer.containsPii("Java Developer in Bangalore")).isFalse();
        assertThat(SearchPrivacySanitizer.containsPii("")).isFalse();
        assertThat(SearchPrivacySanitizer.containsPii(null)).isFalse();
    }
}

