package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_message_read_states",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_verif_read_conv_user", columnNames = {"conversation_id", "user_id"})
        },
        indexes = {
                @Index(name = "idx_verif_read_user", columnList = "user_id"),
                @Index(name = "idx_verif_read_conv", columnList = "conversation_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationMessageReadState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private VerificationConversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "last_read_message_id")
    private Long lastReadMessageId;

    @Column(name = "last_read_at", nullable = false)
    private LocalDateTime lastReadAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        if (this.lastReadAt == null) {
            this.lastReadAt = LocalDateTime.now();
        }
    }
}
