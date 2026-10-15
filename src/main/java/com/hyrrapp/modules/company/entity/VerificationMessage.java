package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_messages",
        indexes = {
                @Index(name = "idx_verif_msg_conv_id", columnList = "conversation_id"),
                @Index(name = "idx_verif_msg_sender", columnList = "sender_user_id"),
                @Index(name = "idx_verif_msg_created", columnList = "created_at ASC"),
                @Index(name = "idx_verif_msg_conv_internal", columnList = "conversation_id, is_internal_only")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private VerificationConversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_user_id", nullable = false)
    private User senderUser;

    @Column(name = "sender_role", nullable = false, length = 50)
    private String senderRole; // COMPANY_USER, COMPLIANCE_REVIEWER, SYSTEM

    @Column(name = "sender_display_name", nullable = false, length = 150)
    private String senderDisplayName;

    @Column(name = "message_type", nullable = false, length = 50)
    @Builder.Default
    private String messageType = "MESSAGE"; // MESSAGE, CLARIFICATION_REQUEST, DEFICIENCY_NOTICE, COMPANY_RESPONSE, SUPPORT_NOTE

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "is_internal_only", nullable = false)
    @Builder.Default
    private Boolean isInternalOnly = false; // Private reviewer notes: NEVER returned to company users

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attachment_document_id")
    private VerificationDocument attachmentDocument;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "SENT"; // SENT, DELIVERED, READ

    @Column(name = "is_deleted", nullable = false)
    @Builder.Default
    private Boolean isDeleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "deleted_by_email", length = 100)
    private String deletedByEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = "SENT";
        }
        if (this.messageType == null) {
            this.messageType = "MESSAGE";
        }
        if (this.isInternalOnly == null) {
            this.isInternalOnly = false;
        }
    }
}
