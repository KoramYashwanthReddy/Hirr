package com.hyrrapp.modules.support.manager.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_manager_saved_views",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_smsv_view_id", columnNames = {"view_id"}),
                @UniqueConstraint(name = "uk_smsv_user_name", columnNames = {"manager_user_id", "view_name"})
        },
        indexes = {
                @Index(name = "idx_smsv_view_id", columnList = "view_id"),
                @Index(name = "idx_smsv_user", columnList = "manager_user_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportManagerSavedViewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "view_id", nullable = false, unique = true, length = 64)
    private String viewId;

    @Column(name = "manager_user_id", nullable = false)
    private Long managerUserId;

    @Column(name = "view_name", nullable = false, length = 128)
    private String viewName;

    @Column(name = "department_filter", length = 64)
    private String departmentFilter;

    @Column(name = "queue_filter", length = 64)
    private String queueFilter;

    @Column(name = "priority_filter", length = 32)
    private String priorityFilter;

    @Column(name = "is_default", nullable = false)
    @Builder.Default
    private boolean isDefault = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}

