package com.hyrrapp.modules.recommendation.entity;

import com.hyrrapp.modules.recommendation.enums.LearningObjectiveStatus;
import com.hyrrapp.modules.recommendation.enums.SkillPriority;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent user learning objective tracking skill acquisition milestones.
 */
@Entity
@Table(
        name = "user_learning_objectives",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_user_learning_obj_user_skill_role", columnNames = {"user_id", "skill_name", "target_role"})
        },
        indexes = {
                @Index(name = "idx_user_learning_obj_user_status", columnList = "user_id, status"),
                @Index(name = "idx_user_learning_obj_skill", columnList = "skill_name")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserLearningObjective {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "skill_id")
    private Long skillId;

    @Column(name = "skill_name", nullable = false, length = 100)
    private String skillName;

    @Column(name = "target_role", length = 150)
    private String targetRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private LearningObjectiveStatus status = LearningObjectiveStatus.PLANNED;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    @Builder.Default
    private SkillPriority priority = SkillPriority.HIGH;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "target_completion_date")
    private LocalDateTime targetCompletionDate;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = LearningObjectiveStatus.PLANNED;
        }
        if (this.priority == null) {
            this.priority = SkillPriority.HIGH;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
