package com.hyrrapp.gateway;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry holding authoritative route configurations for HirrApp API Gateway.
 * Supports path matching, destination resolution (local in-process vs. remote microservice),
 * authentication rules, and rate limit tiers.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GatewayRouteRegistry {

    private final GatewayProperties properties;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final Map<String, GatewayRouteDefinition> routeMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        registerDefaultRoutes();
        // Overlay any user/environment custom routes from properties
        if (properties.getRoutes() != null && !properties.getRoutes().isEmpty()) {
            properties.getRoutes().forEach(this::registerRoute);
        }
        log.info("Initialized GatewayRouteRegistry with {} registered routes", routeMap.size());
    }

    public void registerRoute(String id, GatewayRouteDefinition route) {
        route.setId(id);
        routeMap.put(id, route);
    }

    public Optional<GatewayRouteDefinition> findRoute(String id) {
        return Optional.ofNullable(routeMap.get(id));
    }

    public List<GatewayRouteDefinition> getAllRoutes() {
        return new ArrayList<>(routeMap.values());
    }

    public Optional<GatewayRouteDefinition> matchRoute(String path) {
        if (path == null) {
            return Optional.empty();
        }
        Comparator<String> patternComparator = pathMatcher.getPatternComparator(path);
        return routeMap.values().stream()
                .filter(route -> route.isEnabled() && pathMatcher.match(route.getPathPattern(), path))
                .min((r1, r2) -> patternComparator.compare(r1.getPathPattern(), r2.getPathPattern()));
    }

    private void registerDefaultRoutes() {
        addDefault("auth", "/api/auth/**", "local", false, List.of(), "auth");
        addDefault("users", "/api/users/**", "local", true, List.of(), "api");
        addDefault("profile", "/api/profile/**", "local", false, List.of(), "api");
        addDefault("profile-v1", "/api/v1/profile/**", "local", false, List.of(), "api");
        addDefault("company", "/api/company/**", "local", true, List.of(), "api");
        addDefault("company-verification", "/api/company-verification/**", "local", true, List.of(), "verif_submit");
        addDefault("verification-v1", "/api/v1/verification/**", "local", true, List.of(), "verif_submit");
        addDefault("jobs", "/api/jobs/**", "local", false, List.of(), "api");
        addDefault("jobs-v1", "/api/v1/jobs/**", "local", false, List.of(), "api");
        addDefault("jobs-v1-save", "/api/v1/jobs/*/save", "local", true, List.of(), "api");
        addDefault("jobs-v1-dismiss", "/api/v1/jobs/*/dismiss", "local", true, List.of(), "api");
        addDefault("jobs-v1-saved", "/api/v1/jobs/saved", "local", true, List.of(), "api");
        addDefault("jobs-v1-match", "/api/v1/jobs/*/match", "local", true, List.of(), "api");
        addDefault("jobs-v1-skills-gap", "/api/v1/jobs/*/skills-gap", "local", true, List.of(), "api");
        addDefault("applications", "/api/applications/**", "local", true, List.of(), "api");
        addDefault("applications-v1", "/api/v1/applications/**", "local", true, List.of(), "api");
        addDefault("interviews", "/api/interviews/**", "local", true, List.of(), "api");
        addDefault("recommendations-v1", "/api/v1/recommendations/**", "local", true, List.of(), "premium_insights");
        addDefault("recommendations-legacy", "/api/recommendations/**", "local", true, List.of(), "premium_insights");
        addDefault("billing", "/api/billing/**", "local", true, List.of(), "api");
        addDefault("billing-canonical-plans-legacy", "/api/billing/plans/**", "local", false, List.of(), "api", 3000);
        addDefault("billing-webhooks-legacy-singular", "/api/billing/webhook/**", "local", false, List.of(), "webhook_ingress", 5000);
        addDefault("subscription", "/api/subscription/**", "local", true, List.of(), "subscription_lifecycle");
        // Canonical Billing & Subscription Routes (Module 11)
        addDefault("billing-v1-plans", "/api/v1/plans/**", "local", false, List.of(), "api", 3000);
        addDefault("billing-plans-legacy", "/api/plans/**", "local", false, List.of(), "api", 3000);
        addDefault("billing-webhooks", "/api/v1/webhooks/payments/**", "local", false, List.of(), "webhook_ingress", 5000);
        addDefault("billing-webhooks-legacy", "/api/webhooks/payments/**", "local", false, List.of(), "webhook_ingress", 5000);
        addDefault("billing-webhooks-canonical", "/api/v1/billing/webhooks/**", "local", false, List.of(), "webhook_ingress", 5000);
        addDefault("billing-webhooks-canonical-singular", "/api/v1/billing/webhook/**", "local", false, List.of(), "webhook_ingress", 5000);
        addDefault("billing-admin-v1", "/api/v1/billing/admin/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN"), "api", 10000);
        addDefault("billing-superadmin", "/api/super-admin/billing/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN"), "api", 10000);
        addDefault("system-roles-v1", "/api/v1/system-roles/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN"), "api");
        addDefault("system-admin", "/api/system-admin/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN"), "api");
        addDefault("system-admin-v1", "/api/v1/system-admin/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN"), "api");
        addDefault("billing-v1-subscriptions", "/api/v1/subscriptions/**", "local", true, List.of(), "subscription_lifecycle", 5000);
        addDefault("billing-v1-payments", "/api/v1/payments/**", "local", true, List.of(), "payment_checkout", 10000);
        addDefault("billing-v1-invoices", "/api/v1/invoices/**", "local", true, List.of(), "api", 5000);
        addDefault("billing-v1-refunds", "/api/v1/refunds/**", "local", true, List.of(), "api", 5000);
        addDefault("billing-v1-entitlements", "/api/v1/entitlements/**", "local", true, List.of(), "api", 3000);
        addDefault("billing-v1", "/api/v1/billing/**", "local", true, List.of(), "api", 5000);
        addDefault("billing-v1-canonical-plans", "/api/v1/billing/plans/**", "local", false, List.of(), "api", 3000);
        addDefault("superadmin", "/api/super-admin/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN"), "api");
        addDefault("admin", "/api/admin/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "AUDIT_ADMIN", "COMPLIANCE_ADMIN", "FINANCE_ADMIN", "BILLING_ADMIN"), "api");
        addDefault("resume-intelligence-admin-v1", "/api/v1/admin/resume-intelligence/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN"), "api");
        addDefault("resume-monitoring-admin-v1", "/api/v1/admin/resume-monitoring/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN"), "api");
        addDefault("integrations-v1", "/api/v1/integrations/**", "local", true, List.of(), "api");
        addDefault("search-v1", "/api/v1/search/**", "local", false, List.of(), "api");
        addDefault("actuator-health", "/actuator/health/**", "local", false, List.of(), "api");
        addDefault("internal", "/internal/**", "local", true, List.of("INTERNAL_SERVICE"), "api");
        addDefault("recruitment-workflows", "/api/recruitment/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER"), "api");
        addDefault("recruitment-workflows-v1", "/api/v1/recruitment/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER"), "api");
        addDefault("recruiter-routes", "/api/recruiter/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER"), "api");
        addDefault("hiring-manager-routes", "/api/hiring-manager/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "HIRING_MANAGER"), "api");
        addDefault("interviewer-routes", "/api/interviewer/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER"), "api");
        addDefault("candidate-portal", "/api/candidate/**", "local", true, List.of(), "api");
        addDefault("candidate-portal-v1", "/api/v1/candidate/**", "local", true, List.of(), "api");
        addDefault("recruitment-consistency", "/api/v1/recruiter/consistency/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER"), "admin_reconciliation");
        addDefault("recruitment-consistency-admin", "/api/v1/admin/recruitment/consistency/**", "local", true, List.of("ADMIN", "SUPER_ADMIN"), "admin_reconciliation");
        addDefault("recruitment-inbox", "/api/v1/recruiter/consumer-inbox/**", "local", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER"), "api");
        addDefault("recruitment-inbox-admin", "/api/v1/admin/recruitment/consumer-inbox/**", "local", true, List.of("ADMIN", "SUPER_ADMIN"), "api");
    }

    private void addDefault(String id, String pattern, String target, boolean authRequired,
                            List<String> roles, String rateTier) {
        addDefault(id, pattern, target, authRequired, roles, rateTier, 3000);
    }

    private void addDefault(String id, String pattern, String target, boolean authRequired,
                            List<String> roles, String rateTier, int timeoutMs) {
        GatewayRouteDefinition route = GatewayRouteDefinition.builder()
                .id(id)
                .pathPattern(pattern)
                .target(target)
                .authRequired(authRequired)
                .rolesAllowed(roles != null ? roles : List.of())
                .rateLimitTier(rateTier)
                .timeoutMs(timeoutMs > 0 ? timeoutMs : 3000)
                .enabled(true)
                .internalOnly("internal".equals(id))
                .build();
        routeMap.put(id, route);
    }
}
