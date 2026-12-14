package com.hyrrapp.modules.webhook.security;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WebhookDestinationValidatorTest {
    private final WebhookDestinationValidator validator = new WebhookDestinationValidator(false,
            new OutboundNetworkSecurityService(false, host -> new InetAddress[]{
                    "example.com".equals(host)
                            ? InetAddress.getByAddress(new byte[]{8, 8, 8, 8})
                            : InetAddress.getByName(host)
            }));

    @Test void acceptsHttpsPublicDestination() { assertDoesNotThrow(() -> validator.validate("https://example.com/hooks")); }
    @Test void rejectsHttp() { assertThrows(BusinessException.class, () -> validator.validate("http://example.com/hooks")); }
    @Test void rejectsEmbeddedCredentials() { assertThrows(BusinessException.class, () -> validator.validate("https://user:pass@example.com/hooks")); }
    @Test void rejectsLoopback() { assertThrows(BusinessException.class, () -> validator.validate("https://127.0.0.1/hooks")); }
    @Test void rejectsPrivateHost() { assertThrows(BusinessException.class, () -> validator.validate("https://192.168.1.10/hooks")); }
}
