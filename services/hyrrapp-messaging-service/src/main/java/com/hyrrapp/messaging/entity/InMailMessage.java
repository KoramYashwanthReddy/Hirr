package com.hyrrapp.messaging.entity;

import com.hyrrapp.messaging.domain.InMailStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "inmail_messages",
        indexes = {
                @Index(name = "idx_inmail_sender", columnList = "sender_id"),
                @Index(name = "idx_inmail_recipient", columnList = "recipient_id"),
                @Index(name = "idx_inmail_status", columnList = "status"),
                @Index(name = "idx_inmail_expires", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InMailMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false)
    private Long conversationId;

    @Column(name = "message_id", nullable = false)
    private Long messageId;

    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private InMailStatus status = InMailStatus.PENDING;

    @Column(name = "response_note", length = 500)
    private String responseNote;

    @Builder.Default
    @Column(name = "credit_refunded", nullable = false)
    private boolean creditRefunded = false;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (expiresAt == null) {
            expiresAt = createdAt.plusDays(14);
        }
    }
}
