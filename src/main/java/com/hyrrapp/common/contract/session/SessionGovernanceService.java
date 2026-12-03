package com.hyrrapp.common.contract.session;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SessionGovernanceService {
    public SessionGovernanceDtos.Policy policy() {
        return new SessionGovernanceDtos.Policy(
                "1.0",
                "UUID session identifier carried as JWT sid and refresh-token session_id; client ownership is never trusted",
                List.of("ACTIVE", "ROTATED", "REVOKED", "EXPIRED", "COMPROMISED"),
                List.of("hashed refresh secret", "pessimistic rotation lock", "successor linkage", "replay containment",
                        "session-family revocation", "credential-version invalidation", "HttpOnly refresh cookie"),
                List.of("PostgreSQL refresh-token authority", "Redis access-token/session blacklist", "JWT sid validation"),
                false,
                "NO_GO: cross-service session validation, Redis failure behavior, idle/absolute timeout enforcement and runtime authorization evidence remain unverified.");
    }

    public List<SessionGovernanceDtos.Implementation> implementations() {
        return List.of(
                new SessionGovernanceDtos.Implementation("RefreshTokenServiceImpl", "hashed issuance, row-locked rotation, replay containment and family revocation", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/service/impl/RefreshTokenServiceImpl.java"),
                new SessionGovernanceDtos.Implementation("UserSessionServiceImpl", "owned session listing, individual revocation, logout and other-session revocation", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/service/impl/UserSessionServiceImpl.java"),
                new SessionGovernanceDtos.Implementation("JwtAuthenticationFilter", "access-token sid and credential-version checks", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/security/JwtAuthenticationFilter.java"),
                new SessionGovernanceDtos.Implementation("RefreshTokenCookieAdvice", "browser refresh credential delivery through HttpOnly cookie", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/security/RefreshTokenCookieAdvice.java"),
                new SessionGovernanceDtos.Implementation("TokenBlacklistService", "access-token and legacy-session invalidation boundary", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/service/TokenBlacklistService.java"));
    }

    public SessionGovernanceDtos.Readiness readiness() {
        return new SessionGovernanceDtos.Readiness(
                "NO_GO",
                List.of("refresh secrets are hashed at rest", "rotation is serialized by a database row lock", "rotated-token replay revokes the user's active refresh tokens", "session ownership is derived server-side"),
                List.of("production session authority activation", "cross-service and WebSocket session parity", "idle and absolute timeout runtime proof", "Redis distributed invalidation proof"),
                List.of("PostgreSQL migration/runtime state", "multi-node refresh race tests", "administrative session termination authorization and approval evidence", "security notification delivery"));
    }
}
