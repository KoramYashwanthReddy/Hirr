package com.hyrrapp.modules.calendar.security;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.calendar.dto.ValidateUrlResponse;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.integration.resilience.HostAddressResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.util.Locale;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboundUrlSecurityValidator {

    private final CalendarSecurityAuditService auditService;
    private final HostAddressResolver hostAddressResolver;

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    private static final Set<String> BLOCKED_HOSTS = Set.of(
            "localhost",
            "127.0.0.1",
            "::1",
            "metadata.google.internal",
            "169.254.169.254",
            "instance-data"
    );

    public void validateOutboundUrl(String urlStr, String context, String actorEmail) {
        ValidateUrlResponse check = checkUrl(urlStr);
        if (!check.isSafe()) {
            auditService.recordSecurityViolation(
                    actorEmail != null ? actorEmail : "SYSTEM",
                    "SSRF_PREVENTION_BLOCKED",
                    "OUTBOUND_URL",
                    urlStr,
                    String.format("Blocked potential SSRF outbound target in context '%s'. Reason: %s",
                            context, check.getRejectionReason())
            );
            throw new BadRequestException("Security validation failed: " + check.getRejectionReason());
        }
    }

    public boolean isSafe(String urlStr) {
        return checkUrl(urlStr).isSafe();
    }

    public ValidateUrlResponse checkUrl(String urlStr) {
        if (urlStr == null || urlStr.isBlank()) {
            return ValidateUrlResponse.builder()
                    .url(urlStr)
                    .safe(false)
                    .rejectionReason("URL cannot be null or empty")
                    .build();
        }

        try {
            URI uri = URI.create(urlStr.trim());
            String scheme = uri.getScheme();

            if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
                return ValidateUrlResponse.builder()
                        .url(urlStr)
                        .safe(false)
                        .scheme(scheme)
                        .rejectionReason(String.format("Scheme '%s' is not allowed. Only HTTP and HTTPS are permitted.", scheme))
                        .build();
            }

            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return ValidateUrlResponse.builder()
                        .url(urlStr)
                        .safe(false)
                        .scheme(scheme)
                        .rejectionReason("URL host is missing or invalid")
                        .build();
            }

            String lowerHost = host.toLowerCase(Locale.ROOT);
            if (BLOCKED_HOSTS.contains(lowerHost) || lowerHost.endsWith(".internal") || lowerHost.endsWith(".local")) {
                return ValidateUrlResponse.builder()
                        .url(urlStr)
                        .safe(false)
                        .scheme(scheme)
                        .host(host)
                        .rejectionReason(String.format("Destination host '%s' is restricted (internal/loopback/cloud-metadata target).", host))
                        .build();
            }

            // DNS / IP resolution check
            InetAddress[] addresses;
            try {
                addresses = hostAddressResolver.resolve(host);
            } catch (Exception ex) {
                // If DNS fails to resolve, reject it as unresolvable host
                return ValidateUrlResponse.builder()
                        .url(urlStr)
                        .safe(false)
                        .scheme(scheme)
                        .host(host)
                        .rejectionReason("Host could not be resolved: " + host)
                        .build();
            }

            for (InetAddress addr : addresses) {
                if (isPrivateOrLocalAddress(addr)) {
                    return ValidateUrlResponse.builder()
                            .url(urlStr)
                            .safe(false)
                            .scheme(scheme)
                            .host(host)
                            .rejectionReason(String.format("Resolved IP address '%s' belongs to a private, loopback, or cloud metadata network.", addr.getHostAddress()))
                            .build();
                }
            }

            return ValidateUrlResponse.builder()
                    .url(urlStr)
                    .safe(true)
                    .scheme(scheme)
                    .host(host)
                    .build();

        } catch (IllegalArgumentException ex) {
            return ValidateUrlResponse.builder()
                    .url(urlStr)
                    .safe(false)
                    .rejectionReason("Malformed URL syntax: " + ex.getMessage())
                    .build();
        }
    }

    private boolean isPrivateOrLocalAddress(InetAddress addr) {
        if (addr.isLoopbackAddress() || addr.isAnyLocalAddress() || addr.isLinkLocalAddress() || addr.isSiteLocalAddress()) {
            return true;
        }

        byte[] raw = addr.getAddress();

        // Check for 169.254.x.x link-local / cloud metadata (IPv4)
        if (raw.length == 4) {
            int b0 = raw[0] & 0xFF;
            int b1 = raw[1] & 0xFF;
            if (b0 == 169 && b1 == 254) return true;
            if (b0 == 10) return true;
            if (b0 == 172 && (b1 >= 16 && b1 <= 31)) return true;
            if (b0 == 192 && b1 == 168) return true;
            if (b0 == 127) return true;
            if (b0 == 0) return true;
        }

        // IPv6 Unique Local Address (fc00::/7)
        if (addr instanceof Inet6Address) {
            int firstByte = raw[0] & 0xFF;
            if ((firstByte & 0xFE) == 0xFC) {
                return true;
            }
        }

        return false;
    }
}
