package com.hyrrapp.identity.service;

import com.hyrrapp.common.communication.InternalRestClientFactory;
import com.hyrrapp.common.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Delegates required-SSO policy to the authoritative monolith. Failures stop OAuth login. */
@Component
@RequiredArgsConstructor
public class IdentityEnterpriseSsoPolicyClient {
    private final InternalRestClientFactory clients;

    public boolean isRequired(String email) {
        if (email == null || email.isBlank()) return false;
        try {
            var response = clients.createClient("monolith").post()
                    .uri("/internal/v1/auth/policy/sso-required")
                    .body(java.util.Map.of("email", email))
                    .retrieve().body(java.util.Map.class);
            Object data = response == null ? null : response.get("data");
            if (!(data instanceof Boolean required)) throw new IllegalStateException("Policy response was malformed");
            return required;
        } catch (RuntimeException ex) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Enterprise sign-in policy is temporarily unavailable", ex);
        }
    }
}
