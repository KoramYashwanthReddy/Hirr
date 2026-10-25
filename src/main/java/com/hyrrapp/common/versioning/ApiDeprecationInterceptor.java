package com.hyrrapp.common.versioning;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Optional;

/**
 * HTTP HandlerInterceptor enforcing RFC-8594 / draft-ietf-httpapi-deprecation-header metadata
 * (Deprecation, Sunset, Link) and blocking retired/disabled endpoints with HTTP 410 Gone.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApiDeprecationInterceptor implements HandlerInterceptor {

    private final ApiDeprecationRegistry registry;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String method = request.getMethod();
        String uri = request.getRequestURI();

        // 1. Check annotations if handler is a Spring HandlerMethod
        ApiDeprecated apiDeprecated = null;
        ApiVersion apiVersion = null;

        if (handler instanceof HandlerMethod handlerMethod) {
            apiDeprecated = AnnotationUtils.findAnnotation(handlerMethod.getMethod(), ApiDeprecated.class);
            if (apiDeprecated == null) {
                apiDeprecated = AnnotationUtils.findAnnotation(handlerMethod.getBeanType(), ApiDeprecated.class);
            }

            apiVersion = AnnotationUtils.findAnnotation(handlerMethod.getMethod(), ApiVersion.class);
            if (apiVersion == null) {
                apiVersion = AnnotationUtils.findAnnotation(handlerMethod.getBeanType(), ApiVersion.class);
            }
        }

        // 2. Query centralized registry for metadata
        Optional<ApiEndpointMetadata> metaOpt = registry.lookup(method, uri);

        ApiLifecycleState state = ApiLifecycleState.ACTIVE;
        String sunset = "";
        String successor = "";
        String docUrl = "https://hyrrapp.com/docs/api-governance/migration";

        if (metaOpt.isPresent()) {
            ApiEndpointMetadata meta = metaOpt.get();
            state = meta.getState();
            sunset = meta.getSunset() != null ? meta.getSunset() : "";
            successor = meta.getSuccessor() != null ? meta.getSuccessor() : "";
            docUrl = meta.getDocUrl() != null ? meta.getDocUrl() : docUrl;
        } else if (apiDeprecated != null) {
            state = ApiLifecycleState.DEPRECATED;
            sunset = apiDeprecated.sunset();
            successor = apiDeprecated.successor();
            docUrl = apiDeprecated.docUrl().isBlank() ? docUrl : apiDeprecated.docUrl();
        } else if (apiVersion != null) {
            state = apiVersion.state();
            if (apiVersion.deprecated()) {
                state = ApiLifecycleState.DEPRECATED;
            }
            sunset = apiVersion.sunset();
            successor = apiVersion.successor();
            docUrl = apiVersion.docUrl().isBlank() ? docUrl : apiVersion.docUrl();
        }

        // 3. Handle RETIRED or EMERGENCY_DISABLED endpoints -> HTTP 410 Gone / 403 Forbidden
        if (state == ApiLifecycleState.RETIRED || state == ApiLifecycleState.EMERGENCY_DISABLED) {
            int statusCode = (state == ApiLifecycleState.EMERGENCY_DISABLED) 
                    ? HttpStatus.FORBIDDEN.value() 
                    : HttpStatus.GONE.value();
            String errorCode = (state == ApiLifecycleState.EMERGENCY_DISABLED) 
                    ? "API_EMERGENCY_DISABLED" 
                    : "API_RETIRED";
            String errorMsg = (state == ApiLifecycleState.EMERGENCY_DISABLED)
                    ? "This endpoint has been emergency-disabled for security governance."
                    : "This API version/endpoint has been permanently retired. Please migrate to: " + (successor.isBlank() ? "supported v1/v2 APIs" : successor);

            writeRetiredErrorResponse(response, statusCode, errorCode, errorMsg, uri, successor, docUrl);
            return false;
        }

        // 4. Handle DEPRECATED or SUNSET_SCHEDULED endpoints -> Inject RFC-8594 headers
        if (state == ApiLifecycleState.DEPRECATED || state == ApiLifecycleState.SUNSET_SCHEDULED) {
            registry.recordInvocation(method, uri);

            // Injects HTTP Deprecation header
            response.setHeader("Deprecation", "true");

            if (!sunset.isBlank()) {
                response.setHeader("Sunset", sunset);
            }

            StringBuilder linkBuilder = new StringBuilder();
            if (!docUrl.isBlank()) {
                linkBuilder.append("<").append(docUrl).append(">; rel=\"deprecation\"; type=\"text/html\"");
            }
            if (!successor.isBlank()) {
                if (!linkBuilder.isEmpty()) {
                    linkBuilder.append(", ");
                }
                linkBuilder.append("<").append(successor).append(">; rel=\"successor-version\"");
            }

            if (!linkBuilder.isEmpty()) {
                response.setHeader("Link", linkBuilder.toString());
            }

            log.debug("Injected RFC-8594 deprecation metadata for {} {}", method, uri);
        }

        return true;
    }

    private void writeRetiredErrorResponse(HttpServletResponse response, int status, String code, 
                                          String message, String path, String successor, String docUrl) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader("Deprecation", "true");

        StringBuilder linkBuilder = new StringBuilder();
        if (!docUrl.isBlank()) {
            linkBuilder.append("<").append(docUrl).append(">; rel=\"deprecation\"; type=\"text/html\"");
        }
        if (!successor.isBlank()) {
            if (!linkBuilder.isEmpty()) {
                linkBuilder.append(", ");
            }
            linkBuilder.append("<").append(successor).append(">; rel=\"successor-version\"");
        }
        if (!linkBuilder.isEmpty()) {
            response.setHeader("Link", linkBuilder.toString());
        }

        ErrorResponse errorResponse = ErrorResponse.builder()
                .success(false)
                .status(status)
                .error(HttpStatus.valueOf(status).getReasonPhrase())
                .code(code)
                .message(message)
                .path(path)
                .build();

        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
        response.getWriter().flush();
    }
}
