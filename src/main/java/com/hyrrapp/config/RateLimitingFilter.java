package com.hyrrapp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitingFilter extends OncePerRequestFilter {

    private final RateLimiterProperties properties;
    private final ObjectMapper objectMapper;

    private final Map<String, TokenBucket> generalBuckets = new ConcurrentHashMap<>();
    private final Map<String, TokenBucket> authBuckets = new ConcurrentHashMap<>();

    private static class TokenBucket {
        final AtomicInteger count = new AtomicInteger(0);
        volatile long windowStartSecond = Instant.now().getEpochSecond();

        boolean tryConsume(int maxPerMinute) {
            long currentSecond = Instant.now().getEpochSecond();
            if (currentSecond - windowStartSecond >= 60) {
                synchronized (this) {
                    if (currentSecond - windowStartSecond >= 60) {
                        count.set(0);
                        windowStartSecond = currentSecond;
                    }
                }
            }
            return count.incrementAndGet() <= maxPerMinute;
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return path.endsWith(".html") || path.endsWith(".css") || path.endsWith(".js")
                || path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".svg")
                || path.endsWith(".ico") || path.endsWith(".woff") || path.endsWith(".woff2")
                || path.startsWith("/assets/") || path.startsWith("/css/") || path.startsWith("/js/")
                || path.equals("/") || path.contains("dashboard") || path.contains("login");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (!properties.isEnabled()) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String clientIp = getClientIp(request);

        boolean isAuthPath = path.startsWith("/api/auth/login") || path.startsWith("/api/auth/register");
        int maxAllowed = isAuthPath ? properties.getAuthRequestsPerMinute() : properties.getRequestsPerMinute();

        Map<String, TokenBucket> bucketMap = isAuthPath ? authBuckets : generalBuckets;
        TokenBucket bucket = bucketMap.computeIfAbsent(clientIp, k -> new TokenBucket());

        if (!bucket.tryConsume(maxAllowed)) {
            log.warn("Rate limit exceeded for IP: {} on path: {}", clientIp, path);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", "60");

            Map<String, Object> errorBody = Map.of(
                    "success", false,
                    "message", "Rate limit exceeded. Please try again in 60 seconds.",
                    "status", 429,
                    "timestamp", Instant.now().toString()
            );

            objectMapper.writeValue(response.getWriter(), errorBody);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
