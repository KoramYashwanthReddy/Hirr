package com.hyrrapp.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 09 — Gateway Route Inventory & Compatibility Test Suite.
 * Validates canonical route registry, target service resolution, frontend compatibility mappings,
 * Dynamic Job Form Engine path routing, security metadata audit, and internal boundary protection.
 */
@SpringBootTest(classes = GatewayServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 09 — Gateway Route Inventory & Compatibility Verification")
class GatewayRouteInventoryAndCompatibilityTest {

    @Autowired
    private GatewayRouteRegistry routeRegistry;

    @Autowired
    private GatewayProperties properties;

    @Autowired
    private GatewayHeaderSanitizationFilter sanitizationFilter;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(sanitizationFilter)
                .build();
    }

    // =========================================================================
    // 1. Canonical Route Registry & Structural Integrity Tests
    // =========================================================================

    @Test
    @DisplayName("Route registry contains unique route IDs, valid path patterns, and non-empty targets")
    void testRouteRegistryIntegrity() {
        List<GatewayRouteDefinition> allRoutes = routeRegistry.getAllRoutes();
        assertThat(allRoutes).isNotEmpty();

        Set<String> uniqueIds = new HashSet<>();
        for (GatewayRouteDefinition route : allRoutes) {
            assertThat(route.getId()).isNotBlank();
            assertThat(uniqueIds.add(route.getId()))
                    .as("Route ID must be globally unique: %s", route.getId())
                    .isTrue();

            assertThat(route.getPathPattern())
                    .as("Route path pattern must not be blank for: %s", route.getId())
                    .isNotBlank()
                    .startsWith("/");

            assertThat(route.getTarget())
                    .as("Route target must not be blank for: %s", route.getId())
                    .isNotBlank();

            assertThat(route.getTimeoutMs())
                    .as("Timeout must be positive for: %s", route.getId())
                    .isGreaterThan(0);
        }
    }

    // =========================================================================
    // 2. Downstream Service Routing & Target Mapping Tests
    // =========================================================================

    @Test
    @DisplayName("Billing remains on the canonical core owner while notifications use the extracted service")
    void testExtractedServicesRouteResolution() {
        // Billing routes stay on the canonical system of record.
        Optional<GatewayRouteDefinition> billingV1 = routeRegistry.matchRoute("/api/v1/billing/plans");
        assertThat(billingV1).isPresent();
        assertThat(billingV1.get().getTarget()).isEqualTo("core");
        assertThat(billingV1.get().isAuthRequired()).isFalse();

        Optional<GatewayRouteDefinition> subSingular = routeRegistry.matchRoute("/api/subscription/status");
        assertThat(subSingular).isPresent();
        assertThat(subSingular.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> subPluralV1 = routeRegistry.matchRoute("/api/v1/subscriptions/current");
        assertThat(subPluralV1).isPresent();
        assertThat(subPluralV1.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> webhookV1 = routeRegistry.matchRoute("/api/v1/billing/webhook/razorpay");
        assertThat(webhookV1).isPresent();
        assertThat(webhookV1.get().getTarget()).isEqualTo("core");
        assertThat(webhookV1.get().isAuthRequired()).isFalse();

        Optional<GatewayRouteDefinition> webhookLegacy = routeRegistry.matchRoute("/api/billing/webhook/razorpay");
        assertThat(webhookLegacy).isPresent();
        assertThat(webhookLegacy.get().getTarget()).isEqualTo("core");
        assertThat(webhookLegacy.get().isAuthRequired()).isFalse();

        Optional<GatewayRouteDefinition> webhookLegacyBase = routeRegistry.matchRoute("/api/billing/webhook/razorpay");
        assertThat(webhookLegacyBase).isPresent();
        assertThat(webhookLegacyBase.get().getTarget()).isEqualTo("core");
        assertThat(webhookLegacyBase.get().isAuthRequired()).isFalse();

        Optional<GatewayRouteDefinition> genericBilling = routeRegistry.matchRoute("/api/v1/billing/admin/usage/metrics");
        assertThat(genericBilling).isPresent();
        assertThat(genericBilling.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> legacyPlans = routeRegistry.matchRoute("/api/billing/plans");
        assertThat(legacyPlans).isPresent();
        assertThat(legacyPlans.get().getTarget()).isEqualTo("core");
        assertThat(legacyPlans.get().isAuthRequired()).isFalse();

        // Notification routes
        Optional<GatewayRouteDefinition> notifV1 = routeRegistry.matchRoute("/api/v1/notifications/user/10");
        assertThat(notifV1).isPresent();
        assertThat(notifV1.get().getTarget()).isEqualTo("notification");

        Optional<GatewayRouteDefinition> notifLegacy = routeRegistry.matchRoute("/api/notifications/unread-count");
        assertThat(notifLegacy).isPresent();
        assertThat(notifLegacy.get().getTarget()).isEqualTo("notification");
    }

    @Test
    @DisplayName("Monolith core domains resolve to 'core' target")
    void testCoreDomainsRouteResolution() {
        // Auth
        Optional<GatewayRouteDefinition> authRoute = routeRegistry.matchRoute("/api/auth/login");
        assertThat(authRoute).isPresent();
        assertThat(authRoute.get().getTarget()).isEqualTo("core");

        // A cutover flag without an explicit readiness acknowledgement fails closed.
        properties.setCutoverIdentity(true);
        properties.setIdentityCutoverReady(false);
        routeRegistry.applyCutoverOverrides();
        assertThat(routeRegistry.matchRoute("/api/auth/login").orElseThrow().getTarget())
                .isEqualTo("core");
        properties.setCutoverIdentity(false);
        routeRegistry.applyCutoverOverrides();

        // Users & Profiles
        Optional<GatewayRouteDefinition> userRoute = routeRegistry.matchRoute("/api/users/me");
        assertThat(userRoute).isPresent();
        assertThat(userRoute.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> profileV1 = routeRegistry.matchRoute("/api/v1/profile/summary");
        assertThat(profileV1).isPresent();
        assertThat(profileV1.get().getTarget()).isEqualTo("core");

        // Companies & Organizations (both singular and plural)
        Optional<GatewayRouteDefinition> companySingular = routeRegistry.matchRoute("/api/company/12/branding");
        assertThat(companySingular).isPresent();
        assertThat(companySingular.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> companyPlural = routeRegistry.matchRoute("/api/companies/public/assets/logo.png");
        assertThat(companyPlural).isPresent();
        assertThat(companyPlural.get().getTarget()).isEqualTo("core");

        // Applications & Interviews
        Optional<GatewayRouteDefinition> appRoute = routeRegistry.matchRoute("/api/applications/99");
        assertThat(appRoute).isPresent();
        assertThat(appRoute.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> intRoute = routeRegistry.matchRoute("/api/interviews/schedule");
        assertThat(intRoute).isPresent();
        assertThat(intRoute.get().getTarget()).isEqualTo("core");

        // Analytics & Webhooks
        Optional<GatewayRouteDefinition> analyticsRoute = routeRegistry.matchRoute("/api/v1/analytics/company/dashboard");
        assertThat(analyticsRoute).isPresent();
        assertThat(analyticsRoute.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> webhookRoute = routeRegistry.matchRoute("/api/v1/webhooks/deliveries");
        assertThat(webhookRoute).isPresent();
        assertThat(webhookRoute.get().getTarget()).isEqualTo("core");

        // Canonical Monolith Customer Billing & Invoice Routes
        Optional<GatewayRouteDefinition> customerInvoices = routeRegistry.matchRoute("/api/v1/billing/customer/invoices");
        assertThat(customerInvoices).isPresent();
        assertThat(customerInvoices.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> checkouts = routeRegistry.matchRoute("/api/v1/billing/checkouts/preview");
        assertThat(checkouts).isPresent();
        assertThat(checkouts.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> lifecycle = routeRegistry.matchRoute("/api/v1/billing/subscriptions/lifecycle/current");
        assertThat(lifecycle).isPresent();
        assertThat(lifecycle.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> planChange = routeRegistry.matchRoute("/api/v1/billing/subscriptions/501/plan-change/preview");
        assertThat(planChange).isPresent();
        assertThat(planChange.get().getTarget()).isEqualTo("core");

        Optional<GatewayRouteDefinition> accountOptions = routeRegistry.matchRoute("/api/v1/billing/account/options");
        assertThat(accountOptions).isPresent();
        assertThat(accountOptions.get().getTarget()).isEqualTo("core");
    }

    @Test
    @DisplayName("Configured route cannot bypass the identity cutover readiness gate")
    void testConfiguredIdentityRouteCannotBypassReadinessGate() {
        GatewayProperties guardedProperties = new GatewayProperties();
        guardedProperties.setCutoverIdentity(true);
        guardedProperties.setIdentityCutoverReady(false);
        guardedProperties.setRoutes(Map.of("custom-auth", GatewayRouteDefinition.builder()
                .pathPattern("/api/auth/**")
                .target("identity")
                .enabled(true)
                .build()));

        GatewayRouteRegistry guardedRegistry = new GatewayRouteRegistry(guardedProperties);
        guardedRegistry.init();

        assertThat(guardedRegistry.matchRoute("/api/auth/login").orElseThrow().getTarget())
                .isEqualTo("core");
    }

    // =========================================================================
    // 3. Dynamic Job Form Engine Compatibility Tests
    // =========================================================================

    @Test
    @DisplayName("Dynamic Job Form Engine routes resolve correctly to core target with proper domain boundaries")
    void testDynamicJobFormEngineRouting() {
        // Candidate schema retrieval: GET /api/jobs/{jobId}/application-form
        Optional<GatewayRouteDefinition> candidateForm = routeRegistry.matchRoute("/api/jobs/101/application-form");
        assertThat(candidateForm).isPresent();
        assertThat(candidateForm.get().getTarget()).isEqualTo("core");
        assertThat(candidateForm.get().getId()).isEqualTo("jobs");

        // Candidate answer validation: POST /api/jobs/{jobId}/application-form/validate
        Optional<GatewayRouteDefinition> candidateValidate = routeRegistry.matchRoute("/api/jobs/101/application-form/validate");
        assertThat(candidateValidate).isPresent();
        assertThat(candidateValidate.get().getTarget()).isEqualTo("core");

        // Recruiter schema authoring: POST /api/company/{companyId}/forms
        Optional<GatewayRouteDefinition> recruiterCreate = routeRegistry.matchRoute("/api/company/202/forms");
        assertThat(recruiterCreate).isPresent();
        assertThat(recruiterCreate.get().getTarget()).isEqualTo("core");
        assertThat(recruiterCreate.get().getId()).isEqualTo("company");

        // Recruiter schema version publishing: POST /api/company/{companyId}/forms/{formId}/publish
        Optional<GatewayRouteDefinition> recruiterPublish = routeRegistry.matchRoute("/api/company/202/forms/5/publish");
        assertThat(recruiterPublish).isPresent();
        assertThat(recruiterPublish.get().getTarget()).isEqualTo("core");
    }

    // =========================================================================
    // 4. Security Metadata Audit & Role Governance Tests
    // =========================================================================

    @Test
    @DisplayName("Public routes declare authRequired=false and protected routes declare authRequired=true")
    void testRouteAuthMetadata() {
        // Public endpoints
        GatewayRouteDefinition authDef = routeRegistry.findRoute("auth").orElseThrow();
        assertThat(authDef.isAuthRequired()).isFalse();

        GatewayRouteDefinition profileDef = routeRegistry.findRoute("profile").orElseThrow();
        assertThat(profileDef.isAuthRequired()).isFalse();

        GatewayRouteDefinition searchDef = routeRegistry.findRoute("search-v1").orElseThrow();
        assertThat(searchDef.isAuthRequired()).isFalse();

        GatewayRouteDefinition webhookDef = routeRegistry.findRoute("billing-webhooks-v1").orElseThrow();
        assertThat(webhookDef.isAuthRequired()).isFalse();
        assertThat(webhookDef.getTimeoutProfile()).isEqualTo("WEBHOOK");

        // Protected endpoints
        GatewayRouteDefinition jobsDef = routeRegistry.findRoute("jobs-v1").orElseThrow();
        assertThat(jobsDef.isAuthRequired()).isTrue();

        GatewayRouteDefinition billingDef = routeRegistry.findRoute("billing-v1").orElseThrow();
        assertThat(billingDef.isAuthRequired()).isTrue();

        GatewayRouteDefinition subDef = routeRegistry.findRoute("subscriptions-v1").orElseThrow();
        assertThat(subDef.isAuthRequired()).isTrue();

        // Role-governed admin endpoints
        GatewayRouteDefinition adminDef = routeRegistry.findRoute("admin").orElseThrow();
        assertThat(adminDef.isAuthRequired()).isTrue();
        assertThat(adminDef.getRolesAllowed()).containsExactlyInAnyOrder("ADMIN", "SUPER_ADMIN");

        GatewayRouteDefinition superAdminV1Def = routeRegistry.findRoute("superadmin-v1").orElseThrow();
        assertThat(superAdminV1Def.isAuthRequired()).isTrue();
        assertThat(superAdminV1Def.getRolesAllowed()).containsExactlyInAnyOrder("ADMIN", "SUPER_ADMIN");
    }

    // =========================================================================
    // 5. Gateway Dispatcher Enforcement & Boundary Tests
    // =========================================================================

    @Test
    @DisplayName("Direct external calls to internal routes are blocked with HTTP 403 FORBIDDEN_INTERNAL_ROUTE")
    void testDirectInternalAccessBlockedByDispatcher() throws Exception {
        mockMvc.perform(get("/internal/audit/events")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_INTERNAL_ROUTE"))
                .andExpect(jsonPath("$.message").value("Direct external access to internal service routes is prohibited"));
    }

    @Test
    @DisplayName("Local target routes trigger loopback prevention with HTTP 502 GATEWAY_LOOP_PREVENTED")
    void testLocalLoopbackPrevention() throws Exception {
        // Register a local target route on an existing controller mapping
        GatewayRouteDefinition localRoute = GatewayRouteDefinition.builder()
                .id("loopback-test")
                .pathPattern("/api/v1/search/loopback/**")
                .target("local")
                .enabled(true)
                .build();
        routeRegistry.registerRoute("loopback-test", localRoute);

        mockMvc.perform(get("/api/v1/search/loopback/ping")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("GATEWAY_LOOP_PREVENTED"));
    }

    @Test
    @DisplayName("Unmatched routes on dispatcher return HTTP 404 GATEWAY_ROUTE_NOT_FOUND")
    void testUnmatchedRouteReturns404() throws Exception {
        GatewayRouteDefinition searchRoute = routeRegistry.findRoute("search-v1").orElseThrow();
        searchRoute.setEnabled(false);
        try {
            mockMvc.perform(get("/api/v1/search/items")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("GATEWAY_ROUTE_NOT_FOUND"));
        } finally {
            searchRoute.setEnabled(true);
        }
    }
}
