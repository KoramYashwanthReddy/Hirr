package com.hyrrapp.modules.follow.entity;

import com.hyrrapp.modules.follow.domain.ProfileType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "blocks",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_blocker_blocked", columnNames = {"blocker_type", "blocker_id", "blocked_type", "blocked_id"})
        },
        indexes = {
                @Index(name = "idx_blocks_blocker", columnList = "blocker_type, blocker_id"),
                @Index(name = "idx_blocks_blocked", columnList = "blocked_type, blocked_id"),
                @Index(name = "idx_blocks_lookup", columnList = "blocker_type, blocker_id, blocked_type, blocked_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Block {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "blocker_type", nullable = false, length = 20)
    @Builder.Default
    private ProfileType blockerType = ProfileType.USER;

    @Column(name = "blocker_id", nullable = false)
    private Long blockerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "blocked_type", nullable = false, length = 20)
    @Builder.Default
    private ProfileType blockedType = ProfileType.USER;

    @Column(name = "blocked_id", nullable = false)
    private Long blockedId;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
