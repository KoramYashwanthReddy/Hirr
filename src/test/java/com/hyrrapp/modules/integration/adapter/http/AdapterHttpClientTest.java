package com.hyrrapp.modules.integration.adapter.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.AdapterErrorCode;
import com.hyrrapp.modules.integration.adapter.core.AdapterException;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.InetAddress;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdapterHttpClientTest {

    private AdapterHttpClient httpClient;

    @BeforeEach
    void setUp() {
        httpClient = new AdapterHttpClient(new ObjectMapper(),
                new OutboundNetworkSecurityService(false, host -> new InetAddress[]{
                        "api.slack.com".equals(host)
                                ? InetAddress.getByAddress(new byte[]{8, 8, 8, 8})
                                : InetAddress.getByName(host)
                }), null, null);
    }

    @Test
    @DisplayName("validateDestination blocks localhost, loopbacks, and non-allowed domains")
    void testValidateDestinationBlocksSsrf() {
        List<String> allowed = List.of("slack.com", "api.slack.com");

        // 1. localhost blocked
        assertThatThrownBy(() -> httpClient.validateDestination(URI.create("http://localhost:8080/evil"), allowed, "slack"))
                .isInstanceOf(AdapterException.class)
                .hasFieldOrPropertyWithValue("errorCode", AdapterErrorCode.SSRF_BLOCKED);

        // 2. Loopback IP blocked
        assertThatThrownBy(() -> httpClient.validateDestination(URI.create("http://127.0.0.1:9090/admin"), allowed, "slack"))
                .isInstanceOf(AdapterException.class)
                .hasFieldOrPropertyWithValue("errorCode", AdapterErrorCode.SSRF_BLOCKED);

        // 3. AWS metadata IP blocked
        assertThatThrownBy(() -> httpClient.validateDestination(URI.create("http://169.254.169.254/latest/meta-data"), allowed, "slack"))
                .isInstanceOf(AdapterException.class)
                .hasFieldOrPropertyWithValue("errorCode", AdapterErrorCode.SSRF_BLOCKED);

        // 4. Non-allowed external domain blocked
        assertThatThrownBy(() -> httpClient.validateDestination(URI.create("https://attacker-domain.com/steal"), allowed, "slack"))
                .isInstanceOf(AdapterException.class)
                .hasFieldOrPropertyWithValue("errorCode", AdapterErrorCode.SSRF_BLOCKED);
    }

    @Test
    @DisplayName("validateDestination accepts allowed domains")
    void testValidateDestinationAllowsPermittedDomains() {
        List<String> allowed = List.of("slack.com", "api.slack.com");

        assertThatNoException().isThrownBy(() ->
                httpClient.validateDestination(URI.create("https://api.slack.com/api/auth.test"), allowed, "slack"));
    }
}
