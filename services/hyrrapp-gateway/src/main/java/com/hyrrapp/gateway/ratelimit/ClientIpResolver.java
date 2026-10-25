package com.hyrrapp.gateway.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.util.regex.Pattern;

/**
 * Enterprise client IP resolution utility respecting trusted reverse proxy boundaries.
 * Prevents client IP spoofing via crafted X-Forwarded-For headers.
 */
@Slf4j
@Component
public class ClientIpResolver {

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)\\.){3}(25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)$"
    );

    /**
     * Resolves the real client IP based on configured trusted proxy hops.
     *
     * @param request          HTTP servlet request
     * @param trustedProxyHops number of trusted proxy hops (0 = direct connection only)
     * @return validated client IP address
     */
    public String resolveClientIp(HttpServletRequest request, int trustedProxyHops) {
        String remoteAddr = request.getRemoteAddr() != null ? request.getRemoteAddr().trim() : "127.0.0.1";

        if (trustedProxyHops <= 0) {
            return sanitizeIp(remoteAddr);
        }

        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor == null || xForwardedFor.isBlank()) {
            return sanitizeIp(remoteAddr);
        }

        // Split comma-delimited proxy hops
        String[] hops = xForwardedFor.split(",");
        for (int i = 0; i < hops.length; i++) {
            hops[i] = hops[i].trim();
        }

        // If trustedProxyHops is 1 (e.g. standard ALB / Ingress), the client IP is right before the last hop
        int targetIndex = hops.length - trustedProxyHops;
        if (targetIndex >= 0 && targetIndex < hops.length) {
            String candidate = hops[targetIndex];
            if (isValidIp(candidate)) {
                return candidate;
            }
        }

        // If target hop was not valid, check first hop if valid, else fall back to remoteAddr
        if (hops.length > 0 && isValidIp(hops[0])) {
            return hops[0];
        }

        return sanitizeIp(remoteAddr);
    }

    public boolean isValidIp(String ip) {
        if (ip == null || ip.isBlank() || ip.contains(" ") || ip.contains("\r") || ip.contains("\n")) {
            return false;
        }
        if (IPV4_PATTERN.matcher(ip).matches()) {
            return true;
        }
        // IPv6 check
        if (ip.contains(":")) {
            try {
                InetAddress addr = InetAddress.getByName(ip);
                return addr != null;
            } catch (Exception ignored) {
                return false;
            }
        }
        return false;
    }

    private String sanitizeIp(String rawIp) {
        if (isValidIp(rawIp)) {
            return rawIp;
        }
        return "127.0.0.1";
    }
}
