package com.hyrrapp.common.contract.lifecycle;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class IdentityLifecycleGovernanceService {
    public IdentityLifecycleGovernanceDtos.Policy policy() {
        return new IdentityLifecycleGovernanceDtos.Policy(
                "1.0",
                List.of("PENDING", "ACTIVE", "SUSPENDED", "LOCKED", "DISABLED", "EXPIRED", "DELETED", "TERMINATED"),
                List.of("account status change", "credential-version increment", "refresh-token family revocation", "JWT blacklist/session revocation", "device-trust revocation"),
                List.of("human access tokens", "refresh sessions", "device trust", "company membership", "machine credentials", "service-to-service callers", "WebSocket and background work"),
                false,
                "NO_GO: lifecycle authority and distributed revocation propagation are not proven across every service, worker, WebSocket, tenant and machine-credential boundary.");
    }

    public List<IdentityLifecycleGovernanceDtos.Implementation> implementations() {
        return List.of(
                new IdentityLifecycleGovernanceDtos.Implementation("User", "active/deleted/status/account-expiry identity state and enabled calculation", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/entity/User.java"),
                new IdentityLifecycleGovernanceDtos.Implementation("JwtAuthenticationFilter", "rejects disabled identities, stale credential versions, blacklisted tokens and revoked sessions", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/security/JwtAuthenticationFilter.java"),
                new IdentityLifecycleGovernanceDtos.Implementation("RefreshTokenServiceImpl", "revokes refresh families on replay, inactive account, password/security events and logout", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/service/impl/RefreshTokenServiceImpl.java"),
                new IdentityLifecycleGovernanceDtos.Implementation("TokenBlacklistStore / RedisTokenBlacklistStore", "access-token, session and user revocation state with Redis-backed store", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/service/RedisTokenBlacklistStore.java"),
                new IdentityLifecycleGovernanceDtos.Implementation("TwoFactorServiceImpl and password flows", "security changes increment credential version and revoke existing refresh credentials", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/service/impl/TwoFactorServiceImpl.java"));
    }

    public IdentityLifecycleGovernanceDtos.Readiness readiness() {
        return new IdentityLifecycleGovernanceDtos.Readiness(
                "NO_GO",
                List.of("disabled/deleted/expired users are rejected by core identity checks", "credential-version invalidation exists", "refresh credentials are revoked on several security lifecycle events", "Redis and in-memory blacklist implementations are separated"),
                List.of("single canonical lifecycle writer", "cross-service revocation propagation", "machine credential and API-key revocation parity", "company membership and tenant-wide restriction propagation", "WebSocket/background/queued-work revalidation"),
                List.of("PostgreSQL runtime state and migration parity", "Redis outage and recovery behavior", "distributed ordering and delivery guarantees", "administrative lifecycle authorization and approval evidence", "security notification delivery and audit completeness"));
    }
}
