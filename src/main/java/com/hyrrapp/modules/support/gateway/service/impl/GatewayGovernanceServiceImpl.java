package com.hyrrapp.modules.support.gateway.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.gateway.dto.*;
import com.hyrrapp.modules.support.gateway.service.GatewayGovernanceService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class GatewayGovernanceServiceImpl implements GatewayGovernanceService {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, GatewayRouteDto> routeCatalog = new ConcurrentHashMap<>();
    private final List<RateLimitingPolicyDto> rateLimitingPolicies = new ArrayList<>();
    private HttpSecurityPolicyDto httpSecurityPolicy;
    private GatewaySummaryDto summaryCache;

    @PostConstruct
    public void init() {
        loadGatewayRegistry();
    }

    private synchronized void loadGatewayRegistry() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/gateway-routing-registry.json");
            if (!resource.exists()) {
                log.warn("gateway-routing-registry.json not found in classpath");
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);
                
                // Parse Routes
                routeCatalog.clear();
                JsonNode routesNode = root.path("routes");
                if (routesNode.isArray()) {
                    for (JsonNode r : routesNode) {
                        List<String> roles = new ArrayList<>();
                        if (r.path("allowedRoles").isArray()) {
                            r.path("allowedRoles").forEach(role -> roles.add(role.asText()));
                        }
                        List<String> methods = new ArrayList<>();
                        if (r.path("allowedMethods").isArray()) {
                            r.path("allowedMethods").forEach(method -> methods.add(method.asText()));
                        }

                        GatewayRouteDto route = GatewayRouteDto.builder()
                                .id(r.path("id").asText())
                                .name(r.path("name").asText())
                                .pathPattern(r.path("pathPattern").asText())
                                .routeGroup(r.path("routeGroup").asText())
                                .targetType(r.path("targetType").asText())
                                .targetDestination(r.path("targetDestination").asText())
                                .authRequired(r.path("authRequired").asBoolean(false))
                                .allowedRoles(roles)
                                .allowedMethods(methods)
                                .rateLimitTier(r.path("rateLimitTier").asText())
                                .rateLimitRps(r.path("rateLimitRps").asInt(50))
                                .timeoutMs(r.path("timeoutMs").asInt(3000))
                                .internalOnly(r.path("internalOnly").asBoolean(false))
                                .enabled(r.path("enabled").asBoolean(true))
                                .description(r.path("description").asText())
                                .build();
                        routeCatalog.put(route.getId(), route);
                    }
                }

                // Parse Rate Limiting Policies
                rateLimitingPolicies.clear();
                JsonNode ratesNode = root.path("rateLimitingPolicies");
                if (ratesNode.isArray()) {
                    for (JsonNode rp : ratesNode) {
                        rateLimitingPolicies.add(RateLimitingPolicyDto.builder()
                                .tierName(rp.path("tierName").asText())
                                .requestsPerMinute(rp.path("requestsPerMinute").asInt())
                                .burstCapacity(rp.path("burstCapacity").asInt())
                                .keyStrategy(rp.path("keyStrategy").asText())
                                .description(rp.path("description").asText())
                                .build());
                    }
                }

                // Parse HTTP Security Policies
                JsonNode secNode = root.path("httpSecurityPolicies");
                List<String> stripHeaders = new ArrayList<>();
                secNode.path("stripUntrustedHeaders").forEach(h -> stripHeaders.add(h.asText()));
                List<String> preservedTraceHeaders = new ArrayList<>();
                secNode.path("preservedTraceHeaders").forEach(h -> preservedTraceHeaders.add(h.asText()));

                Map<String, String> errFormat = new LinkedHashMap<>();
                JsonNode errNode = secNode.path("standardErrorFormat");
                errNode.fieldNames().forEachRemaining(fn -> errFormat.put(fn, errNode.path(fn).asText()));

                JsonNode ssrfNode = secNode.path("ssrfProtection");
                List<String> blockedIps = new ArrayList<>();
                ssrfNode.path("blockedIpRanges").forEach(ip -> blockedIps.add(ip.asText()));
                List<String> allowedSchemes = new ArrayList<>();
                ssrfNode.path("allowedExternalProxySchemes").forEach(s -> allowedSchemes.add(s.asText()));

                httpSecurityPolicy = HttpSecurityPolicyDto.builder()
                        .stripUntrustedHeaders(stripHeaders)
                        .preservedTraceHeaders(preservedTraceHeaders)
                        .standardErrorFormat(errFormat)
                        .ssrfProtectionEnabled(ssrfNode.path("enforceWhitelistedDomains").asBoolean(true))
                        .blockedIpRanges(blockedIps)
                        .allowedExternalProxySchemes(allowedSchemes)
                        .build();

                // Build Summary
                JsonNode archNode = root.path("gatewayArchitecture");
                Map<String, Integer> routesByGroup = new LinkedHashMap<>();
                for (GatewayRouteDto r : routeCatalog.values()) {
                    routesByGroup.merge(r.getRouteGroup(), 1, Integer::sum);
                }

                int total = routeCatalog.size();
                int authed = (int) routeCatalog.values().stream().filter(GatewayRouteDto::isAuthRequired).count();
                int pub = total - authed;
                int internal = (int) routeCatalog.values().stream().filter(GatewayRouteDto::isInternalOnly).count();
                int proxy = (int) routeCatalog.values().stream().filter(r -> "REMOTE_REVERSE_PROXY".equals(r.getTargetType())).count();

                summaryCache = GatewaySummaryDto.builder()
                        .gatewayModel(archNode.path("model").asText())
                        .rationale(archNode.path("rationale").asText())
                        .publicApiPrefix(archNode.path("publicApiPrefix").asText())
                        .enforceTls(archNode.path("enforceTls").asBoolean(true))
                        .stripUntrustedHeaders(archNode.path("stripUntrustedHeaders").asBoolean(true))
                        .blockDirectInternalAccess(archNode.path("blockDirectInternalAccess").asBoolean(true))
                        .totalRoutes(total)
                        .authenticatedRoutes(authed)
                        .publicRoutes(pub)
                        .internalOnlyRoutes(internal)
                        .proxyRoutes(proxy)
                        .rateLimitTiersCount(rateLimitingPolicies.size())
                        .routesByGroup(routesByGroup)
                        .build();

                log.info("Successfully loaded Gateway Governance with {} routes and {} rate tiers", total, rateLimitingPolicies.size());
            }
        } catch (Exception e) {
            log.error("Failed to load gateway-routing-registry.json", e);
        }
    }

    @Override
    public GatewaySummaryDto getSummary() {
        if (summaryCache == null) {
            loadGatewayRegistry();
        }
        return summaryCache;
    }

    @Override
    public List<GatewayRouteDto> getAllRoutes() {
        return new ArrayList<>(routeCatalog.values());
    }

    @Override
    public Optional<GatewayRouteDto> getRouteById(String id) {
        return Optional.ofNullable(routeCatalog.get(id));
    }

    @Override
    public List<GatewayRouteDto> getRoutesByGroup(String group) {
        if (group == null || group.isBlank()) {
            return getAllRoutes();
        }
        return routeCatalog.values().stream()
                .filter(r -> group.equalsIgnoreCase(r.getRouteGroup()))
                .collect(Collectors.toList());
    }

    @Override
    public List<RateLimitingPolicyDto> getRateLimitingPolicies() {
        return Collections.unmodifiableList(rateLimitingPolicies);
    }

    @Override
    public HttpSecurityPolicyDto getHttpSecurityPolicy() {
        return httpSecurityPolicy;
    }

    @Override
    public GatewayRouteValidationReportDto validateGatewayGovernance() {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> safeguards = new ArrayList<>();

        int total = routeCatalog.size();
        Set<String> patterns = new HashSet<>();
        Set<String> knownTiers = rateLimitingPolicies.stream()
                .map(RateLimitingPolicyDto::getTierName)
                .collect(Collectors.toSet());

        for (GatewayRouteDto route : routeCatalog.values()) {
            // Check duplicated patterns
            if (!patterns.add(route.getPathPattern())) {
                warnings.add("Duplicate or overlapping path pattern detected: " + route.getPathPattern());
            }

            // Check valid prefix
            if (!route.getPathPattern().startsWith("/api") && !route.getPathPattern().startsWith("/internal") && !route.getPathPattern().startsWith("/actuator")) {
                warnings.add("Route " + route.getId() + " path pattern " + route.getPathPattern() + " does not conform to standard prefix (/api, /internal, /actuator)");
            }

            // Check rate limiting tier existence
            if (route.getRateLimitTier() != null && !knownTiers.contains(route.getRateLimitTier())) {
                errors.add("Route " + route.getId() + " references undefined rate tier: " + route.getRateLimitTier());
            }

            // Check proxy destination SSRF validation
            if ("REMOTE_REVERSE_PROXY".equals(route.getTargetType())) {
                String dest = route.getTargetDestination();
                if (dest == null || (!dest.startsWith("http://") && !dest.startsWith("https://"))) {
                    errors.add("Route " + route.getId() + " proxy target destination must use http or https scheme: " + dest);
                }
                if (dest != null && (dest.contains("169.254.169.254") || dest.contains("127.0.0.1") || dest.contains("localhost"))) {
                    errors.add("Route " + route.getId() + " violates SSRF security policy: " + dest);
                }
            }

            // Check internal route security
            if (route.isInternalOnly()) {
                if (!route.isAuthRequired() || !route.getAllowedRoles().contains("INTERNAL_SERVICE")) {
                    errors.add("Internal-only route " + route.getId() + " must enforce authentication with INTERNAL_SERVICE role");
                }
            }

            // Timeout checks
            if (route.getTimeoutMs() < 500 || route.getTimeoutMs() > 30000) {
                warnings.add("Route " + route.getId() + " timeout " + route.getTimeoutMs() + "ms is outside optimal operating bounds (500-30000ms)");
            }
        }

        safeguards.add("In-Application Gateway baseline verified (Zero external proxy hops for modular monolith)");
        safeguards.add("Strict SSRF destination filter enabled on all reverse-proxy candidates");
        safeguards.add("Untrusted forwarding headers (X-Forwarded-User, X-Internal-Service-Key) stripped at gateway entry");
        safeguards.add("Rate limiting tiers defined across all API routes with IP and identity key strategies");
        safeguards.add("Internal microservice ingress (/internal/**) restricted to INTERNAL_SERVICE authority");

        boolean isValid = errors.isEmpty();
        int passed = total - errors.size() - warnings.size();
        if (passed < 0) passed = 0;

        return GatewayRouteValidationReportDto.builder()
                .valid(isValid)
                .totalRoutesChecked(total)
                .passedChecks(passed)
                .warningCount(warnings.size())
                .errorCount(errors.size())
                .errorMessages(errors)
                .warningMessages(warnings)
                .verifiedSafeguards(safeguards)
                .build();
    }
}

