package com.hyrrapp.modules.support.discovery.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Optional;

@Component("supportInternalServiceEndpointResolver")
public class InternalServiceEndpointResolver {

    @Value("${hyrrapp.services.endpoints.support-core:in-process}")
    private String supportCoreEndpoint = "in-process";

    @Value("${hyrrapp.services.endpoints.trust-safety:http://localhost:8081}")
    private String trustSafetyEndpoint = "http://localhost:8081";

    @Value("${hyrrapp.services.endpoints.support-ai:http://localhost:8082}")
    private String supportAiEndpoint = "http://localhost:8082";

    public Optional<String> resolveEndpoint(String serviceId) {
        if (serviceId == null) {
            return Optional.empty();
        }
        return switch (serviceId.trim().toUpperCase()) {
            case "PRJ-HYRRAPP-CORE", "SVC-AUTH-IDENTITY", "SVC-COMPANY-ORG", "SVC-BILLING-FINANCE",
                 "MOD-SUPPORT-AUDIT", "MOD-SUPPORT-REQUIREMENTS", "MOD-SUPPORT-ARCHITECTURE",
                 "MOD-SUPPORT-MATRIX", "MOD-SUPPORT-GOVERNANCE", "MOD-SUPPORT-BUILD",
                 "MOD-SUPPORT-CONFIG", "MOD-SUPPORT-DISCOVERY" -> Optional.of("in-process");
            case "SVC-SUPPORT-CORE" -> Optional.ofNullable(supportCoreEndpoint);
            case "SVC-TRUST-SAFETY" -> Optional.ofNullable(trustSafetyEndpoint);
            case "SVC-SUPPORT-AI" -> Optional.ofNullable(supportAiEndpoint);
            default -> Optional.empty(); // Reject unknown service to prevent arbitrary URL resolution
        };
    }

    public boolean isValidUrl(String address) {
        if ("in-process".equalsIgnoreCase(address)) {
            return true;
        }
        try {
            URI uri = URI.create(address);
            String scheme = uri.getScheme();
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        } catch (Exception e) {
            return false;
        }
    }
}
