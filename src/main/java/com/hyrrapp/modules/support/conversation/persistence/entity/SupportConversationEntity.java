package com.hyrrapp.modules.support.conversation.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_conversations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_support_conversation_public_id", columnNames = "conversation_id"),
        @UniqueConstraint(name = "uk_support_conversation_ticket", columnNames = "ticket_reference")
}, indexes = @Index(name = "idx_support_conversation_company_updated", columnList = "company_id, updated_at"))
@Getter @Setter @NoArgsConstructor
public class SupportConversationEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "conversation_id", nullable = false, length = 100) private String conversationId;
    @Column(name = "ticket_reference", nullable = false, length = 40) private String ticketReference;
    @Column(name = "status", nullable = false, length = 20) private String status;
    @Column(name = "company_id", length = 100) private String companyId;
    @Column(name = "message_count", nullable = false) private int messageCount;
    @Column(name = "last_message_at") private Instant lastMessageAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(name = "version", nullable = false) private Long version;
}
