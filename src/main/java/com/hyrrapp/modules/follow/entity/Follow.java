package com.hyrrapp.modules.follow.entity;

import com.hyrrapp.modules.follow.domain.ProfileType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "follows",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_follower_target", columnNames = {"follower_type", "follower_id", "target_type", "target_id"})
        },
        indexes = {
                @Index(name = "idx_follows_follower", columnList = "follower_type, follower_id"),
                @Index(name = "idx_follows_target", columnList = "target_type, target_id"),
                @Index(name = "idx_follows_lookup", columnList = "follower_type, follower_id, target_type, target_id"),
                @Index(name = "idx_follows_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Follow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "follower_type", nullable = false, length = 20)
    @Builder.Default
    private ProfileType followerType = ProfileType.USER;

    @Column(name = "follower_id", nullable = false)
    private Long followerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private TargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (followerType == null) {
            followerType = ProfileType.USER;
        }
        validateRelationship();
    }

    @PreUpdate
    protected void onUpdate() {
        validateRelationship();
    }

    private void validateRelationship() {
        if (followerType != null && targetType != null
                && followerType.name().equals(targetType.name())
                && followerId != null && followerId.equals(targetId)) {
            throw new IllegalStateException("Self-following is prohibited: " + followerType + ":" + followerId + " cannot follow itself");
        }
    }
}

