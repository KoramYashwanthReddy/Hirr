package com.hyrrapp.messaging.entity;

import com.hyrrapp.messaging.domain.ParticipantRole;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "conversation_participants",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_conv_participant", columnNames = {"conversation_id", "user_id"})
        },
        indexes = {
                @Index(name = "idx_conv_part_user", columnList = "user_id"),
                @Index(name = "idx_conv_part_conv", columnList = "conversation_id"),
                @Index(name = "idx_conv_part_unread", columnList = "user_id, unread_count")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversationParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false)
    private Long conversationId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Builder.Default
    @Column(name = "user_type", nullable = false, length = 30)
    private String userType = "USER";

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private ParticipantRole role = ParticipantRole.MEMBER;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @Column(name = "last_read_at")
    private LocalDateTime lastReadAt;

    @Builder.Default
    @Column(name = "unread_count", nullable = false)
    private Long unreadCount = 0L;

    @Builder.Default
    @Column(name = "is_muted", nullable = false)
    private boolean isMuted = false;

    @Builder.Default
    @Column(name = "is_archived", nullable = false)
    private boolean isArchived = false;

    @PrePersist
    public void prePersist() {
        if (joinedAt == null) {
            joinedAt = LocalDateTime.now();
        }
    }
}
