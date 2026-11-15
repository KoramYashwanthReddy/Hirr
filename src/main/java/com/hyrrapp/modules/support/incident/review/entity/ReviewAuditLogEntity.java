package com.hyrrapp.modules.support.incident.review.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "review_audit_logs",
        indexes = {
                @Index(name = "idx_ral_review_id", columnList = "review_id"),
                @Index(name = "idx_ral_action_id", columnList = "action_id"),
                @Index(name = "idx_ral_action_type", columnList = "action_type"),
                @Index(name = "idx_ral_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id")
    private Long reviewId;

    @Column(name = "review_reference", length = 64)
    private String reviewReference;

    @Column(name = "action_id")
    private Long actionId;

    @Column(name = "action_reference", length = 64)
    private String actionReference;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "entity_type", length = 64)
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "previous_state", length = 64)
    private String previousState;

    @Column(name = "new_state", length = 64)
    private String newState;

    @Column(name = "actor_user_id", nullable = false, length = 64)
    private String actorUserId;

    @Column(name = "actor_name", length = 255)
    private String actorName;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Aliases
    public String getAction() {
        return actionType;
    }

    public void setAction(String action) {
        this.actionType = action;
    }

    public String getDetails() {
        return description;
    }

    public void setDetails(String details) {
        this.description = details;
    }

    public String getPerformedByUserId() {
        return actorUserId;
    }

    public void setPerformedByUserId(String id) {
        this.actorUserId = id;
    }

    public LocalDateTime getTimestamp() {
        return createdAt;
    }

    public void setTimestamp(LocalDateTime ts) {
        this.createdAt = ts;
    }
}
