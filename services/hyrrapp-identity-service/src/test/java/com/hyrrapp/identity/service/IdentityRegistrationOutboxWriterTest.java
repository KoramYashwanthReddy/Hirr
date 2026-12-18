package com.hyrrapp.identity.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IdentityRegistrationOutboxWriterTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final IdentityRegistrationOutboxWriter writer = new IdentityRegistrationOutboxWriter(jdbc, new ObjectMapper());

    @AfterEach
    void cleanupTransactionFlag() {
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Test
    void defaultOffDoesNotTouchSharedOutbox() {
        writer.profileInitializationRequested(42L, "Ada", "Lovelace", "ada@example.test");
        verifyNoInteractions(jdbc);
    }

    @Test
    void authoritativeRegistrationFailsClosedWhenOutboxIsRequiredButDisabled() {
        ReflectionTestUtils.setField(writer, "authoritativeWriter", true);
        ReflectionTestUtils.setField(writer, "requireOutbox", true);
        assertFalse(writer.registrationProvisioningReady());
        verifyNoInteractions(jdbc);
    }

    @Test
    void enabledWriterRequiresRegistrationTransaction() {
        ReflectionTestUtils.setField(writer, "enabled", true);
        assertThrows(IllegalStateException.class,
                () -> writer.profileInitializationRequested(42L, "Ada", "Lovelace", "ada@example.test"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void enabledWriterUsesDeterministicIdempotencyKeyAndExistingOutbox() {
        ReflectionTestUtils.setField(writer, "enabled", true);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        writer.profileInitializationRequested(42L, "Ada", "Lovelace", "ada@example.test");

        verify(jdbc).update(contains("INSERT INTO outbox_events"), eq("identity-profile-init:user:42"),
                eq(42L), eq(42L), eq("{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\",\"email\":\"ada@example.test\"}"),
                any(LocalDateTime.class), any(LocalDateTime.class), any(LocalDateTime.class), any(LocalDateTime.class));
    }
}
