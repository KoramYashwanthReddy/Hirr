package com.hyrrapp.modules.integration.resilience;

import com.hyrrapp.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.*;
import java.util.*;

/**
 * Enterprise Outbound Network Security & SSRF Protection Engine.
 * Defends outbound HTTP calls across provider adapters, webhooks, API explorer, and OAuth against:
 * - Loopback addresses (127.0.0.0/8, ::1)
 * - Private RFC 1918 IPv4 ranges (10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16)
 * - Shared address space (100.64.0.0/10)
 * - Link-local and cloud metadata addresses (169.254.0.0/16, fe80::/10, 169.254.169.254)
 * - IPv6 unique local (fc00::/7) and multicast (ff00::/8)
 * - IPv4-mapped IPv6 addresses (::ffff:127.0.0.1, ::ffff:10.x.x.x, etc.)
 * - Internal hostname domains (.localhost, .local, .internal, metadata.google.internal, instance-data.ec2.internal)
 * - User-info URL credential injection (http://user:pass@host)
 * - Disallowed network ports (limiting outbound connections to standard HTTP/HTTPS ports)
 * - Scheme manipulation (enforcing HTTPS, optional HTTP flag)
 */
@Slf4j
@Service
public class OutboundNetworkSecurityService {

    private static final Set<Integer> ALLOWED_PORTS = Set.of(80, 443, 8080, 8443);

    private static final Set<String> BLOCKED_HOST_SUFFIXES = Set.of(
            "localhost",
            ".localhost",
            ".local",
            ".internal",
            ".lan",
            ".home.arpa"
    );

    private static final Set<String> BLOCKED_EXACT_HOSTS = Set.of(
            "localhost",
            "metadata.google.internal",
            "instance-data.ec2.internal",
            "metadata.packet.net",
            "169.254.169.254"
    );

    private final boolean allowHttp;
    private final boolean egressProxyEnabled;
    private final String egressProxyHost;
    private final int egressProxyPort;
    private final HostAddressResolver hostAddressResolver;

    public OutboundNetworkSecurityService() {
        this(false, false, null, 4750);
    }

    public OutboundNetworkSecurityService(
            @Value("${hyrrapp.integration.outbound.allow-http:false}") boolean allowHttp) {
        this(allowHttp, false, null, 4750);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public OutboundNetworkSecurityService(
            @Value("${hyrrapp.integration.outbound.allow-http:false}") boolean allowHttp,
            @Value("${hyrrapp.integration.outbound.egress-proxy.enabled:${EGRESS_PROXY_ENABLED:false}}") boolean egressProxyEnabled,
            @Value("${hyrrapp.integration.outbound.egress-proxy.host:${EGRESS_PROXY_HOST:}}") String egressProxyHost,
            @Value("${hyrrapp.integration.outbound.egress-proxy.port:${EGRESS_PROXY_PORT:4750}}") int egressProxyPort,
            HostAddressResolver hostAddressResolver) {
        this.allowHttp = allowHttp;
        this.egressProxyEnabled = egressProxyEnabled;
        this.egressProxyHost = egressProxyHost;
        this.egressProxyPort = egressProxyPort;
        this.hostAddressResolver = hostAddressResolver;
    }

    public OutboundNetworkSecurityService(boolean allowHttp, boolean egressProxyEnabled,
                                          String egressProxyHost, int egressProxyPort) {
        this(allowHttp, egressProxyEnabled, egressProxyHost, egressProxyPort, InetAddress::getAllByName);
    }

    public OutboundNetworkSecurityService(boolean allowHttp, HostAddressResolver hostAddressResolver) {
        this(allowHttp, false, null, 4750, hostAddressResolver);
    }

    /**
     * Applies standard outbound security policies to an HttpClient.Builder:
     * 1. Strictly forces HttpClient.Redirect.NEVER to prevent redirect-based SSRF/rebinding.
     * 2. If an egress proxy is enabled, configures the proxy selector with the designated host and port.
     */
    public java.net.http.HttpClient.Builder configureHttpClientBuilder(java.net.http.HttpClient.Builder builder) {
        builder.followRedirects(java.net.http.HttpClient.Redirect.NEVER);
        if (egressProxyEnabled && egressProxyHost != null && !egressProxyHost.isBlank()) {
            builder.proxy(ProxySelector.of(new InetSocketAddress(egressProxyHost, egressProxyPort)));
            log.info("Configured outbound HttpClient with egress forward proxy at {}:{}", egressProxyHost, egressProxyPort);
        }
        return builder;
    }

    public boolean isEgressProxyEnabled() {
        return egressProxyEnabled;
    }

    public String getEgressProxyHost() {
        return egressProxyHost;
    }

    public int getEgressProxyPort() {
        return egressProxyPort;
    }

    /**
     * Validates a destination URI against SSRF, internal resolution, and port restrictions.
     */
    public void validateDestination(URI uri, List<String> domainAllowlist, String context) {
        if (uri == null) {
            throw new BusinessException("Destination URI cannot be null for context: " + context);
        }

        // 1. Validate scheme
        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!("https".equals(scheme) || (allowHttp && "http".equals(scheme)))) {
            throw new BusinessException("Destination URI must use HTTPS protocol (context: " + context + ")");
        }

        // 2. Reject user info
        if (uri.getUserInfo() != null) {
            throw new BusinessException("Destination URI must not contain embedded user credentials");
        }

        // 3. Validate host presence
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BusinessException("Destination URI host is missing or invalid");
        }
        String normalizedHost = host.toLowerCase(Locale.ROOT).trim();

