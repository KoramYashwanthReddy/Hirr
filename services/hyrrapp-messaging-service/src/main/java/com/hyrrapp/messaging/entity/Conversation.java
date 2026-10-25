package com.hyrrapp.messaging.entity;

import com.hyrrapp.messaging.domain.ConversationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "conversations",
        indexes = {
                @Index(name = "idx_conv_type", columnList = "type"),
                @Index(name = "idx_conv_creator", columnList = "creator_id"),
                @Index(name = "idx_conv_company", columnList = "company_id"),
                @Index(name = "idx_conv_last_msg_at", columnList = "last_message_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private ConversationType type;

    @Column(name = "title", length = 255)
    private String title;

    @Column(name = "creator_id", nullable = false)
    private Long creatorId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "last_message_at")
    private LocalDateTime lastMessageAt;

    @Column(name = "last_message_preview", length = 500)
    private String lastMessagePreview;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = createdAt;
        }
        if (lastMessageAt == null) {
            lastMessageAt = createdAt;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
