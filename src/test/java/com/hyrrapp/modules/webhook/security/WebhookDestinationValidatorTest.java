package com.hyrrapp.modules.webhook.security;

import com.hyrrapp.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WebhookDestinationValidatorTest {
    private final WebhookDestinationValidator validator = new WebhookDestinationValidator(false);

    @Test void acceptsHttpsPublicDestination() { assertDoesNotThrow(() -> validator.validate("https://example.com/hooks")); }
    @Test void rejectsHttp() { assertThrows(BusinessException.class, () -> validator.validate("http://example.com/hooks")); }
    @Test void rejectsEmbeddedCredentials() { assertThrows(BusinessException.class, () -> validator.validate("https://user:pass@example.com/hooks")); }
    @Test void rejectsLoopback() { assertThrows(BusinessException.class, () -> validator.validate("https://127.0.0.1/hooks")); }
    @Test void rejectsPrivateHost() { assertThrows(BusinessException.class, () -> validator.validate("https://192.168.1.10/hooks")); }
}
