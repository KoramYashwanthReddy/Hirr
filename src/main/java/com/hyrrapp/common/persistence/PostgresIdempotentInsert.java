package com.hyrrapp.common.persistence;

import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.support.email.persistence.entity.SupportInboundEmailEventEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.util.OptionalLong;

/** Uses PostgreSQL's conflict arbiter without aborting the caller's transaction. */
@Component
@RequiredArgsConstructor
public class PostgresIdempotentInsert {
    private final JdbcTemplate jdbcTemplate;

    private volatile Boolean isPostgresCached;

    public InsertResult notification(Notification notification) {
        if (notification.getIdempotencyKey() == null || notification.getIdempotencyKey().isBlank()
                || !isPostgres()) {
            return InsertResult.unsupported();
        }
        return insert("""
                INSERT INTO notifications
                    (user_id, type, title, message, status, related_resource_type,
                     related_resource_id, idempotency_key, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
                RETURNING id
                """, notification.getUser() == null ? null : notification.getUser().getId(),
                notification.getType() == null ? null : notification.getType().name(),
                notification.getTitle(), notification.getMessage(),
                notification.getStatus() == null ? null : notification.getStatus().name(),
                notification.getRelatedResourceType() == null ? null : notification.getRelatedResourceType().name(),
                notification.getRelatedResourceId(), notification.getIdempotencyKey());
    }

    public InsertResult email(EmailMessage email) {
        if (email.getIdempotencyKey() == null || email.getIdempotencyKey().isBlank() || !isPostgres()) {
            return InsertResult.unsupported();
        }
        return insert("""
                INSERT INTO email_messages
                    (user_id, email_type, recipient_email, recipient_name, subject, template_code,
                     rendered_body, status, attempt_count, related_resource_type, related_resource_id,
                     idempotency_key, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
                RETURNING id
                """, email.getUser() == null ? null : email.getUser().getId(),
                email.getEmailType() == null ? null : email.getEmailType().name(),
                email.getRecipientEmail(), email.getRecipientName(), email.getSubject(), email.getTemplateCode(),
                email.getRenderedBody(), email.getStatus() == null ? null : email.getStatus().name(), email.getAttemptCount(),
                email.getRelatedResourceType(), email.getRelatedResourceId(), email.getIdempotencyKey());
    }

    public InsertResult supportInboundEmail(SupportInboundEmailEventEntity event) {
        if (event.getMessageId() == null || event.getMessageId().isBlank() || !isPostgres()) {
            return InsertResult.unsupported();
        }
        return insert("""
                INSERT INTO support_inbound_email_events
                    (message_id, provider_event_id, ticket_reference, processing_status, received_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                RETURNING id
                """, event.getMessageId(), event.getProviderEventId(), event.getTicketReference(),
                event.getProcessingStatus(), event.getReceivedAt());
    }

    private InsertResult insert(String sql, Object... args) {
        Long id = jdbcTemplate.query(sql, (ResultSet rs) -> rs.next() ? rs.getLong(1) : null, args);
        return new InsertResult(true, id == null ? OptionalLong.empty() : OptionalLong.of(id));
    }

    private boolean isPostgres() {
        Boolean cached = isPostgresCached;
        if (cached != null) {
            return cached;
        }
        try {
            boolean result = Boolean.TRUE.equals(jdbcTemplate.execute(
                    (ConnectionCallback<Boolean>) connection -> "PostgreSQL".equalsIgnoreCase(
                            connection.getMetaData().getDatabaseProductName())));
            this.isPostgresCached = result;
            return result;
        } catch (Exception e) {
            return false;
        }
    }

    public record InsertResult(boolean handled, OptionalLong insertedId) {
        static InsertResult unsupported() {
            return new InsertResult(false, OptionalLong.empty());
        }
    }
}
