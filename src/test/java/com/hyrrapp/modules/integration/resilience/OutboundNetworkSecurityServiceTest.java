package com.hyrrapp.modules.integration.resilience;

import com.hyrrapp.common.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OutboundNetworkSecurityService SSRF & Network Hardening Tests")
class OutboundNetworkSecurityServiceTest {

    private OutboundNetworkSecurityService service;

    @BeforeEach
    void setUp() {
        // Enforce HTTPS-only by default (allowHttp = false)
        service = new OutboundNetworkSecurityService(false);
    }

    @Nested
    @DisplayName("Scheme & Protocol Validation")
    class SchemeValidation {

        @Test
        @DisplayName("Rejects plaintext HTTP when allowHttp is false")
        void rejectsPlaintextHttp() {
            URI uri = URI.create("http://api.greenhouse.io/v1/candidates");
            BusinessException ex = assertThrows(BusinessException.class, () ->
                    service.validateDestination(uri, null, "test"));
            assertTrue(ex.getMessage().contains("must use HTTPS"));
        }

        @Test
        @DisplayName("Rejects unsupported schemes like file, ftp, gopher")
        void rejectsUnsupportedSchemes() {
            assertThrows(BusinessException.class, () ->
                    service.validateDestination(URI.create("file:///etc/passwd"), null, "test"));
            assertThrows(BusinessException.class, () ->
                    service.validateDestination(URI.create("ftp://ftp.example.com/file"), null, "test"));
            assertThrows(BusinessException.class, () ->
                    service.validateDestination(URI.create("gopher://gopher.example.com/"), null, "test"));
        }

        @Test
        @DisplayName("Allows HTTP when explicitly configured for test environments")
        void allowsHttpWhenConfigured() {
            OutboundNetworkSecurityService httpService = new OutboundNetworkSecurityService(true);
            URI uri = URI.create("http://webhook.site/test");
            // Should not throw scheme exception (may fail resolution or pass)
            assertDoesNotThrow(() -> {
                try {
                    httpService.validateDestination(uri, null, "test");
                } catch (BusinessException be) {
                    // Allowed to fail if hostname cannot be resolved in offline environment, but NOT for scheme
                    assertFalse(be.getMessage().contains("must use HTTPS"));
                }
            });
        }
    }

    @Nested
    @DisplayName("Host and UserInfo Validation")
    class HostAndUserInfoValidation {

        @Test
        @DisplayName("Rejects URIs with embedded user info credentials")
        void rejectsUserInfoCredentials() {
            URI uri = URI.create("https://admin:secret@api.greenhouse.io/v1/candidates");
            BusinessException ex = assertThrows(BusinessException.class, () ->
                    service.validateDestination(uri, null, "test"));
            assertTrue(ex.getMessage().contains("user credentials"));
        }

        @Test
        @DisplayName("Rejects localhost and internal domain names")
        void rejectsLocalhostAndInternalDomains() {
            assertThrows(BusinessException.class, () ->
                    service.validateDestination(URI.create("https://localhost/api"), null, "test"));
            assertThrows(BusinessException.class, () ->
                    service.validateDestination(URI.create("https://service.local/api"), null, "test"));
            assertThrows(BusinessException.class, () ->
                    service.validateDestination(URI.create("https://db.internal/api"), null, "test"));
            assertThrows(BusinessException.class, () ->
                    service.validateDestination(URI.create("https://metadata.google.internal/computeMetadata/v1/"), null, "test"));
            assertThrows(BusinessException.class, () ->
                    service.validateDestination(URI.create("https://instance-data.ec2.internal/latest/meta-data/"), null, "test"));
        }

        @Test
        @DisplayName("Rejects non-standard ports")
        void rejectsNonStandardPorts() {
            URI uri = URI.create("https://api.github.com:22/ssh");
            BusinessException ex = assertThrows(BusinessException.class, () ->
                    service.validateDestination(uri, null, "test"));
            assertTrue(ex.getMessage().contains("Destination port 22 is not permitted"));
        }
    }

    @Nested
    @DisplayName("IP Address Range Validation (SSRF)")
    class IpAddressRangeValidation {

