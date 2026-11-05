package com.hyrrapp.common.observability.metrics;

import java.util.regex.Pattern;

/**
 * Normalizes HTTP request URIs to route templates to guarantee strict low cardinality for metrics (Module 12).
 * Prevents user-controlled inputs or resource IDs from generating unbounded metric series.
 */
public final class UriTemplateNormalizer {

    private static final Pattern NUMERIC_ID_PATTERN = Pattern.compile("/\\d+(?=/|$)");
    private static final Pattern UUID_PATTERN = Pattern.compile("/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}(?=/|$)");
    private static final Pattern STATIC_ASSET_PATTERN = Pattern.compile("^/(static|assets|css|js|images|favicon\\.ico).*");

    private UriTemplateNormalizer() {
        // utility class
    }

    /**
     * Normalizes a request URI into a template suitable for metric tags.
     */
    public static String normalizeUri(String uri) {
        if (uri == null || uri.isBlank()) {
            return "root";
        }

        // 1. Strip query string if present
        int queryIndex = uri.indexOf('?');
        String path = queryIndex >= 0 ? uri.substring(0, queryIndex) : uri;

        // 2. Classify static assets to single bucket to minimize series
        if (STATIC_ASSET_PATTERN.matcher(path).matches()) {
            return "/static/**";
        }

        // 3. Normalize UUIDs before numeric IDs
        path = UUID_PATTERN.matcher(path).replaceAll("/{uuid}");

        // 4. Normalize numeric identifiers
        path = NUMERIC_ID_PATTERN.matcher(path).replaceAll("/{id}");

        return path;
    }
}