        // 4. Validate port
        int port = uri.getPort();
        if (port != -1 && !ALLOWED_PORTS.contains(port)) {
            throw new BusinessException(String.format("Destination port %d is not permitted for outbound requests (allowed: %s)", port, ALLOWED_PORTS));
        }

        // 5. Hostname suffix & exact blocks
        if (BLOCKED_EXACT_HOSTS.contains(normalizedHost)) {
            throw new BusinessException("Destination host '" + normalizedHost + "' is a prohibited metadata or local endpoint");
        }
        for (String suffix : BLOCKED_HOST_SUFFIXES) {
            if (normalizedHost.equals(suffix) || normalizedHost.endsWith(suffix.startsWith(".") ? suffix : "." + suffix)) {
                throw new BusinessException("Destination host '" + normalizedHost + "' resolves to a prohibited local or internal domain");
            }
        }

        // 6. Domain allowlist check if specified
        if (domainAllowlist != null && !domainAllowlist.isEmpty()) {
            boolean matchesAllowlist = domainAllowlist.stream().anyMatch(allowed -> {
                String normAllowed = allowed.toLowerCase(Locale.ROOT).trim();
                return normalizedHost.equals(normAllowed) || normalizedHost.endsWith("." + normAllowed);
            });
            if (!matchesAllowlist) {
                throw new BusinessException(String.format("Destination host '%s' is not in approved allowlist for %s: %s",
                        normalizedHost, context, domainAllowlist));
            }
        }

        // 7. Resolve all IP addresses and verify none are private, loopback, link-local, or cloud metadata
        validateResolvedAddresses(normalizedHost, context);
    }

    /**
     * Resolves all DNS records for the host and ensures none resolve to prohibited IP ranges.
     */
    public void validateResolvedAddresses(String host, String context) {
        try {
            InetAddress[] addresses = hostAddressResolver.resolve(host);
            validateAddressList(addresses, host, context);
        } catch (UnknownHostException ex) {
            throw new BusinessException("Destination hostname '" + host + "' could not be resolved");
        }
    }

    /**
     * Validates an array of resolved addresses against prohibited network ranges.
     * Ensures that if ANY resolved IP address is prohibited, the entire request is rejected.
     */
    public void validateAddressList(InetAddress[] addresses, String host, String context) {
        if (addresses == null || addresses.length == 0) {
            throw new BusinessException("Destination hostname '" + host + "' did not yield any IP addresses");
        }
        for (InetAddress address : addresses) {
            if (isProhibitedIpAddress(address)) {
                log.warn("SSRF blocked destination '{}' (context: {}) resolving to prohibited address: {}",
                        host, context, address.getHostAddress());
                throw new BusinessException("Destination host '" + host + "' resolves to a prohibited internal or private network address (" + address.getHostAddress() + ")");
            }
        }
    }

    /**
     * Checks if an IP address belongs to any prohibited range (loopback, private, link-local, cloud metadata, multicast, IPv4-mapped IPv6).
     */
    public boolean isProhibitedIpAddress(InetAddress address) {
        if (address == null) {
            return true;
        }

        if (address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isAnyLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }

        byte[] bytes = address.getAddress();

        // Check IPv4
        if (bytes.length == 4) {
            int a = bytes[0] & 0xFF;
            int b = bytes[1] & 0xFF;
            // 0.0.0.0/8
            if (a == 0) return true;
            // 10.0.0.0/8 (RFC 1918)
            if (a == 10) return true;
            // 127.0.0.0/8 (Loopback)
            if (a == 127) return true;
            // 169.254.0.0/16 (Link Local & AWS/GCP/Azure Metadata 169.254.169.254)
            if (a == 169 && b == 254) return true;
            // 172.16.0.0/12 (RFC 1918)
            if (a == 172 && (b >= 16 && b <= 31)) return true;
            // 192.168.0.0/16 (RFC 1918)
            if (a == 192 && b == 168) return true;
            // 100.64.0.0/10 (Carrier-Grade NAT / Shared Address Space)
            if (a == 100 && (b >= 64 && b <= 127)) return true;
            // 198.18.0.0/15 (Benchmark tests)
            if (a == 198 && (b == 18 || b == 19)) return true;
            // 240.0.0.0/4 (Reserved)
            if (a >= 240) return true;
            return false;
        }

        // Check IPv6
        if (bytes.length == 16) {
            // Check for IPv4-mapped IPv6 address (::ffff:x.x.x.x)
            boolean isIpv4Mapped = true;
            for (int i = 0; i < 10; i++) {
                if (bytes[i] != 0) { isIpv4Mapped = false; break; }
            }
            if (isIpv4Mapped && (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF) {
                // Extract embedded IPv4
                byte[] ipv4Bytes = new byte[4];
                System.arraycopy(bytes, 12, ipv4Bytes, 0, 4);
                try {
                    InetAddress mappedIpv4 = InetAddress.getByAddress(ipv4Bytes);
                    return isProhibitedIpAddress(mappedIpv4);
                } catch (UnknownHostException e) {
                    return true;
                }
            }

            int firstByte = bytes[0] & 0xFF;
            // fe80::/10 Link-Local
            if (firstByte == 0xFE && (bytes[1] & 0xC0) == 0x80) return true;
            // fc00::/7 Unique Local
            if ((firstByte & 0xFE) == 0xFC) return true;
            // ff00::/8 Multicast
            if (firstByte == 0xFF) return true;
            // ::1 Loopback
            boolean allZerosExceptLast = true;
            for (int i = 0; i < 15; i++) {
                if (bytes[i] != 0) { allZerosExceptLast = false; break; }
            }
            if (allZerosExceptLast && bytes[15] == 1) return true;
            // :: Unspecified
            if (allZerosExceptLast && bytes[15] == 0) return true;
        }

        return false;
    }
}
