package com.hyrrapp.modules.support.team.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_team_memberships",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_support_team_membership_id", columnNames = {"membership_id"}),
                @UniqueConstraint(name = "uk_support_team_member", columnNames = {"team_id", "user_id"})
        },
        indexes = {
                @Index(name = "idx_stm_membership_id", columnList = "membership_id"),
                @Index(name = "idx_stm_team_id", columnList = "team_id"),
                @Index(name = "idx_stm_user_id", columnList = "user_id"),
                @Index(name = "idx_stm_status", columnList = "status"),
                @Index(name = "idx_stm_status_expiry", columnList = "status, expires_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTeamMembershipEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "membership_id", nullable = false, unique = true, length = 64)
    private String membershipId;

    @Column(name = "team_id", nullable = false, length = 64)
    private String teamId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", nullable = false, length = 128)
    private String userEmail;

    @Column(name = "team_role", nullable = false, length = 32)
    private String teamRole;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "added_by", nullable = false, length = 128)
    private String addedBy;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