        @Test
        @DisplayName("Identifies loopback addresses as prohibited")
        void identifiesLoopback() throws Exception {
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("127.0.0.1")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("127.0.1.1")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("::1")));
        }

        @Test
        @DisplayName("Identifies private RFC 1918 IPv4 ranges as prohibited")
        void identifiesPrivateIpv4() throws Exception {
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("10.0.0.1")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("10.255.255.255")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("172.16.0.1")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("172.31.255.255")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("192.168.1.1")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("192.168.254.254")));
        }

        @Test
        @DisplayName("Identifies link-local and cloud metadata 169.254.169.254 as prohibited")
        void identifiesLinkLocalAndMetadata() throws Exception {
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("169.254.169.254")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("169.254.1.1")));
        }

        @Test
        @DisplayName("Identifies Carrier-Grade NAT (100.64.0.0/10) as prohibited")
        void identifiesCgnat() throws Exception {
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("100.64.0.1")));
            assertTrue(service.isProhibitedIpAddress(InetAddress.getByName("100.127.255.255")));
        }

        @Test
        @DisplayName("Identifies IPv4-mapped IPv6 addresses (::ffff:127.0.0.1) as prohibited")
        void identifiesIpv4MappedIpv6() throws Exception {
            byte[] mappedLoopback = new byte[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, (byte) 0xff, (byte) 0xff, 127, 0, 0, 1};
            InetAddress addr = InetAddress.getByAddress(mappedLoopback);
            assertTrue(service.isProhibitedIpAddress(addr));

            byte[] mappedPrivate = new byte[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, (byte) 0xff, (byte) 0xff, 10, 0, 0, 1};
            InetAddress privAddr = InetAddress.getByAddress(mappedPrivate);
            assertTrue(service.isProhibitedIpAddress(privAddr));
        }

        @Test
        @DisplayName("Identifies IPv6 unique local (fc00::/7) and link-local (fe80::/10) as prohibited")
        void identifiesIpv6UniqueLocalAndLinkLocal() throws Exception {
            InetAddress ula = InetAddress.getByName("fc00::1");
            assertTrue(service.isProhibitedIpAddress(ula));

            InetAddress linkLocal = InetAddress.getByName("fe80::1");
            assertTrue(service.isProhibitedIpAddress(linkLocal));
        }

        @Test
        @DisplayName("Allows legitimate public IP addresses")
        void allowsPublicIpAddresses() throws Exception {
            assertFalse(service.isProhibitedIpAddress(InetAddress.getByName("8.8.8.8")));
            assertFalse(service.isProhibitedIpAddress(InetAddress.getByName("1.1.1.1")));
            assertFalse(service.isProhibitedIpAddress(InetAddress.getByName("140.82.121.4"))); // GitHub
        }
    }

    @Nested
    @DisplayName("Domain Allowlist Validation")
    class DomainAllowlistValidation {

        @Test
        @DisplayName("Blocks domains not matching the configured allowlist")
        void blocksNonAllowlistedDomains() {
            URI uri = URI.create("https://evil-attacker.com/webhook");
            List<String> allowlist = List.of("api.greenhouse.io", "api.lever.co");
            BusinessException ex = assertThrows(BusinessException.class, () ->
                    service.validateDestination(uri, allowlist, "Greenhouse"));
            assertTrue(ex.getMessage().contains("not in approved allowlist"));
        }
    }

    @Nested
    @DisplayName("DNS Rebinding & Multi-Answer Protection")
    class DnsRebindingProtection {

        @Test
        @DisplayName("Rejects DNS response when multi-answer includes both public and private IP")
        void rejectsMixedPublicAndPrivateDnsAnswers() throws Exception {
            InetAddress publicIp = InetAddress.getByName("8.8.8.8");
            InetAddress privateIp = InetAddress.getByName("192.168.1.1");
            InetAddress[] mixedAnswers = new InetAddress[]{publicIp, privateIp};

            BusinessException ex = assertThrows(BusinessException.class, () ->
                    service.validateAddressList(mixedAnswers, "dual-homed.example.com", "test"));
            assertTrue(ex.getMessage().contains("resolves to a prohibited internal or private network address"));
        }

        @Test
        @DisplayName("Rejects DNS response when multi-answer includes cloud metadata address")
        void rejectsAnswersContainingMetadata() throws Exception {
            InetAddress publicIp = InetAddress.getByName("1.1.1.1");
            InetAddress metadataIp = InetAddress.getByName("169.254.169.254");
            InetAddress[] mixed = new InetAddress[]{publicIp, metadataIp};

            BusinessException ex = assertThrows(BusinessException.class, () ->
                    service.validateAddressList(mixed, "rebind.example.com", "test"));
            assertTrue(ex.getMessage().contains("resolves to a prohibited internal or private network address"));
        }

        @Test
        @DisplayName("Rejects DNS answer when hostname switches to loopback on second resolution")
        void rejectsRebindingToLoopback() throws Exception {
            // First resolution: public IP (valid)
            InetAddress[] firstResolution = new InetAddress[]{InetAddress.getByName("8.8.8.8")};
            assertDoesNotThrow(() -> service.validateAddressList(firstResolution, "rebind-target.com", "test"));

            // Subsequent resolution (rebind attack): returns loopback IP
            InetAddress[] secondResolution = new InetAddress[]{InetAddress.getByName("127.0.0.1")};
            BusinessException ex = assertThrows(BusinessException.class, () ->
                    service.validateAddressList(secondResolution, "rebind-target.com", "test"));
            assertTrue(ex.getMessage().contains("resolves to a prohibited internal or private network address"));
        }
    }

    @Nested
    @DisplayName("Egress Forward Proxy Configuration")
    class EgressProxyConfigurationTests {

        @Test
        @DisplayName("Configures egress forward proxy and forces Redirect.NEVER when proxy enabled")
        void configuresProxyWhenEnabled() {
            OutboundNetworkSecurityService proxyService = new OutboundNetworkSecurityService(false, true, "10.0.1.50", 4750);
            assertTrue(proxyService.isEgressProxyEnabled());
            assertEquals("10.0.1.50", proxyService.getEgressProxyHost());
            assertEquals(4750, proxyService.getEgressProxyPort());

            java.net.http.HttpClient.Builder builder = java.net.http.HttpClient.newBuilder();
            proxyService.configureHttpClientBuilder(builder);
            java.net.http.HttpClient client = builder.build();

            assertEquals(java.net.http.HttpClient.Redirect.NEVER, client.followRedirects());
            assertTrue(client.proxy().isPresent());
        }

        @Test
        @DisplayName("Does not attach proxy when egress proxy is disabled, but enforces Redirect.NEVER")
        void directEgressWhenProxyDisabled() {
            OutboundNetworkSecurityService directService = new OutboundNetworkSecurityService(false, false, null, 4750);
            assertFalse(directService.isEgressProxyEnabled());

            java.net.http.HttpClient.Builder builder = java.net.http.HttpClient.newBuilder();
            directService.configureHttpClientBuilder(builder);
            java.net.http.HttpClient client = builder.build();

            assertEquals(java.net.http.HttpClient.Redirect.NEVER, client.followRedirects());
            assertFalse(client.proxy().isPresent());
        }
    }
}
