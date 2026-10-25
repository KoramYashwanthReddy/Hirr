package com.hyrrapp.identity.client;

import com.hyrrapp.common.communication.InternalRestClientFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Resilient S2S client used by Identity Service to asynchronously/non-blockingly provision
 * new candidate profiles in Profile Service upon identity registration (Module 29).
 */
@Slf4j
@Component
public class ProfileProvisioningClient {

    private final RestClient restClient;

    public ProfileProvisioningClient(@Autowired(required = false) InternalRestClientFactory restClientFactory) {
        if (restClientFactory != null) {
            this.restClient = restClientFactory.createClient("profile");
        } else {
            this.restClient = null;
        }
    }

    public boolean provisionCandidateProfile(Long userId, String firstName, String lastName, String email) {
        if (restClient == null) {
            log.debug("ProfileProvisioningClient: restClient is null, skipping remote profile provisioning for user {}", userId);
            return false;
        }
        try {
            log.info("Sending profile initialization request to Profile Service for userId: {}", userId);
            Map<String, String> payload = Map.of(
                    "firstName", firstName != null ? firstName : "Candidate",
                    "lastName", lastName != null ? lastName : "User",
                    "email", email != null ? email : ""
            );

            restClient.post()
                    .uri("/internal/v1/profile/users/{userId}/init", userId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Successfully provisioned candidate profile in Profile Service for user {}", userId);
            return true;
        } catch (Exception ex) {
            log.warn("Profile provisioning failed for user {} (resilient fallback, no distributed tx): {}", userId, ex.getMessage());
            return false;
        }
    }
}
