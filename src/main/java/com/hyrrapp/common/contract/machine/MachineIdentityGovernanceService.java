package com.hyrrapp.common.contract.machine;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MachineIdentityGovernanceService {
    public MachineIdentityGovernanceDtos.Policy policy() {
        return new MachineIdentityGovernanceDtos.Policy(
                "1.0",
                List.of("SERVICE_WORKLOAD", "BACKGROUND_WORKER", "SCHEDULED_TASK", "INTEGRATION_CLIENT"),
                List.of("short-lived service JWT", "legacy internal service key", "internal HMAC primitive", "mTLS-compatible boundary (not activated)"),
                List.of("separate human and machine principals", "service-specific issuer and audience", "explicit caller-to-receiver authorization", "tenant context validation", "delegated user context separation", "secret non-disclosure"),
                false,
                "NO_GO: machine identity authority, credential lifecycle persistence, cross-service trust parity and runtime service authentication remain unverified.");
    }

    public List<MachineIdentityGovernanceDtos.Implementation> implementations() {
        return List.of(
                new MachineIdentityGovernanceDtos.Implementation("JwtTokenProvider", "short-lived SERVICE_ACCESS JWT with service issuer, audience, scopes and internal-service role", "core service-token signing and validation", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/security/JwtTokenProvider.java"),
                new MachineIdentityGovernanceDtos.Implementation("InternalServiceAuthorizer", "caller-to-receiver method/path authorization matrix", "application-level service authorization", "IMPLEMENTED_UNVERIFIED", "services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceAuthorizer.java"),
                new MachineIdentityGovernanceDtos.Implementation("InternalServiceAuthenticationToken", "separate machine principal and optional delegated user context", "Spring Security authentication context", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/common/communication/InternalServiceAuthenticationToken.java"),
                new MachineIdentityGovernanceDtos.Implementation("Service-specific Internal*AuthFilter classes", "legacy shared-key authentication for extracted services", "service-local header secret filters", "LEGACY_COMPATIBILITY_UNVERIFIED", "services/*/src/main/java/**/security/Internal*AuthFilter.java"),
                new MachineIdentityGovernanceDtos.Implementation("InternalHmacSigner", "timestamp, nonce and signature primitives for internal requests", "shared-secret request signing", "AVAILABLE_UNVERIFIED", "services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java"));
    }

    public MachineIdentityGovernanceDtos.Readiness readiness() {
        return new MachineIdentityGovernanceDtos.Readiness(
                "NO_GO",
                List.of("human and machine token purposes are represented separately", "service JWT lifetime is capped at five minutes", "gateway strips untrusted internal headers", "caller authorization matrix fails closed for unknown callers"),
                List.of("canonical machine identity authority", "service-account registration and ownership", "credential rotation and distributed revocation", "mTLS or workload-federation activation", "uniform cross-service audience and tenant validation"),
                List.of("live service topology and enabled profiles", "secret-manager and production credential state", "service-to-service integration tests across all services", "machine authentication event and notification delivery", "administrative mutation authorization and approval evidence"));
    }
}
