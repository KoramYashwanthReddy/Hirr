package com.hyrrapp.gateway;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayIdentityCutoverGateTest {

    @Test
    void identityCutoverRemainsOnCoreUntilBothSwitchesAreEnabled() {
        GatewayProperties properties = new GatewayProperties();
        GatewayRouteRegistry registry = new GatewayRouteRegistry(properties);
        registry.init();

        assertThat(registry.matchRoute("/api/auth/login").orElseThrow().getTarget()).isEqualTo("core");
        assertThat(registry.matchRoute("/api/v1/identity/register").orElseThrow().getTarget()).isEqualTo("core");

        properties.setCutoverIdentity(true);
        registry.applyCutoverOverrides();
        assertThat(registry.matchRoute("/api/auth/login").orElseThrow().getTarget()).isEqualTo("core");
        assertThat(registry.matchRoute("/api/v1/identity/register").orElseThrow().getTarget()).isEqualTo("core");

        properties.setIdentityCutoverReady(true);
        registry.applyCutoverOverrides();
        assertThat(registry.matchRoute("/api/auth/login").orElseThrow().getTarget()).isEqualTo("identity");
        assertThat(registry.matchRoute("/api/v1/identity/register").orElseThrow().getTarget()).isEqualTo("identity");

        properties.setCutoverIdentity(false);
        registry.applyCutoverOverrides();
        assertThat(registry.matchRoute("/api/auth/login").orElseThrow().getTarget()).isEqualTo("core");
    }

    @Test
    void configuredAuthRouteCannotBypassReadinessGate() {
        GatewayProperties properties = new GatewayProperties();
        properties.setCutoverIdentity(true);
        properties.setRoutes(Map.of("custom-auth", GatewayRouteDefinition.builder()
                .pathPattern("/api/auth/**")
                .target("identity")
                .enabled(true)
                .build()));

        GatewayRouteRegistry registry = new GatewayRouteRegistry(properties);
        registry.init();

        assertThat(registry.matchRoute("/api/auth/login").orElseThrow().getTarget()).isEqualTo("core");
    }

    @Test
    void existingOidcAndLinkedIdentityClientsRemainOnTheirImplementingOwner() {
        GatewayRouteRegistry registry = new GatewayRouteRegistry(new GatewayProperties());
        registry.init();

        assertThat(registry.matchRoute("/api/v1/identity/providers").orElseThrow().getTarget()).isEqualTo("core");
        assertThat(registry.matchRoute("/api/v1/identity/providers/42/authorize").orElseThrow().getTarget()).isEqualTo("core");
        assertThat(registry.matchRoute("/api/v1/identity/providers/42/callback").orElseThrow().getTarget()).isEqualTo("core");
        assertThat(registry.matchRoute("/api/v1/identity/linked/42").orElseThrow().getTarget()).isEqualTo("core");
        assertThat(registry.matchRoute("/api/v1/identity/login").orElseThrow().getTarget()).isEqualTo("core");
    }

    @Test
    void customSpecificProviderRouteCannotChangeTheCurrentWriter() {
        GatewayProperties properties = new GatewayProperties();
        properties.setRoutes(Map.of("custom-provider-authorize", GatewayRouteDefinition.builder()
                .pathPattern("/api/v1/identity/providers/*/authorize")
                .target("identity")
                .enabled(true)
                .build()));

        GatewayRouteRegistry registry = new GatewayRouteRegistry(properties);
        registry.init();

        assertThat(registry.matchRoute("/api/v1/identity/providers/42/authorize").orElseThrow().getTarget())
                .isEqualTo("core");
    }

    @Test
    void specificCustomAuthRouteCannotBypassSingleWriterGateOrAuthRateTier() {
        GatewayProperties properties = new GatewayProperties();
        properties.setRoutes(Map.of("custom-register", GatewayRouteDefinition.builder()
                .pathPattern("/api/v1/identity/register")
                .target("identity")
                .rateLimitTier("standard")
                .enabled(true)
                .build()));

        GatewayRouteRegistry registry = new GatewayRouteRegistry(properties);
        registry.init();

        GatewayRouteDefinition route = registry.matchRoute("/api/v1/identity/register").orElseThrow();
        assertThat(route.getTarget()).isEqualTo("core");
        assertThat(route.getRateLimitTier()).isEqualTo("auth");
    }
}
