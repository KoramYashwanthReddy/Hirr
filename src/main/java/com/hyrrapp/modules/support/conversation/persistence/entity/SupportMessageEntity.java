package com.hyrrapp.modules.support.conversation.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_messages", uniqueConstraints = {
        @UniqueConstraint(name = "uk_support_message_public_id", columnNames = "message_id"),
        @UniqueConstraint(name = "uk_support_message_idempotency", columnNames = {"conversation_id", "client_idempotency_key"})
}, indexes = @Index(name = "idx_support_message_conversation_created", columnList = "conversation_id, created_at, id"))
@Getter @Setter @NoArgsConstructor
public class SupportMessageEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "message_id", nullable = false, length = 80) private String messageId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false, foreignKey = @ForeignKey(name = "fk_support_message_conversation"))
    private SupportConversationEntity conversation;
    @Column(name = "ticket_reference", nullable = false, length = 40) private String ticketReference;
    @Column(name = "sender_user_id") private Long senderUserId;
    @Column(name = "sender_email", length = 255) private String senderEmail;
    @Column(name = "sender_name", length = 200) private String senderName;
    @Column(name = "sender_role", length = 80) private String senderRole;
    @Column(name = "sender_type", nullable = false, length = 20) private String senderType;
    @Column(name = "content", nullable = false, columnDefinition = "text") private String content;
    @Column(name = "visibility", nullable = false, length = 20) private String visibility;
    @Column(name = "company_id", length = 100) private String companyId;
    @Column(name = "is_edited", nullable = false) private boolean edited;
    @Column(name = "edited_at") private Instant editedAt;
    @Column(name = "client_idempotency_key", length = 128) private String clientIdempotencyKey;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(name = "version", nullable = false) private Long version;
}
