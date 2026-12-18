package com.hyrrapp.identity.security;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.identity.dto.AuthResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.time.Duration;

/** Keeps rotating refresh credentials out of JavaScript-readable response bodies. */
@ControllerAdvice
public class IdentityRefreshTokenCookieAdvice implements ResponseBodyAdvice<Object> {

    private static final String COOKIE_NAME = "HYRR_REFRESH_TOKEN";
    private static final String COOKIE_PATH = "/api";

    @Value("${hyrrapp.auth.refresh-cookie-secure:true}")
    private boolean secureCookie;

    @Value("${hyrrapp.jwt.refresh-expiration-ms:604800000}")
    private long refreshTokenExpirationMs;

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(
            Object body,
            MethodParameter returnType,
            MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType,
            ServerHttpRequest request,
            ServerHttpResponse response) {
        AuthResponse authResponse = extractAuthResponse(body);
        String path = request.getURI().getPath();

        if (authResponse != null) {
            markSensitiveResponse(response);
            if (authResponse.getRefreshToken() != null) {
                response.getHeaders().add(HttpHeaders.SET_COOKIE, buildCookie(authResponse.getRefreshToken()).toString());
                // The browser may use the cookie, but JavaScript must never receive or persist its value.
                authResponse.setRefreshToken(null);
            }
        } else if (path.endsWith("/logout")) {
            response.getHeaders().add(HttpHeaders.SET_COOKIE, expiredCookie().toString());
            markSensitiveResponse(response);
        } else if (isRejectedRefreshResponse(path, response)) {
            response.getHeaders().add(HttpHeaders.SET_COOKIE, expiredCookie().toString());
            markSensitiveResponse(response);
        }
        return body;
    }

    private AuthResponse extractAuthResponse(Object body) {
        if (body instanceof ApiResponse<?> apiResponse && apiResponse.getData() instanceof AuthResponse authResponse) {
            return authResponse;
        }
        return body instanceof AuthResponse authResponse ? authResponse : null;
    }

    private ResponseCookie buildCookie(String token) {
        return ResponseCookie.from(COOKIE_NAME, token)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(Duration.ofMillis(refreshTokenExpirationMs))
                .build();
    }

    private ResponseCookie expiredCookie() {
        return ResponseCookie.from(COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(Duration.ZERO)
                .build();
    }

    private boolean isRejectedRefreshResponse(String path, ServerHttpResponse response) {
        boolean refreshEndpoint = "/api/auth/refresh".equals(path)
                || "/api/v1/identity/refresh".equals(path);
        if (!refreshEndpoint || !(response instanceof ServletServerHttpResponse servletResponse)) {
            return false;
        }
        return servletResponse.getServletResponse().getStatus() == HttpStatus.UNAUTHORIZED.value();
    }

    private void markSensitiveResponse(ServerHttpResponse response) {
        response.getHeaders().setCacheControl("no-store");
        response.getHeaders().setPragma("no-cache");
    }
}
