package com.hyrrapp.common.contract.jwt;

import com.hyrrapp.config.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class JwtGovernanceService {
    private final JwtProperties properties;

    public JwtGovernanceDtos.Policy policy() {
        String issuer = nonBlank(properties.getIssuer(), "hyrrapp");
        String audience = nonBlank(properties.getAudience(), "hyrrapp-api");
        return new JwtGovernanceDtos.Policy("1.0", List.of("HS256", "HS384", "HS512"),
                List.of(issuer, nonBlank(properties.getServiceIssuer(), "hyrrapp-service")),
                List.of(audience, nonBlank(properties.getServiceAudience(), "hyrrapp-internal")),
                List.of("USER_ACCESS", "SERVICE_ACCESS"),
                List.of("iss", "sub", "aud", "iat", "exp", "typ"), false,
                "Phase 01 is NO_GO; signing-key rotation and production trust activation remain blocked pending Modules 05-06 verification.");
    }

    public List<JwtGovernanceDtos.Implementation> implementations() {
        return List.of(
                new JwtGovernanceDtos.Implementation("core JwtTokenProvider", "user and service token issuance plus validation", properties.getIssuer(), properties.getAudience(), "existing username subject with userId claim", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/security/JwtTokenProvider.java"),
                new JwtGovernanceDtos.Implementation("gateway GatewayJwtValidator", "perimeter signature, issuer, audience and algorithm validation", properties.getIssuer(), properties.getAudience(), "gateway principal from subject and userId", "IMPLEMENTED_UNVERIFIED", "services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayJwtValidator.java"),
                new JwtGovernanceDtos.Implementation("core JwtAuthenticationFilter", "Bearer extraction, token validation, session and credential-version checks", properties.getIssuer(), properties.getAudience(), "resolved through existing UserDetailsService", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/security/JwtAuthenticationFilter.java"));
    }

    private String nonBlank(String value, String fallback) { return value == null || value.isBlank() ? fallback : value; }
}
