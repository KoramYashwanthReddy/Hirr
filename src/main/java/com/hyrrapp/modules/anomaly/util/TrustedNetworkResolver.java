package com.hyrrapp.modules.anomaly.util;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Enterprise-grade Trusted Network Context Resolver (Module 24).
 * Strictly guards against header spoofing: only honors X-Forwarded-For when
 * the request remote address originates from an explicitly configured trusted proxy.
 * Computes coarse network prefixes and keyed HMACs for privacy preservation.
 */
@Slf4j
@Component
public class TrustedNetworkResolver {

    private final Set<String> trustedIps = new HashSet<>();
    private final List<CidrRange> trustedCidrs = new ArrayList<>();
    private final String hmacSecret;
    private final String hmacKeyVersion;

    public TrustedNetworkResolver(
            @Value("${app.security.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16}") String trustedProxiesConfig,
            @Value("${app.security.anomaly.hmac-secret:${HYRRAPP_ANOMALY_HMAC_SECRET:}}") String hmacSecret,
            @Value("${app.security.anomaly.hmac-key-version:v1}") String hmacKeyVersion
    ) {
        this.hmacSecret = hmacSecret;
        this.hmacKeyVersion = hmacKeyVersion;
        parseTrustedProxies(trustedProxiesConfig);
    }

    private void parseTrustedProxies(String config) {
        if (config == null || config.isBlank()) {
            trustedIps.add("127.0.0.1");
            trustedIps.add("::1");
            return;
        }

        String[] tokens = config.split(",");
        for (String token : tokens) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.contains("/")) {
                try {
                    trustedCidrs.add(new CidrRange(trimmed));
                } catch (Exception ex) {
                    log.warn("Invalid CIDR range in trusted proxy configuration: {}", trimmed);
                }
            } else {
                trustedIps.add(normalizeIp(trimmed));
            }
        }
    }

    /**
     * Resolves the authoritative client IP address.
     */
    public String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "127.0.0.1";
        }

        String remoteAddr = normalizeIp(request.getRemoteAddr());
        if (!isTrustedProxy(remoteAddr)) {
            // Untrusted direct client connection; do not inspect forwarding headers
            return remoteAddr;
        }

        // Remote address is a verified trusted proxy -> evaluate X-Forwarded-For
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            String[] ips = xForwardedFor.split(",");
            for (String rawIp : ips) {
                String candidate = normalizeIp(rawIp.trim());
                if (isValidIp(candidate) && !isTrustedProxy(candidate)) {
                    return candidate;
                }
            }
        }

        return remoteAddr;
    }

    public boolean isTrustedProxy(String ip) {
        if (ip == null || ip.isBlank()) return false;
        String norm = normalizeIp(ip);
        if (trustedIps.contains(norm)) {
            return true;
        }
        for (CidrRange cidr : trustedCidrs) {
            if (cidr.contains(norm)) {
                return true;
            }
        }
        return false;
    }

    public String normalizeIp(String ip) {
        if (ip == null) return "127.0.0.1";
        String trimmed = ip.trim();
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        if ("0:0:0:0:0:0:0:1".equals(trimmed)) {
            return "::1";
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    public boolean isValidIp(String ip) {
        if (ip == null || ip.isBlank()) return false;
        try {
            InetAddress.getByName(ip);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Computes a coarse network prefix for privacy-safe correlation:
     * - IPv4: /24 subnet (e.g. 192.168.1.120 -> 192.168.1.0/24)
     * - IPv6: /48 prefix (e.g. 2001:db8:abcd:0012:: -> 2001:db8:abcd::/48)
     */
    public String computeNetworkPrefix(String ip) {
        String normalized = normalizeIp(ip);
        if (normalized.contains(":")) {
            // IPv6
            String[] parts = normalized.split(":");
            if (parts.length >= 3) {
                return parts[0] + ":" + parts[1] + ":" + parts[2] + "::/48";
            }
            return normalized + "/48";
        } else if (normalized.contains(".")) {
            // IPv4
            int lastDot = normalized.lastIndexOf('.');
            if (lastDot > 0) {
                return normalized.substring(0, lastDot) + ".0/24";
            }
            return normalized + "/24";
        }
        return normalized;
    }

    /**
     * Produces a keyed HMAC-SHA256 representation of the IP to ensure zero raw PII storage.
     */
    public String computeHmac(String input) {
        if (input == null || input.isBlank() || hmacSecret == null || hmacSecret.isBlank()) {
            return "";
        }
        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(hmacSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            hmac.init(keySpec);
            byte[] bytes = hmac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            log.error("Failed to compute HMAC: {}", ex.getMessage());
            return "";
        }
    }

    public String getHmacKeyVersion() {
        return hmacKeyVersion;
    }

    static class CidrRange {
        private final long network;
        private final long mask;
        private final boolean isIpv4;

        CidrRange(String cidr) throws Exception {
            String[] parts = cidr.split("/");
            String ipPart = parts[0].trim();
            int prefixLength = Integer.parseInt(parts[1].trim());

            InetAddress inet = InetAddress.getByName(ipPart);
            byte[] bytes = inet.getAddress();

            if (bytes.length == 4) {
                this.isIpv4 = true;
                long ipLong = ((bytes[0] & 0xFFL) << 24)
                        | ((bytes[1] & 0xFFL) << 16)
                        | ((bytes[2] & 0xFFL) << 8)
                        | (bytes[3] & 0xFFL);
                this.mask = prefixLength == 0 ? 0L : ~((1L << (32 - prefixLength)) - 1L) & 0xFFFFFFFFL;
                this.network = ipLong & this.mask;
            } else {
                this.isIpv4 = false;
                this.network = 0;
                this.mask = 0;
            }
        }

        boolean contains(String ip) {
            if (!isIpv4) return false;
            try {
                InetAddress inet = InetAddress.getByName(ip);
                byte[] bytes = inet.getAddress();
                if (bytes.length != 4) return false;
                long ipLong = ((bytes[0] & 0xFFL) << 24)
                        | ((bytes[1] & 0xFFL) << 16)
                        | ((bytes[2] & 0xFFL) << 8)
                        | (bytes[3] & 0xFFL);
                return (ipLong & mask) == network;
            } catch (Exception e) {
                return false;
            }
        }
    }
}

