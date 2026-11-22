package com.hyrrapp.modules.support.chat.persistence.entity;

import com.hyrrapp.modules.support.chat.dto.ChatSessionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_chat_sessions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_chat_session_public_id", columnNames = "session_id"),
        @UniqueConstraint(name = "uk_chat_session_customer_idempotency", columnNames = {"customer_user_id", "client_idempotency_key"})
}, indexes = {
        @Index(name = "idx_chat_session_customer_created", columnList = "customer_user_id, created_at, id"),
        @Index(name = "idx_chat_session_queue_status_created", columnList = "queue_id, status, created_at, id"),
        @Index(name = "idx_chat_session_agent_status_activity", columnList = "assigned_agent_id, status, last_activity_at")
})
@Getter @Setter @NoArgsConstructor
public class SupportChatSessionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "session_id", nullable = false, length = 40) private String sessionId;
    @Column(name = "customer_user_id", nullable = false) private Long customerId;
    @Column(name = "customer_email", nullable = false, length = 255) private String customerEmail;
    @Column(name = "customer_name", length = 200) private String customerName;
    @Column(name = "company_id", length = 100) private String companyId;
    @Column(name = "assigned_agent_id") private Long assignedAgentId;
    @Column(name = "assigned_agent_email", length = 255) private String assignedAgentEmail;
    @Column(name = "assigned_agent_name", length = 200) private String assignedAgentName;
    @Column(name = "queue_id", nullable = false, length = 100) private String queueId;
    @Column(name = "queue_name", length = 200) private String queueName;
    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false, length = 40) private ChatSessionStatus status;
    @Column(name = "subject", nullable = false, length = 255) private String subject;
    @Column(name = "initial_message", nullable = false, columnDefinition = "text") private String initialMessage;
    @Column(name = "message_count", nullable = false) private int messageCount;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "started_at") private Instant startedAt;
    @Column(name = "last_activity_at", nullable = false) private Instant lastActivityAt;
    @Column(name = "ended_at") private Instant endedAt;
    @Column(name = "end_reason", length = 100) private String endReason;
    @Column(name = "converted_ticket_reference", length = 80) private String convertedTicketReference;
    @Column(name = "converted_at") private Instant convertedAt;
    @Column(name = "client_idempotency_key", length = 128) private String clientIdempotencyKey;
    @Version @Column(name = "version", nullable = false) private long version;
}
