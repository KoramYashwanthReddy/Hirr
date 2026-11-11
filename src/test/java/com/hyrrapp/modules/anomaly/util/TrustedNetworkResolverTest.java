package com.hyrrapp.modules.anomaly.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 24: Trusted Network Resolver Tests")
class TrustedNetworkResolverTest {

    private TrustedNetworkResolver resolver;

    @BeforeEach
    void setUp() {
        // Trusted proxies: localhost and 10.0.0.0/8
        resolver = new TrustedNetworkResolver(
                "127.0.0.1,::1,10.0.0.0/8",
                "test-hmac-secret-12345",
                "v1"
        );
    }

    @Test
    @DisplayName("Direct untrusted client connection ignores spoofed X-Forwarded-For header")
    void shouldIgnoreSpoofedHeaderFromUntrustedRemote() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.195"); // Public untrusted IP
        request.addHeader("X-Forwarded-For", "8.8.8.8, 1.1.1.1"); // Attempted spoof

        String resolved = resolver.resolveClientIp(request);

        assertThat(resolved).isEqualTo("203.0.113.195");
    }

    @Test
    @DisplayName("Trusted proxy connection honors authoritative client IP in X-Forwarded-For")
    void shouldHonorXForwardedForFromTrustedProxy() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1"); // Trusted local proxy
        request.addHeader("X-Forwarded-For", "198.51.100.42, 10.0.0.1");

        String resolved = resolver.resolveClientIp(request);

        assertThat(resolved).isEqualTo("198.51.100.42");
    }

    @Test
    @DisplayName("Computes coarse /24 network prefix for IPv4")
    void shouldComputeIpv4CoarsePrefix() {
        String prefix = resolver.computeNetworkPrefix("192.168.1.145");
        assertThat(prefix).isEqualTo("192.168.1.0/24");
    }

    @Test
    @DisplayName("Computes coarse /48 network prefix for IPv6")
    void shouldComputeIpv6CoarsePrefix() {
        String prefix = resolver.computeNetworkPrefix("2001:0db8:85a3:0000:0000:8a2e:0370:7334");
        assertThat(prefix).isEqualTo("2001:0db8:85a3::/48");
    }

    @Test
    @DisplayName("Computes deterministic keyed HMAC for IP address")
    void shouldComputeDeterministicKeyedHmac() {
        String hmac1 = resolver.computeHmac("203.0.113.195");
        String hmac2 = resolver.computeHmac("203.0.113.195");
        String hmacOther = resolver.computeHmac("203.0.113.196");

        assertThat(hmac1).isNotBlank();
        assertThat(hmac1).isEqualTo(hmac2);
        assertThat(hmac1).isNotEqualTo(hmacOther);
        assertThat(hmac1).doesNotContain("203.0.113.195"); // Privacy invariant: no raw IP
    }
}

