package com.hyrrapp.messaging.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "message_read_receipts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_msg_receipt", columnNames = {"message_id", "user_id"})
        },
        indexes = {
                @Index(name = "idx_receipt_msg", columnList = "message_id"),
                @Index(name = "idx_receipt_user", columnList = "user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageReadReceipt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false)
    private Long messageId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "read_at", nullable = false)
    private LocalDateTime readAt;

    @PrePersist
    public void prePersist() {
        if (readAt == null) {
            readAt = LocalDateTime.now();
        }
    }
}
