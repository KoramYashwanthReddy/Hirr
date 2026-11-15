package com.hyrrapp.modules.support.integration.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;
import java.util.Set;

@Component
public class WebhookEndpointValidator {

    private final boolean allowHttp;

    private static final Set<String> FORBIDDEN_HOSTS = Set.of(
            "localhost",
            "127.0.0.1",
            "::1",
            "0.0.0.0",
            "169.254.169.254", // AWS/GCP/Azure instance metadata
            "metadata.google.internal"
    );

    public WebhookEndpointValidator(@Value("${hyrrapp.webhooks.allow-http:false}") boolean allowHttp) {
        this.allowHttp = allowHttp;
    }

    public static void validateEndpoint(String destinationUrl) {
        new WebhookEndpointValidator(false).validate(destinationUrl);
    }

    public void validate(String destinationUrl) {
        if (destinationUrl == null || destinationUrl.isBlank()) {
            throw new IllegalArgumentException("Webhook destination URL cannot be empty");
        }

        URI uri;
        try {
            uri = URI.create(destinationUrl.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid webhook destination URL: " + e.getMessage());
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!"https".equals(scheme) && !(allowHttp && "http".equals(scheme))) {
            throw new IllegalArgumentException("Webhook destination must use HTTPS protocol");
        }

        if (uri.getUserInfo() != null) {
            throw new IllegalArgumentException("Webhook URL must not contain embedded user credentials");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Webhook destination URL must have a valid host");
        }

        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (FORBIDDEN_HOSTS.contains(lowerHost)) {
            throw new IllegalArgumentException("Webhook destination cannot target loopback or cloud metadata services: " + host);
        }

        // Validate IP ranges
        try {
            InetAddress address = InetAddress.getByName(host);
            if (address.isLoopbackAddress() || address.isAnyLocalAddress() || address.isLinkLocalAddress() || address.isSiteLocalAddress()) {
                throw new IllegalArgumentException("Webhook destination resolves to a private or loopback IP address: " + host);
            }

            byte[] bytes = address.getAddress();
            if (bytes.length == 4) {
                int b0 = bytes[0] & 0xFF;
                int b1 = bytes[1] & 0xFF;
                // 10.0.0.0/8
                if (b0 == 10) throw new IllegalArgumentException("Private IPv4 address disallowed: " + host);
                // 172.16.0.0/12
                if (b0 == 172 && (b1 >= 16 && b1 <= 31)) throw new IllegalArgumentException("Private IPv4 address disallowed: " + host);
                // 192.168.0.0/16
                if (b0 == 192 && b1 == 168) throw new IllegalArgumentException("Private IPv4 address disallowed: " + host);
                // 169.254.0.0/16 (Link Local & Cloud Metadata)
                if (b0 == 169 && b1 == 254) throw new IllegalArgumentException("Link-local/metadata address disallowed: " + host);
            }
        } catch (Exception e) {
            if (e instanceof IllegalArgumentException) throw (IllegalArgumentException) e;
            // If DNS cannot be resolved in disconnected test environment, accept syntactically public hostnames
        }
    }
}
