package com.hyrrapp.modules.support.chat.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_chat_messages", uniqueConstraints = {
        @UniqueConstraint(name = "uk_chat_message_public_id", columnNames = "message_id"),
        @UniqueConstraint(name = "uk_chat_message_idempotency", columnNames = {"chat_session_id", "client_idempotency_key"})
}, indexes = @Index(name = "idx_chat_message_session_sent", columnList = "chat_session_id, sent_at, id"))
@Getter @Setter @NoArgsConstructor
public class SupportChatMessageEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "message_id", nullable = false, length = 80) private String messageId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chat_session_id", nullable = false, foreignKey = @ForeignKey(name = "fk_chat_message_session"))
    private SupportChatSessionEntity session;
    @Column(name = "sender_user_id") private Long senderUserId;
    @Column(name = "sender_email", length = 255) private String senderEmail;
    @Column(name = "sender_name", length = 200) private String senderName;
    @Column(name = "sender_role", length = 80) private String senderRole;
    @Column(name = "sender_type", nullable = false, length = 20) private String senderType;
    @Column(name = "content", nullable = false, columnDefinition = "text") private String content;
    @Column(name = "delivery_status", nullable = false, length = 20) private String deliveryStatus;
    @Column(name = "client_idempotency_key", length = 128) private String clientIdempotencyKey;
    @Column(name = "sent_at", nullable = false, updatable = false) private Instant sentAt;
}
