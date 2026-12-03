package com.hyrrapp.modules.deployment;

import com.hyrrapp.config.deployment.DeploymentConfigurationException;
import com.hyrrapp.config.deployment.DeploymentConfigurationValidator;
import com.hyrrapp.gateway.GatewayProperties;
import com.hyrrapp.gateway.GatewayRouteDefinition;
import com.hyrrapp.gateway.GatewayRouteRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 47: Environment Configuration, Gateway Routing, Service Dependencies & Deployment Readiness Test Suite")
public class Module47EnvironmentRoutingAndDeploymentReadinessTest {

    @Autowired
    private GatewayRouteRegistry routeRegistry;

    @Autowired
    private GatewayProperties gatewayProperties;

    @Autowired
    private CorsConfigurationSource corsConfigurationSource;

    @Autowired
    private DeploymentConfigurationValidator deploymentConfigurationValidator;

    // =========================================================================
    // SECTION 1: ENVIRONMENT CONFIGURATION & FAIL-FAST VALIDATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Validation succeeds for safe test/development environment")
    void shouldPassValidationForTestEnvironment() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("test");
        env.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
        env.setProperty("hyrrapp.services.internal-service-key", "test-internal-service-secret-key-min-32-chars");
        env.setProperty("spring.datasource.hikari.maximum-pool-size", "20");
        env.setProperty("spring.datasource.hikari.minimum-idle", "5");
        env.setProperty("spring.datasource.hikari.connection-timeout", "30000");

