package com.hyrrapp.common.communication;

import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Enterprise service endpoint resolver supporting anti-SSRF validation,
 * canonical service alias resolution, platform-native DNS, environment-configured overrides,
 * and local development fallback (Module 06).
 */
@Slf4j
@Component
public class InternalServiceEndpointResolver {

    private static final Pattern SAFE_SERVICE_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");

    private static final Set<String> ALLOWED_CANONICAL_SERVICES = Set.of(
            "auth", "identity", "company", "jobs", "billing", "notification", "monolith", "gateway", "user", "profile"
    );

    private static final Map<String, String> SERVICE_ALIAS_MAP = Map.ofEntries(
            Map.entry("hirrapp-billing", "billing"),
            Map.entry("hyrrapp-billing", "billing"),
            Map.entry("hirrapp-notification", "notification"),
            Map.entry("hyrrapp-notification", "notification"),
            Map.entry("hirrapp-auth", "auth"),
            Map.entry("hyrrapp-auth", "auth"),
            Map.entry("hirrapp-identity", "identity"),
            Map.entry("hyrrapp-identity", "identity"),
            Map.entry("hirrapp-identity-service", "identity"),
            Map.entry("hyrrapp-identity-service", "identity"),
            Map.entry("hirrapp-profile", "profile"),
            Map.entry("hyrrapp-profile", "profile"),
            Map.entry("hirrapp-profile-service", "profile"),
            Map.entry("hyrrapp-profile-service", "profile"),
            Map.entry("hirrapp-company", "company"),
            Map.entry("hyrrapp-company", "company"),
            Map.entry("hirrapp-jobs", "jobs"),
            Map.entry("hyrrapp-jobs", "jobs"),
            Map.entry("hirrapp-monolith", "monolith"),
            Map.entry("hyrrapp-monolith", "monolith"),
            Map.entry("hirrapp-gateway", "gateway"),
            Map.entry("hyrrapp-gateway", "gateway")
    );

    private final InternalServiceProperties properties;
    private final Environment environment;
    private final InternalCommunicationMetrics metrics;

    public InternalServiceEndpointResolver(InternalServiceProperties properties, Environment environment) {
        this(properties, environment, null);
    }

    @Autowired
    public InternalServiceEndpointResolver(
            InternalServiceProperties properties,
            Environment environment,
            @Autowired(required = false) InternalCommunicationMetrics metrics) {
        this.properties = properties;
        this.environment = environment;
        this.metrics = metrics;
    }

    /**
     * Resolves the canonical base URL for the target service name with anti-SSRF protections.
     *
     * @param serviceName target service identifier (e.g. "auth", "company", "jobs", "billing", "notification")
     * @return canonical base URL string without trailing slash
     */
    public String resolveEndpoint(String serviceName) {
        if (!StringUtils.hasText(serviceName)) {
            recordFailure("empty");
            throw new IllegalArgumentException("Target service name cannot be blank");
        }

        String raw = serviceName.trim();

        // 1. Anti-SSRF validation: Reject control characters, path traversal, colons, slashes
        if (!SAFE_SERVICE_NAME.matcher(raw).matches()) {
            recordFailure(raw);
            throw new IllegalArgumentException("Invalid internal service name (anti-SSRF violation): " + raw);
        }

        String lower = raw.toLowerCase();
        String canonicalName = SERVICE_ALIAS_MAP.getOrDefault(lower, lower);

        // 2. Allowed canonical service whitelist validation
        if (!ALLOWED_CANONICAL_SERVICES.contains(canonicalName)) {
            // Also allow if explicitly configured in properties
            if (properties.getEndpoints() == null || (!properties.getEndpoints().containsKey(lower) && !properties.getEndpoints().containsKey(canonicalName))) {
                recordFailure(canonicalName);
                throw new IllegalArgumentException("Unknown or unapproved internal service identifier: " + raw);
            }
        }

        // 3. Check explicit configuration
        if (properties.getEndpoints() != null) {
            InternalServiceProperties.ServiceEndpointConfig config = properties.getEndpoints().get(canonicalName);
            if (config == null) {
                config = properties.getEndpoints().get(lower);
            }
            if (config != null && StringUtils.hasText(config.getBaseUrl())) {
                String url = sanitizeUrl(config.getBaseUrl());
                log.debug("Resolved service '{}' via explicit configuration: {}", canonicalName, url);
                return url;
            }
        }

        // 4. Check active profile for platform DNS
        List<String> activeProfiles = environment != null ? Arrays.asList(environment.getActiveProfiles()) : List.of();
        if (activeProfiles.contains("prod") || activeProfiles.contains("staging") || activeProfiles.contains("docker")) {
            String platformDnsUrl = "http://hirrapp-" + canonicalName + ":8080";
            log.debug("Resolved service '{}' via platform DNS: {}", canonicalName, platformDnsUrl);
            return platformDnsUrl;
        }

        // 5. Local development / test fallback
        String localPort = environment != null ? environment.getProperty("server.port", "8080") : "8080";
        String localUrl = "http://localhost:" + localPort;
        log.debug("Resolved service '{}' via local development fallback: {}", canonicalName, localUrl);
        return localUrl;
    }

    private void recordFailure(String target) {
        if (metrics != null) {
            metrics.recordResolutionFailure(target);
        }
    }

    private String sanitizeUrl(String url) {
        String trimmed = url.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
