package com.hyrrapp.identity.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Writes registration provisioning into the existing shared outbox, only when explicitly enabled. */
@Component
@RequiredArgsConstructor
public class IdentityRegistrationOutboxWriter {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Value("${hyrrapp.identity.registration-outbox-enabled:false}")
    private boolean enabled;

    @Value("${hyrrapp.identity.authoritative-write-enabled:false}")
    private boolean authoritativeWriter;

    @Value("${hyrrapp.identity.require-registration-outbox:true}")
    private boolean requireOutbox;

    public boolean registrationProvisioningReady() {
        return !authoritativeWriter || !requireOutbox || enabled;
    }

    public void profileInitializationRequested(Long userId, String firstName, String lastName, String email) {
        if (!enabled) return;
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Registration outbox write requires the identity registration transaction");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("firstName", firstName);
        payload.put("lastName", lastName);
        payload.put("email", email);
        try {
            LocalDateTime now = LocalDateTime.now();
            jdbcTemplate.update("""
                    INSERT INTO outbox_events
                    (event_id, event_type, aggregate_type, aggregate_id, user_id, payload, status,
                     attempt_count, available_at, occurred_at, created_at, updated_at)
                    VALUES (?, 'PROFILE_INITIALIZATION_REQUESTED', 'USER', ?, ?, ?, 'PENDING', 0, ?, ?, ?, ?)
                    ON CONFLICT (event_id) DO NOTHING
                    """, "identity-profile-init:user:" + userId, userId, userId,
                    objectMapper.writeValueAsString(payload), now, now, now, now);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize profile initialization event", ex);
        }
    }
}