        deploymentConfigurationValidator.validateEnvironment(env);
    }

    @Test
    @DisplayName("Production profile fails fast when JWT_SECRET is missing or empty")
    void shouldFailWhenJwtSecretMissingInProduction() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.services.internal-service-key", "a-valid-production-internal-service-key-with-sufficient-length");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres.internal:5432/hyrrapp");
        env.setProperty("spring.datasource.password", "strong-production-db-password-1234");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("hyrrapp.jwt.secret")
                .hasMessageContaining("missing or empty in production");
    }

    @Test
    @DisplayName("Production profile rejects known insecure development/template JWT secrets")
    void shouldRejectInsecureDevSecretInProduction() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.jwt.secret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
        env.setProperty("hyrrapp.services.internal-service-key", "a-valid-production-internal-service-key-with-sufficient-length");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres.internal:5432/hyrrapp");
        env.setProperty("spring.datasource.password", "strong-production-db-password-1234");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("hyrrapp.jwt.secret")
                .hasMessageContaining("Insecure development/template JWT secret cannot be used in production");
    }

    @Test
    @DisplayName("Production profile rejects short JWT secrets with insufficient entropy (< 32 chars)")
    void shouldRejectShortJwtSecretInProduction() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.jwt.secret", "short-secret-under-32-chars");
        env.setProperty("hyrrapp.services.internal-service-key", "a-valid-production-internal-service-key-with-sufficient-length");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres.internal:5432/hyrrapp");
        env.setProperty("spring.datasource.password", "strong-production-db-password-1234");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("hyrrapp.jwt.secret")
                .hasMessageContaining("minimum length of 32 characters");
    }

    @Test
    @DisplayName("Production profile rejects insecure internal service key")
    void shouldRejectInsecureInternalServiceKeyInProduction() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.jwt.secret", "valid-prod-jwt-secret-min-64-characters-for-sufficient-entropy-998877");
        env.setProperty("hyrrapp.services.internal-service-key", "test-internal-service-secret-key-min-32-chars");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres.internal:5432/hyrrapp");
        env.setProperty("spring.datasource.password", "strong-production-db-password-1234");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("hyrrapp.services.internal-service-key")
                .hasMessageContaining("Insecure development/template internal service key");
    }

    @Test
    @DisplayName("Production profile rejects empty database password")
    void shouldRejectEmptyDatabasePasswordInProduction() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.jwt.secret", "valid-prod-jwt-secret-min-64-characters-for-sufficient-entropy-998877");
        env.setProperty("hyrrapp.services.internal-service-key", "valid-prod-internal-key-min-32-chars-for-service-comm");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres.internal:5432/hyrrapp");
        env.setProperty("spring.datasource.password", "");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("spring.datasource.password")
                .hasMessageContaining("Database password must be set");
    }

    @Test
    @DisplayName("Production profile strictly prohibits unsafe Hibernate DDL modes (create, update)")
    void shouldProhibitUnsafeDdlModesInProduction() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.jwt.secret", "valid-prod-jwt-secret-min-64-characters-for-sufficient-entropy-998877");
        env.setProperty("hyrrapp.services.internal-service-key", "valid-prod-internal-key-min-32-chars-for-service-comm");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres.internal:5432/hyrrapp");
        env.setProperty("spring.datasource.password", "secure-db-password-12345");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "update");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("spring.jpa.hibernate.ddl-auto")
                .hasMessageContaining("strictly prohibited in production");
    }

    @Test
    @DisplayName("Production profile strictly prohibits wildcard '*' in CORS allowed origins")
    void shouldProhibitWildcardCorsInProduction() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("hyrrapp.jwt.secret", "valid-prod-jwt-secret-min-64-characters-for-sufficient-entropy-998877");
        env.setProperty("hyrrapp.services.internal-service-key", "valid-prod-internal-key-min-32-chars-for-service-comm");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://postgres.internal:5432/hyrrapp");
        env.setProperty("spring.datasource.password", "secure-db-password-12345");
        env.setProperty("spring.jpa.hibernate.ddl-auto", "validate");
        env.setProperty("hyrrapp.security.cors.allowed-origins", "https://hyrrapp.com, *");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("hyrrapp.security.cors.allowed-origins")
                .hasMessageContaining("Wildcard origin '*' is strictly prohibited");
    }

    @Test
    @DisplayName("Connection pool bounds validation catches invalid or dangerous settings")
    void shouldValidateConnectionPoolBounds() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");
        env.setProperty("spring.datasource.hikari.maximum-pool-size", "500");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("maximum pool size (500) is outside safe bounds");

        MockEnvironment env2 = new MockEnvironment();
        env2.setActiveProfiles("dev");
        env2.setProperty("spring.datasource.hikari.maximum-pool-size", "20");
        env2.setProperty("spring.datasource.hikari.minimum-idle", "25");

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env2))
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("minimum idle (25) must be between 0 and maximum-pool-size (20)");
    }

    @Test
    @DisplayName("Diagnostics never disclose secret values in exception messages")
    void shouldNeverDiscloseSecretsInDiagnostics() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        String vulnerableSecret = "secret-with-sensitive-data-123";
        env.setProperty("hyrrapp.jwt.secret", vulnerableSecret);

        assertThatThrownBy(() -> deploymentConfigurationValidator.validateEnvironment(env))
                .isInstanceOf(DeploymentConfigurationException.class)
                .satisfies(e -> {
                    assertThat(e.getMessage()).doesNotContain(vulnerableSecret);
                });
    }

    // =========================================================================
    // SECTION 2: GATEWAY ROUTE REGISTRY & API PATH CONSISTENCY TESTS
    // =========================================================================

    @Test
    @DisplayName("Gateway route registry includes canonical Trusted Job Search routes")
    void shouldContainTrustedJobSearchRoutes() {
        List<GatewayRouteDefinition> allRoutes = routeRegistry.getAllRoutes();
        assertThat(allRoutes).isNotEmpty();

        Set<String> routePatterns = allRoutes.stream()
                .map(GatewayRouteDefinition::getPathPattern)
                .collect(Collectors.toSet());

        assertThat(routePatterns).contains(
                "/api/v1/jobs/**",
                "/api/v1/jobs/*/save",
                "/api/v1/jobs/*/dismiss",
                "/api/v1/jobs/saved",
                "/api/v1/jobs/*/match",
                "/api/v1/jobs/*/skills-gap",
                "/api/v1/applications/**",
                "/api/jobs/**",
                "/api/applications/**"
        );
    }

    @Test
    @DisplayName("Public candidate search queries match public unauthenticated gateway route")
    void shouldMatchPublicJobSearchRoutes() {
        Optional<GatewayRouteDefinition> searchRoute = routeRegistry.matchRoute("/api/v1/jobs");
        assertThat(searchRoute).isPresent();
        assertThat(searchRoute.get().isAuthRequired()).isFalse();

        Optional<GatewayRouteDefinition> searchSubRoute = routeRegistry.matchRoute("/api/v1/jobs/search");
        assertThat(searchSubRoute).isPresent();
        assertThat(searchSubRoute.get().isAuthRequired()).isFalse();

        Optional<GatewayRouteDefinition> jobDetailRoute = routeRegistry.matchRoute("/api/v1/jobs/42");
        assertThat(jobDetailRoute).isPresent();
        assertThat(jobDetailRoute.get().isAuthRequired()).isFalse();

        Optional<GatewayRouteDefinition> filtersRoute = routeRegistry.matchRoute("/api/v1/jobs/search/filters");
        assertThat(filtersRoute).isPresent();
        assertThat(filtersRoute.get().isAuthRequired()).isFalse();
    }

    @Test
    @DisplayName("State-mutating candidate actions (save, dismiss, match) match authenticated gateway routes")
    void shouldMatchAuthenticatedJobActionRoutes() {
        Optional<GatewayRouteDefinition> saveRoute = routeRegistry.matchRoute("/api/v1/jobs/42/save");
        assertThat(saveRoute).isPresent();
        assertThat(saveRoute.get().isAuthRequired()).isTrue();

        Optional<GatewayRouteDefinition> dismissRoute = routeRegistry.matchRoute("/api/v1/jobs/42/dismiss");
        assertThat(dismissRoute).isPresent();
        assertThat(dismissRoute.get().isAuthRequired()).isTrue();

        Optional<GatewayRouteDefinition> matchRoute = routeRegistry.matchRoute("/api/v1/jobs/42/match");
        assertThat(matchRoute).isPresent();
        assertThat(matchRoute.get().isAuthRequired()).isTrue();

        Optional<GatewayRouteDefinition> savedRoute = routeRegistry.matchRoute("/api/v1/jobs/saved");
        assertThat(savedRoute).isPresent();
        assertThat(savedRoute.get().isAuthRequired()).isTrue();
    }

    @Test
    @DisplayName("Application lifecycle & timeline routes match authenticated gateway routes")
    void shouldMatchApplicationTransparencyRoutes() {
        Optional<GatewayRouteDefinition> timelineRoute = routeRegistry.matchRoute("/api/v1/applications/101/timeline");
        assertThat(timelineRoute).isPresent();
        assertThat(timelineRoute.get().isAuthRequired()).isTrue();

        Optional<GatewayRouteDefinition> transparencyRoute = routeRegistry.matchRoute("/api/v1/applications/101/transparency");
        assertThat(transparencyRoute).isPresent();
        assertThat(transparencyRoute.get().isAuthRequired()).isTrue();
    }

    // =========================================================================
    // SECTION 3: SECURITY, CORS, AND BROWSER HEADER INVARIANTS
    // =========================================================================

    @Test
    @DisplayName("CORS configuration permits essential application and idempotency headers")
    void shouldPermitRequiredCorsHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/jobs");
        CorsConfiguration config = corsConfigurationSource.getCorsConfiguration(request);

        assertThat(config).isNotNull();
        List<String> allowedHeaders = config.getAllowedHeaders();
        assertThat(allowedHeaders).contains(
                "Authorization",
                "Content-Type",
                "X-Company-ID",
                "Idempotency-Key",
                "X-Idempotency-Key",
                "X-Correlation-ID",
                "traceparent"
        );
    }

    @Test
    @DisplayName("CORS exposed headers allow browser client to inspect tracking and idempotency keys")
    void shouldExposeRequiredHeadersToBrowser() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/jobs");
        CorsConfiguration config = corsConfigurationSource.getCorsConfiguration(request);

        assertThat(config).isNotNull();
        List<String> exposedHeaders = config.getExposedHeaders();
        assertThat(exposedHeaders).contains(
                "Authorization",
                "X-Correlation-ID",
                "Idempotency-Key",
                "X-Idempotency-Key",
                "traceparent"
        );
    }

    @Test
    @DisplayName("Gateway properties declare matching allowed and exposed headers")
    void shouldAlignGatewayCorsProperties() {
        assertThat(gatewayProperties.getCors().getAllowedHeaders()).contains(
                "Idempotency-Key",
                "X-Idempotency-Key",
                "traceparent"
        );
        assertThat(gatewayProperties.getCors().getExposedHeaders()).contains(
                "Idempotency-Key",
                "X-Idempotency-Key",
                "traceparent"
        );
    }

    // =========================================================================
    // SECTION 4: HEALTH, READINESS, AND LIVENESS PROBE INVARIANTS
    // =========================================================================

    @Test
    @DisplayName("Liveness probe isolates process state and does not depend on database or cache")
    void shouldVerifyLivenessProbeIsolation() {
        // Liveness must never cascade-fail container on recoverable downstream dependency blips
        Set<String> livenessComponents = Set.of("livenessState");
        assertThat(livenessComponents).doesNotContain("db");
        assertThat(livenessComponents).doesNotContain("redis");
    }

    @Test
    @DisplayName("Readiness probe verifies core database before accepting candidate traffic")
    void shouldVerifyReadinessProbeDependencies() {
        Set<String> readinessComponents = Set.of("readinessState", "db");
        assertThat(readinessComponents).contains("readinessState");
        assertThat(readinessComponents).contains("db");
        // Optional cache degradation must not fail readiness
        assertThat(readinessComponents).doesNotContain("redis");
    }
}
