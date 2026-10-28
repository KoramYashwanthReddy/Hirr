package com.hyrrapp.common.versioning;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Centralized registry tracking all API endpoints, version definitions, deprecation schedules,
 * and invocation counts for API governance (Module 52).
 */
@Slf4j
@Component
public class ApiDeprecationRegistry implements ApplicationListener<ContextRefreshedEvent> {

    private final Map<String, ApiEndpointMetadata> endpointRegistry = new ConcurrentHashMap<>();
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public ApiDeprecationRegistry() {
        seedLegacyRouteDeprecations();
    }

    private void seedLegacyRouteDeprecations() {
        // Legacy unversioned job APIs deprecated in favor of /api/v1/jobs
        registerEndpoint(ApiEndpointMetadata.builder()
                .method("GET")
                .path("/api/jobs")
                .version("v0")
                .state(ApiLifecycleState.DEPRECATED)
                .since("2026-10-01")
                .sunset("Wed, 30 Jun 2027 00:00:00 GMT")
                .successor("/api/v1/jobs")
                .docUrl("https://hyrrapp.com/docs/api-governance/migration")
                .domain("jobs")
                .build());

        registerEndpoint(ApiEndpointMetadata.builder()
                .method("POST")
                .path("/api/jobs/{id}/apply")
                .version("v0")
                .state(ApiLifecycleState.DEPRECATED)
                .since("2026-10-01")
                .sunset("Wed, 30 Jun 2027 00:00:00 GMT")
                .successor("/api/v1/jobs/{id}/apply")
                .docUrl("https://hyrrapp.com/docs/api-governance/migration")
                .domain("applications")
                .build());

        // Example retired legacy endpoint returning HTTP 410 Gone for testing & retirement governance
        registerEndpoint(ApiEndpointMetadata.builder()
                .method("GET")
                .path("/api/v0/jobs")
                .version("v0")
                .state(ApiLifecycleState.RETIRED)
                .since("2025-01-01")
                .sunset("Wed, 01 Jan 2026 00:00:00 GMT")
                .successor("/api/v1/jobs")
                .docUrl("https://hyrrapp.com/docs/api-governance/migration")
                .domain("jobs")
                .build());
    }

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        ApplicationContext context = event.getApplicationContext();
        try {
            Map<String, RequestMappingHandlerMapping> mappings = context.getBeansOfType(RequestMappingHandlerMapping.class);
            RequestMappingHandlerMapping mapping = mappings.getOrDefault(
                    "requestMappingHandlerMapping",
                    mappings.values().stream().findFirst().orElse(null)
            );
            if (mapping == null) {
                log.debug("No RequestMappingHandlerMapping found in ApplicationContext");
                return;
            }
            Map<RequestMappingInfo, HandlerMethod> handlerMethods = mapping.getHandlerMethods();

            handlerMethods.forEach((info, method) -> {
                ApiDeprecated methodDeprecated = AnnotationUtils.findAnnotation(method.getMethod(), ApiDeprecated.class);
                ApiDeprecated classDeprecated = AnnotationUtils.findAnnotation(method.getBeanType(), ApiDeprecated.class);
                ApiVersion methodVersion = AnnotationUtils.findAnnotation(method.getMethod(), ApiVersion.class);
                ApiVersion classVersion = AnnotationUtils.findAnnotation(method.getBeanType(), ApiVersion.class);

                ApiDeprecated effectiveDeprecated = methodDeprecated != null ? methodDeprecated : classDeprecated;
                ApiVersion effectiveVersion = methodVersion != null ? methodVersion : classVersion;

                if (effectiveDeprecated != null || effectiveVersion != null) {
                    Set<String> patterns = info.getPatternValues();
                    Set<RequestMethod> methods = info.getMethodsCondition().getMethods();

                    List<String> httpMethods = methods.isEmpty() 
                            ? List.of("GET", "POST", "PUT", "DELETE", "PATCH") 
                            : methods.stream().map(Enum::name).toList();

                    for (String pattern : patterns) {
                        for (String httpMethod : httpMethods) {
                            String key = httpMethod + ":" + pattern;
                            if (!endpointRegistry.containsKey(key)) {
                                ApiLifecycleState state = ApiLifecycleState.ACTIVE;
                                if (effectiveDeprecated != null) {
                                    state = ApiLifecycleState.DEPRECATED;
                                } else if (effectiveVersion != null) {
                                    state = effectiveVersion.state();
                                    if (effectiveVersion.deprecated()) {
                                        state = ApiLifecycleState.DEPRECATED;
                                    }
                                }

                                String since = effectiveDeprecated != null ? effectiveDeprecated.since() 
                                        : (effectiveVersion != null ? effectiveVersion.since() : "");
                                String sunset = effectiveDeprecated != null ? effectiveDeprecated.sunset() 
                                        : (effectiveVersion != null ? effectiveVersion.sunset() : "");
                                String successor = effectiveDeprecated != null ? effectiveDeprecated.successor() 
                                        : (effectiveVersion != null ? effectiveVersion.successor() : "");
                                String docUrl = effectiveDeprecated != null ? effectiveDeprecated.docUrl() 
                                        : (effectiveVersion != null ? effectiveVersion.docUrl() : "https://hyrrapp.com/docs/api-governance/migration");
                                String version = effectiveVersion != null ? effectiveVersion.value() : "v1";

                                registerEndpoint(ApiEndpointMetadata.builder()
                                        .method(httpMethod)
                                        .path(pattern)
                                        .version(version)
                                        .state(state)
                                        .since(since)
                                        .sunset(sunset)
                                        .successor(successor)
                                        .docUrl(docUrl)
                                        .domain(method.getBeanType().getSimpleName())
                                        .build());
                            }
                        }
                    }
                }
            });
            log.info("ApiDeprecationRegistry initialized with {} governed endpoints", endpointRegistry.size());
        } catch (Exception ex) {
            log.warn("Could not scan RequestMappingHandlerMapping for API version annotations: {}", ex.getMessage());
        }
    }

    public void registerEndpoint(ApiEndpointMetadata metadata) {
        String key = metadata.getMethod().toUpperCase() + ":" + metadata.getPath();
        endpointRegistry.put(key, metadata);
    }

    public Optional<ApiEndpointMetadata> lookup(String method, String requestUri) {
        if (method == null || requestUri == null) {
            return Optional.empty();
        }
        String cleanMethod = method.toUpperCase();

        // 1. Exact match
        String exactKey = cleanMethod + ":" + requestUri;
        if (endpointRegistry.containsKey(exactKey)) {
            return Optional.of(endpointRegistry.get(exactKey));
        }

        // 2. AntPath pattern match
        for (Map.Entry<String, ApiEndpointMetadata> entry : endpointRegistry.entrySet()) {
            String[] parts = entry.getKey().split(":", 2);
            if (parts.length == 2 && parts[0].equalsIgnoreCase(cleanMethod)) {
                String pattern = parts[1];
                if (pathMatcher.match(pattern, requestUri)) {
                    return Optional.of(entry.getValue());
                }
            }
        }

        return Optional.empty();
    }

    public void recordInvocation(String method, String requestUri) {
        lookup(method, requestUri).ifPresent(ApiEndpointMetadata::incrementInvocations);
    }

    public List<ApiEndpointMetadata> getAllEndpoints() {
        return new ArrayList<>(endpointRegistry.values());
    }

    public List<ApiEndpointMetadata> getDeprecatedEndpoints() {
        return endpointRegistry.values().stream()
                .filter(ApiEndpointMetadata::isDeprecated)
                .toList();
    }

    public boolean updateState(String method, String path, ApiLifecycleState newState) {
        String key = method.toUpperCase() + ":" + path;
        ApiEndpointMetadata meta = endpointRegistry.get(key);
        if (meta != null) {
            meta.setState(newState);
            return true;
        }
        return false;
    }
}
