package com.hyrrapp.modules.auth.security;

import com.hyrrapp.common.api.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public CustomAccessDeniedHandler() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        log.warn("Access denied on URI: {} - Error: {}", request.getRequestURI(), accessDeniedException.getMessage());

        String acceptHeader = request.getHeader("Accept");
        String uri = request.getRequestURI();
        if (acceptHeader != null && acceptHeader.contains("text/html") && !uri.startsWith("/api")) {
            if (uri.startsWith("/403") || uri.startsWith("/auth/login") || uri.startsWith("/error")) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            response.sendRedirect("/403");
            return;
        }

        ErrorResponse errorResponse = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                com.hyrrapp.common.exception.ErrorCode.ACCESS_DENIED,
                "Access denied: You do not have permission to access this resource",
                request.getRequestURI()
        );

        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
    }
}
