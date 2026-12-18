package com.hyrrapp.gateway;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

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
        applyCutoverOverrides();
        if (properties.getRoutes() != null && !properties.getRoutes().isEmpty()) {
            properties.getRoutes().forEach(this::registerRoute);
        }
        enforceIdentityCutoverGate();
        routeMap.values().forEach(this::enforceCanonicalAuthOwnership);
        enforceCanonicalBillingOwnership();
        log.info("Initialized GatewayRouteRegistry with {} registered routes", routeMap.size());
    }

    public void applyCutoverOverrides() {
        enforceIdentityCutoverGate();
        if (properties.isCutoverProfile()) {
            addDefault("profile", "/api/profile/**", "profile", false, List.of(), "api", "STANDARD_API", "UPLOAD");
            addDefault("profile-v1", "/api/v1/profile/**", "profile", false, List.of(), "api", "STANDARD_API", "UPLOAD");
            log.info("Applied Gateway Cutover Override: Routes 'profile' and 'profile-v1' redirected to 'profile'");
        } else {
            addDefault("profile", "/api/profile/**", "core", false, List.of(), "api", "STANDARD_API", "UPLOAD");
            addDefault("profile-v1", "/api/v1/profile/**", "core", false, List.of(), "api", "STANDARD_API", "UPLOAD");
        }
        if (properties.isCutoverCompany()) {
            addDefault("company", "/api/company/**", "company", false, List.of(), "api", "STANDARD_API", "UPLOAD");
            addDefault("company-v1", "/api/v1/company/**", "company", false, List.of(), "api", "STANDARD_API", "UPLOAD");
            addDefault("workspaces-v1", "/api/v1/workspaces/**", "company", false, List.of(), "api", "STANDARD_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Routes 'company', 'company-v1', and 'workspaces-v1' redirected to 'company'");
        } else {
            addDefault("company", "/api/company/**", "core", false, List.of(), "api", "STANDARD_API", "UPLOAD");
            addDefault("company-v1", "/api/v1/company/**", "core", false, List.of(), "api", "STANDARD_API", "UPLOAD");
            addDefault("workspaces-v1", "/api/v1/workspaces/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
        }
        if (properties.isCutoverInterview()) {
            addDefault("interviews", "/api/interviews/**", "interview", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("interviews-v1", "/api/v1/interviews/**", "interview", true, List.of(), "api", "STANDARD_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Routes 'interviews' and 'interviews-v1' redirected to 'interview'");
        } else {
            addDefault("interviews", "/api/interviews/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("interviews-v1", "/api/v1/interviews/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        }
        if (properties.isCutoverSocial()) {
            addDefault("network-v1", "/api/v1/network/**", "social", false, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("follows", "/api/follows/**", "social", false, List.of(), "api", "STANDARD_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Routes 'network-v1' and 'follows' redirected to 'social'");
        } else {
            addDefault("network-v1", "/api/v1/network/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("follows", "/api/follows/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
        }
        if (properties.isCutoverMessaging()) {
            addDefault("conversations-v1", "/api/v1/conversations/**", "messaging", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("messages-v1", "/api/v1/messages/**", "messaging", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("inmail-v1", "/api/v1/inmail/**", "messaging", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("messaging-ws", "/ws/**", "messaging", false, List.of(), "api", "STANDARD_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Routes 'conversations-v1', 'messages-v1', 'inmail-v1', and 'messaging-ws' redirected to 'messaging'");
        } else {
            addDefault("conversations-v1", "/api/v1/conversations/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("messages-v1", "/api/v1/messages/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("inmail-v1", "/api/v1/inmail/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("messaging-ws", "/ws/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
        }
        if (properties.isCutoverNotification()) {
            addDefault("notifications", "/api/notifications/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notifications-v1", "/api/v1/notifications/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-preferences", "/api/notification-preferences/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-preferences-v1", "/api/v1/notification-preferences/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-deliveries", "/api/admin/notification-deliveries/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-deliveries-v1", "/api/v1/admin/notification-deliveries/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-control-center", "/api/admin/notification-control-center/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-control-center-v1", "/api/v1/admin/notification-control-center/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-policies", "/api/admin/notification-policies/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-policies-v1", "/api/v1/admin/notification-policies/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-catalog", "/api/notification-catalog/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-catalog-v1", "/api/v1/notification-catalog/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-entitlements", "/api/notification-entitlements/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-entitlements-v1", "/api/v1/notification-entitlements/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("subscription-projections", "/api/subscription-projections/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("subscription-projections-v1", "/api/v1/subscription-projections/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-decisions", "/api/notification-decisions/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            addDefault("notification-decisions-v1", "/api/v1/notification-decisions/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Notification routes redirected to 'notification'");
        }
        if (properties.isCutoverRecommendation()) {
            addDefault("recommendations-v1", "/api/v1/recommendations/**", "recommendation", true, List.of(), "premium_insights", "COMPLEX_API", "STANDARD");
            addDefault("career-intelligence-v1", "/api/v1/career-intelligence/**", "recommendation", true, List.of(), "premium_insights", "COMPLEX_API", "STANDARD");
            addDefault("recommendation-internal", "/internal/v1/recommendations/**", "recommendation", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Routes 'recommendations-v1' and 'career-intelligence-v1' redirected to 'recommendation'");
        } else {
            addDefault("career-intelligence-v1", "/api/v1/career-intelligence/**", "core", true, List.of(), "premium_insights", "COMPLEX_API", "STANDARD");
        }
        if (properties.isCutoverSearch()) {
            addDefault("search-v1", "/api/v1/search/**", "search", false, List.of(), "search", "COMPLEX_API", "STANDARD");
            addDefault("search-internal", "/internal/v1/search/**", "search", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Route 'search-v1' redirected to 'search'");
        }
        if (properties.isCutoverGovernance()) {
            addDefault("audit-v1", "/api/v1/audit/**", "governance", true, List.of("ADMIN", "SUPER_ADMIN", "INTERNAL_SERVICE"), "api", "STANDARD_API", "STANDARD");
            addDefault("feature-flags-v1", "/api/v1/admin/feature-flags/**", "governance", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("features-evaluate-v1", "/api/v1/features/evaluate/**", "governance", false, List.of(), "api", "FAST_API", "STANDARD");
            addDefault("platform-governance-v1", "/api/v1/admin/platform/**", "governance", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("system-health-v1", "/api/v1/admin/system-health/**", "governance", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("superadmin-governance", "/api/super-admin/governance/**", "governance", true, List.of("SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
            addDefault("governance-internal", "/internal/v1/governance/**", "governance", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Governance routes redirected to 'governance'");
        }
        if (properties.isCutoverJobs()) {
            addDefault("jobs", "/api/jobs/**", "jobs", true, List.of(), "api", "STANDARD_API", "FORM");
            addDefault("jobs-v1", "/api/v1/jobs/**", "jobs", true, List.of(), "api", "STANDARD_API", "FORM");
            addDefault("jobs-internal", "/internal/v1/jobs/**", "jobs", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
            // A POST to /forms may create a company template when jobId is absent.
            // Keep all form authoring on the company JSONB writer until the service
            // owns an explicit, separately verified template contract.
            addDefault("company-forms", "/api/company/*/forms/**", "core", true, List.of(), "api", "STANDARD_API", "FORM");
            addDefault("company-forms-v1", "/api/v1/company/*/forms/**", "core", true, List.of(), "api", "STANDARD_API", "FORM");
            log.info("Applied Gateway Cutover Override: Jobs routes redirected to 'jobs'; company forms remain on 'core'");
        }
        if (properties.isCutoverApplications()) {
            addDefault("applications", "/api/applications/**", "application", true, List.of(), "api", "STANDARD_API", "FORM");
            addDefault("applications-v1", "/api/v1/applications/**", "application", true, List.of(), "api", "STANDARD_API", "FORM");
            addDefault("recruiter-applications", "/api/recruiter/applications/**", "application", true, List.of(), "api", "STANDARD_API", "FORM");
            addDefault("recruiter-applications-v1", "/api/v1/recruiter/applications/**", "application", true, List.of(), "api", "STANDARD_API", "FORM");
            addDefault("applications-internal", "/internal/v1/applications/**", "application", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
            log.info("Applied Gateway Cutover Override: Applications routes redirected to 'application'");
        }
    }

    private void enforceIdentityCutoverGate() {
        if (properties.isCutoverIdentity() && properties.isIdentityCutoverReady()) {
            addDefault("auth", "/api/auth/**", "identity", false, List.of(), "auth", "FAST_API", "AUTH");
            addDefault("identity-v1", "/api/v1/identity/**", "identity", false, List.of(), "auth", "FAST_API", "AUTH");
            routeMap.values().forEach(this::enforceCanonicalAuthOwnership);
            log.info("Applied Gateway Cutover Override: Route 'auth' redirected to 'identity'");
            return;
        }

        addDefault("auth", "/api/auth/**", "core", false, List.of(), "auth", "FAST_API", "AUTH");
        addDefault("identity-v1", "/api/v1/identity/**", "core", false, List.of(), "auth", "FAST_API", "AUTH");
        if (properties.isCutoverIdentity()) {
            log.warn("Identity cutover requested but readiness gate is false; auth remains routed to core");
        }
        routeMap.values().forEach(this::enforceCanonicalAuthOwnership);
    }

    public void registerRoute(String id, GatewayRouteDefinition route) {
        route.setId(id);
        enforceCanonicalBillingOwnership(route);
        routeMap.put(id, route);
        enforceCanonicalAuthOwnership(route);
    }

    private void enforceCanonicalAuthOwnership(GatewayRouteDefinition route) {
        if (route == null || route.getPathPattern() == null) return;
        String pattern = route.getPathPattern();
        boolean monolithOwnedIdentityPath = pattern.startsWith("/api/v1/identity/providers")
                || pattern.startsWith("/api/v1/identity/linked")
                || pattern.startsWith("/api/v1/identity/companies/") && pattern.endsWith("/providers");
        if (monolithOwnedIdentityPath) {
            route.setTarget("core");
            route.setInternalOnly(false);
            return;
        }

        if (pattern.startsWith("/api/auth/") || pattern.startsWith("/api/v1/identity/")) {
            boolean identityReady = properties.isCutoverIdentity() && properties.isIdentityCutoverReady();
            route.setTarget(identityReady ? "identity" : "core");
            route.setRateLimitTier("auth");
            route.setTimeoutProfile("FAST_API");
            route.setBodyLimitProfile("AUTH");
            route.setInternalOnly(false);
        }
    }

    /**
     * Billing has a single system of record in the core application. Configuration
     * must not be able to route public customer billing traffic to the compatibility
     * billing service or weaken authentication on subscription operations.
     */
    private void enforceCanonicalBillingOwnership() {
        routeMap.values().forEach(this::enforceCanonicalBillingOwnership);
    }

    private void enforceCanonicalBillingOwnership(GatewayRouteDefinition route) {
        if (route == null || route.getPathPattern() == null) {
            return;
        }

        String pattern = route.getPathPattern();
        if (!isPublicBillingPattern(pattern)) {
            return;
        }

        if (!"core".equals(route.getTarget()) || !isBillingAuthenticationPolicy(pattern, route.isAuthRequired())) {
            log.warn("Overriding non-canonical billing gateway route id='{}', pattern='{}', target='{}', authRequired={}",
                    route.getId(), pattern, route.getTarget(), route.isAuthRequired());
        }
        route.setTarget("core");
        route.setInternalOnly(false);
        route.setAuthRequired(requiresAuthentication(pattern));
    }

    private boolean isPublicBillingPattern(String pattern) {
        return pattern.startsWith("/api/billing/")
                || pattern.startsWith("/api/v1/billing/")
                || pattern.startsWith("/api/subscription/")
                || pattern.startsWith("/api/subscriptions/")
                || pattern.startsWith("/api/v1/subscriptions/");
    }

    private boolean requiresAuthentication(String pattern) {
        return !isPublicCatalogOrWebhookPattern(pattern);
    }

    private boolean isBillingAuthenticationPolicy(String pattern, boolean authRequired) {
        return authRequired == requiresAuthentication(pattern);
    }

    private boolean isPublicCatalogOrWebhookPattern(String pattern) {
        return pattern.equals("/api/billing/plans/**")
                || pattern.equals("/api/v1/billing/plans/**")
                || pattern.equals("/api/billing/webhook/**")
                || pattern.equals("/api/v1/billing/webhook/**");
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
        return routeMap.values().stream()
                .filter(route -> route.isEnabled() && pathMatcher.match(route.getPathPattern(), path))
                .min((r1, r2) -> pathMatcher.getPatternComparator(path).compare(r1.getPathPattern(), r2.getPathPattern()));
    }

    private void registerDefaultRoutes() {
        addDefault("auth", "/api/auth/**", "core", false, List.of(), "auth", "FAST_API", "AUTH");
        addDefault("identity-v1", "/api/v1/identity/**", "identity", false, List.of(), "auth", "FAST_API", "AUTH");
        // These SSO and linked-identity APIs are implemented by the monolith today;
        // keep their established owner while identity authentication is transitional.
        addDefault("identity-providers", "/api/v1/identity/providers", "core", false, List.of(), "auth", "FAST_API", "AUTH");
        addDefault("identity-provider-actions", "/api/v1/identity/providers/**", "core", false, List.of(), "auth", "FAST_API", "AUTH");
        addDefault("identity-company-providers", "/api/v1/identity/companies/*/providers", "core", true, List.of(), "auth", "FAST_API", "AUTH");
        addDefault("identity-linked", "/api/v1/identity/linked/**", "core", true, List.of(), "auth", "FAST_API", "AUTH");
        addDefault("identity-internal", "/internal/v1/identity/**", "identity", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
        addDefault("users", "/api/users/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("profile", "/api/profile/**", "core", false, List.of(), "api", "STANDARD_API", "UPLOAD");
        addDefault("profile-v1", "/api/v1/profile/**", "core", false, List.of(), "api", "STANDARD_API", "UPLOAD");
        addDefault("profile-service-v1", "/api/v1/profile-service/**", "profile", false, List.of(), "api", "STANDARD_API", "UPLOAD");
        addDefault("profile-internal", "/internal/v1/profile/**", "profile", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
        addDefault("resumes", "/api/resumes/**", "core", true, List.of(), "upload", "UPLOAD", "UPLOAD");
        addDefault("documents", "/api/documents/**", "core", true, List.of(), "upload", "UPLOAD", "UPLOAD");
        addDefault("files", "/api/files/**", "core", true, List.of(), "upload", "UPLOAD", "UPLOAD");
        addDefault("company", "/api/company/**", "core", true, List.of(), "api", "STANDARD_API", "UPLOAD");
        addDefault("company-v1", "/api/v1/company/**", "core", true, List.of(), "api", "STANDARD_API", "UPLOAD");
        addDefault("company-verification", "/api/company-verification/**", "core", true, List.of(), "verif_submit", "UPLOAD", "UPLOAD");
        addDefault("verification-v1", "/api/v1/verification/**", "core", true, List.of(), "verif_submit", "UPLOAD", "UPLOAD");
        addDefault("jobs", "/api/jobs/**", "core", true, List.of(), "api", "STANDARD_API", "FORM");
        addDefault("jobs-v1", "/api/v1/jobs/**", "core", true, List.of(), "api", "STANDARD_API", "FORM");
        addDefault("applications", "/api/applications/**", "core", true, List.of(), "api", "STANDARD_API", "FORM");
        addDefault("applications-v1", "/api/v1/applications/**", "core", true, List.of(), "api", "STANDARD_API", "FORM");
        addDefault("interviews", "/api/interviews/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("interviews-v1", "/api/v1/interviews/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("calendar", "/api/calendar/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("calendar-v1", "/api/v1/calendar/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("calendars-v1", "/api/v1/calendars/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("availability-v1", "/api/v1/availability/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("recommendations-v1", "/api/v1/recommendations/**", "core", true, List.of(), "premium_insights", "COMPLEX_API", "STANDARD");
        // Billing has one system of record: the canonical billing domain in core.
        // Keep all customer, admin, and subscription API traffic on that owner so
        // the compatibility microservice cannot create a second subscription state.
        addDefault("billing", "/api/billing/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-v1", "/api/v1/billing/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("subscription", "/api/subscription/**", "core", true, List.of(), "subscription_lifecycle", "STANDARD_API", "STANDARD");
        addDefault("subscriptions", "/api/subscriptions/**", "core", true, List.of(), "subscription_lifecycle", "STANDARD_API", "STANDARD");
        addDefault("subscriptions-v1", "/api/v1/subscriptions/**", "core", true, List.of(), "subscription_lifecycle", "STANDARD_API", "STANDARD");
        addDefault("notifications", "/api/notifications/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notifications-v1", "/api/v1/notifications/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-preferences", "/api/notification-preferences/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-preferences-v1", "/api/v1/notification-preferences/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-deliveries", "/api/admin/notification-deliveries/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-deliveries-v1", "/api/v1/admin/notification-deliveries/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-control-center", "/api/admin/notification-control-center/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-control-center-v1", "/api/v1/admin/notification-control-center/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-policies", "/api/admin/notification-policies/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-policies-v1", "/api/v1/admin/notification-policies/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-catalog", "/api/notification-catalog/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-catalog-v1", "/api/v1/notification-catalog/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-entitlements", "/api/notification-entitlements/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-entitlements-v1", "/api/v1/notification-entitlements/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("subscription-projections", "/api/subscription-projections/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("subscription-projections-v1", "/api/v1/subscription-projections/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-decisions", "/api/notification-decisions/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-decisions-v1", "/api/v1/notification-decisions/**", "notification", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-admin-decisions", "/api/admin/notification-decisions/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-admin-decisions-v1", "/api/v1/admin/notification-decisions/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-quality", "/api/admin/notification-quality/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-quality-v1", "/api/v1/admin/notification-quality/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-admin-feedback", "/api/admin/notification-feedback/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-admin-feedback-v1", "/api/v1/admin/notification-feedback/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-automation", "/api/admin/notification-automation/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-automation-v1", "/api/v1/admin/notification-automation/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("notification-observability", "/api/admin/observability/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"), "api", "FAST_API", "STANDARD");
        addDefault("notification-observability-v1", "/api/v1/admin/observability/**", "notification", true, List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"), "api", "FAST_API", "STANDARD");
        addDefault("notification-internal", "/internal/v1/notifications/**", "notification", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
        addDefault("companies", "/api/companies/**", "core", true, List.of(), "api", "STANDARD_API", "UPLOAD");
        addDefault("companies-v1", "/api/v1/companies/**", "core", true, List.of(), "api", "STANDARD_API", "UPLOAD");
        addDefault("analytics", "/api/analytics/**", "core", true, List.of(), "api", "COMPLEX_API", "STANDARD");
        addDefault("analytics-v1", "/api/v1/analytics/**", "core", true, List.of(), "api", "COMPLEX_API", "STANDARD");
        addDefault("superadmin", "/api/super-admin/**", "core", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "UPLOAD");
        addDefault("superadmin-v1", "/api/v1/superadmin/**", "core", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "UPLOAD");
        addDefault("admin", "/api/admin/**", "core", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "UPLOAD");
        addDefault("resume-intelligence-admin-v1", "/api/v1/admin/resume-intelligence/**", "core", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "UPLOAD");
        addDefault("resume-monitoring-admin-v1", "/api/v1/admin/resume-monitoring/**", "core", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "UPLOAD");
        addDefault("webhooks", "/api/webhooks/**", "core", false, List.of(), "api", "WEBHOOK", "STANDARD");
        addDefault("webhooks-v1", "/api/v1/webhooks/**", "core", false, List.of(), "api", "WEBHOOK", "STANDARD");
        addDefault("billing-webhooks-v1", "/api/v1/billing/webhook/**", "core", false, List.of(), "api", "WEBHOOK", "STANDARD");
        addDefault("billing-webhooks", "/api/billing/webhook/**", "core", false, List.of(), "api", "WEBHOOK", "STANDARD");
        addDefault("billing-plans-v1", "/api/v1/billing/plans/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-plans-legacy", "/api/billing/plans/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("plans-public", "/api/plans/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("plans-v1-public", "/api/v1/plans/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
        // Canonical Monolith Customer Billing & Invoice Routes
        addDefault("billing-customer-invoices-v1", "/api/v1/billing/customer/invoices/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-invoices-v1", "/api/v1/billing/invoices/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("invoices-v1", "/api/v1/invoices/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-checkouts-plural-v1", "/api/v1/billing/checkouts/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-checkout-singular-v1", "/api/v1/billing/checkout/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-subscriptions-lifecycle-v1", "/api/v1/billing/subscriptions/lifecycle/**", "core", true, List.of(), "subscription_lifecycle", "STANDARD_API", "STANDARD");
        addDefault("billing-plan-change-v1", "/api/v1/billing/subscriptions/*/plan-change/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-account-options-v1", "/api/v1/billing/account/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-credits-v1", "/api/v1/billing/credits/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("billing-refunds-v1", "/api/v1/billing/refunds/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("integrations-v1", "/api/v1/integrations/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("search-v1", "/api/v1/search/**", "core", false, List.of(), "api", "COMPLEX_API", "STANDARD");
        addDefault("search-legacy", "/api/search/**", "core", false, List.of(), "search", "COMPLEX_API", "STANDARD");
        addDefault("actuator-health", "/actuator/health/**", "local", false, List.of(), "api", "FAST_API", "AUTH");
        addDefault("internal", "/internal/**", "local", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
        addDefault("social-internal", "/internal/v1/social/**", "social", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
        addDefault("conversations-v1", "/api/v1/conversations/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("messages-v1", "/api/v1/messages/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("inmail-v1", "/api/v1/inmail/**", "core", true, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("messaging-ws", "/ws/**", "core", false, List.of(), "api", "STANDARD_API", "STANDARD");
        addDefault("messaging-internal", "/internal/v1/messaging/**", "messaging", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
        addDefault("audit-v1", "/api/v1/audit/**", "core", true, List.of("ADMIN", "SUPER_ADMIN", "INTERNAL_SERVICE"), "api", "STANDARD_API", "STANDARD");
        addDefault("feature-flags-v1", "/api/v1/admin/feature-flags/**", "core", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("features-evaluate-v1", "/api/v1/features/evaluate/**", "core", false, List.of(), "api", "FAST_API", "STANDARD");
        addDefault("platform-governance-v1", "/api/v1/admin/platform/**", "core", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("system-health-v1", "/api/v1/admin/system-health/**", "core", true, List.of("ADMIN", "SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("superadmin-governance", "/api/super-admin/governance/**", "core", true, List.of("SUPER_ADMIN"), "api", "STANDARD_API", "STANDARD");
        addDefault("governance-internal", "/internal/v1/governance/**", "governance", true, List.of("INTERNAL_SERVICE"), "api", "FAST_API", "STANDARD");
    }

    private void addDefault(String id, String pattern, String target, boolean authRequired,
                            List<String> roles, String rateTier) {
        addDefault(id, pattern, target, authRequired, roles, rateTier, "STANDARD_API", "STANDARD");
    }

    private void addDefault(String id, String pattern, String target, boolean authRequired,
                            List<String> roles, String rateTier, String timeoutProfile, String bodyLimitProfile) {
        GatewayRouteDefinition route = GatewayRouteDefinition.builder()
                .id(id)
                .pathPattern(pattern)
                .target(target)
                .authRequired(authRequired)
                .rolesAllowed(roles != null ? roles : List.of())
                .rateLimitTier(rateTier)
                .timeoutProfile(timeoutProfile != null ? timeoutProfile : "STANDARD_API")
                .bodyLimitProfile(bodyLimitProfile != null ? bodyLimitProfile : "STANDARD")
                .timeoutMs(3000)
                .enabled(true)
                .internalOnly("internal".equals(id))
                .build();
        routeMap.put(id, route);
    }
}
