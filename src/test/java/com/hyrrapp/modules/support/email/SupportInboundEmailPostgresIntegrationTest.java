package com.hyrrapp.modules.support.email;

import com.hyrrapp.common.persistence.PostgresIdempotentInsert;
import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import com.hyrrapp.modules.support.email.persistence.entity.SupportInboundEmailEventEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SupportInboundEmailPostgresIntegrationTest {
    private JdbcTemplate jdbc;
    private PostgresIdempotentInsert inserts;
    private boolean postgresAvailable;

    @BeforeAll
    void initializeIsolatedPostgres() {
        postgresAvailable = PostgresTestEnvironment.isAvailable();
        if (!postgresAvailable) return;
        jdbc = PostgresTestEnvironment.getJdbcTemplate();
        PostgresTestEnvironment.ensureBaseSchema();
        PostgresTestEnvironment.applyMigrationScripts("db/manual/V296_9__persist_support_inbound_email_idempotency.sql");
        inserts = new PostgresIdempotentInsert(jdbc);
    }

    @BeforeEach
    void requireIsolatedPostgres() {
        PostgresTestEnvironment.checkAvailability();
        assumeTrue(postgresAvailable, PostgresTestEnvironment.getSkipReason());
    }

    @Test
    void postgresConflictArbiterRejectsDuplicateMessageAndProviderEventAcrossClaims() {
        String messageId = "<" + UUID.randomUUID() + "@sender.invalid>";
        String providerEventId = "evt-" + UUID.randomUUID();

        PostgresIdempotentInsert.InsertResult first = inserts.supportInboundEmail(event(messageId, providerEventId));
        PostgresIdempotentInsert.InsertResult sameMessage = inserts.supportInboundEmail(
                event(messageId, "evt-" + UUID.randomUUID()));
        PostgresIdempotentInsert.InsertResult sameProviderEvent = inserts.supportInboundEmail(
                event("<" + UUID.randomUUID() + "@sender.invalid>", providerEventId));

        assertTrue(first.handled());
        assertTrue(first.insertedId().isPresent());
        assertTrue(sameMessage.handled());
        assertTrue(sameMessage.insertedId().isEmpty());
        assertTrue(sameProviderEvent.handled());
        assertTrue(sameProviderEvent.insertedId().isEmpty());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM support_inbound_email_events WHERE message_id = ?",
                Integer.class, messageId));
    }

    private SupportInboundEmailEventEntity event(String messageId, String providerEventId) {
        SupportInboundEmailEventEntity event = new SupportInboundEmailEventEntity();
        event.setMessageId(messageId);
        event.setProviderEventId(providerEventId);
        event.setProcessingStatus("PROCESSING");
        event.setReceivedAt(Instant.now());
        return event;
    }
}
