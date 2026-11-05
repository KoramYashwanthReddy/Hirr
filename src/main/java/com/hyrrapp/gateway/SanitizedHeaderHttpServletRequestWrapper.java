package com.hyrrapp.gateway;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.util.*;

/**
 * HttpServletRequestWrapper that strips untrusted external headers
 * (internal service credentials, forged caller service identity, unverified tenant IDs)
 * and sanitizes header values against control character injection.
 */
public class SanitizedHeaderHttpServletRequestWrapper extends HttpServletRequestWrapper {

    public static final Set<String> UNTRUSTED_EXTERNAL_HEADERS = Set.of(
            "x-internal-service-key",
            "x-internal-key",
            "x-caller-service",
            "x-tenant-id",
            "x-company-id",
            "x-company-roles",
            "x-company-role",
            "x-tenant-roles",
            "x-tenant-role",
            "x-organization-id",
            "x-user-id",
            "x-user-roles",
            "x-user-role",
            "x-user-email",
            "x-caller-identity",
            "x-caller-tenant",
            "x-authenticated-user",
            "x-auth-user",
            "x-auth-subject",
            "x-authenticated-role",
            "x-authenticated-roles",
            "x-forwarded-user",
            "x-workspace-id",
            "x-gateway-route",
            "x-gateway-authenticated"
    );

    public static boolean isUntrustedHeader(String name) {
        if (name == null) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return UNTRUSTED_EXTERNAL_HEADERS.contains(lower)
                || lower.startsWith("x-internal-")
                || lower.startsWith("x-gateway-")
                || lower.startsWith("x-hyrr-");
    }

    public SanitizedHeaderHttpServletRequestWrapper(HttpServletRequest request) {
        super(request);
    }

    @Override
    public String getHeader(String name) {
        if (isUntrustedHeader(name)) {
            return null;
        }
        String value = super.getHeader(name);
        return sanitizeHeaderValue(value);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
        if (isUntrustedHeader(name)) {
            return Collections.emptyEnumeration();
        }
        Enumeration<String> raw = super.getHeaders(name);
        if (raw == null) {
            return Collections.emptyEnumeration();
        }
        List<String> sanitized = new ArrayList<>();
        while (raw.hasMoreElements()) {
            sanitized.add(sanitizeHeaderValue(raw.nextElement()));
        }
        return Collections.enumeration(sanitized);
    }

    @Override
    public Enumeration<String> getHeaderNames() {
        Enumeration<String> rawNames = super.getHeaderNames();
        if (rawNames == null) {
            return Collections.emptyEnumeration();
        }
        List<String> names = new ArrayList<>();
        while (rawNames.hasMoreElements()) {
            String name = rawNames.nextElement();
            if (!isUntrustedHeader(name)) {
                names.add(name);
            }
        }
        return Collections.enumeration(names);
    }

    private String sanitizeHeaderValue(String value) {
        if (value == null) {
            return null;
        }
        // Strip CR and LF characters to prevent HTTP response splitting / header injection
        return value.replace("\r", "").replace("\n", "");
    }
}
