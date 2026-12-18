package com.hyrrapp.identity.controller;

import com.hyrrapp.common.communication.InternalRestClientFactory;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/**
 * Identity-service route compatibility for social login and trusted devices.
 * During the gated transition the core service remains the sole owner and writer
 * for OAuth links, device trust, and their cookies.
 */
@Controller
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "hyrrapp.identity", name = "native-auth-persistence-enabled", havingValue = "false", matchIfMissing = true)
public class CoreAuthCompatibilityController {

    private static final Set<String> FORWARDED_REQUEST_HEADERS = Set.of(
            HttpHeaders.AUTHORIZATION, HttpHeaders.COOKIE, HttpHeaders.USER_AGENT,
            HttpHeaders.ACCEPT, HttpHeaders.CONTENT_TYPE, "X-XSRF-TOKEN", "X-CSRF-TOKEN",
            "X-Correlation-ID", "traceparent");
    private static final Set<String> FORWARDED_RESPONSE_HEADERS = Set.of(
            HttpHeaders.CONTENT_TYPE, HttpHeaders.SET_COOKIE, HttpHeaders.LOCATION,
            HttpHeaders.CACHE_CONTROL, HttpHeaders.PRAGMA, HttpHeaders.EXPIRES,
            HttpHeaders.VARY, HttpHeaders.RETRY_AFTER, "X-Correlation-ID");

    private final InternalRestClientFactory clientFactory;

    @RequestMapping(value = {"/api/auth/oauth/**", "/api/auth/device-info", "/api/auth/device-trust/**",
            "/api/auth/trusted-devices", "/api/auth/trusted-devices/**"},
            method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.DELETE})
    public ResponseEntity<byte[]> forwardAuthCompatibilityRequest(HttpServletRequest incoming) throws IOException {
        String contextPath = incoming.getContextPath() == null ? "" : incoming.getContextPath();
        String path = incoming.getRequestURI().substring(contextPath.length());
        String query = incoming.getQueryString();
        URI target = URI.create(path + (query == null || query.isBlank() ? "" : "?" + query));
        byte[] body = StreamUtils.copyToByteArray(incoming.getInputStream());
        HttpMethod method = HttpMethod.valueOf(incoming.getMethod());

        RestClient.RequestBodySpec request = clientFactory.createClient("monolith")
                .method(method)
                .uri(target)
                .headers(headers -> copyRequestHeaders(incoming, headers));
        if (body.length > 0) request.body(body);

        return request.exchange((outgoing, upstream) -> {
            HttpHeaders headers = new HttpHeaders();
            FORWARDED_RESPONSE_HEADERS.forEach(name -> {
                List<String> values = upstream.getHeaders().get(name);
                if (values != null) headers.put(name, values);
            });
            return ResponseEntity.status(upstream.getStatusCode())
                    .headers(headers)
                    .body(upstream.getBody().readAllBytes());
        });
    }

    private void copyRequestHeaders(HttpServletRequest incoming, HttpHeaders outgoing) {
        FORWARDED_REQUEST_HEADERS.forEach(name -> {
            String value = incoming.getHeader(name);
            if (value != null) outgoing.set(name, value);
        });
    }
}
