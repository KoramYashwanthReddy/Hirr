package com.hyrrapp.modules.support.team.entity;

import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_teams",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_support_team_id", columnNames = {"team_id"}),
                @UniqueConstraint(name = "uk_support_team_name_scope", columnNames = {"name", "scope_type", "scope_id"})
        },
        indexes = {
                @Index(name = "idx_st_team_id", columnList = "team_id"),
                @Index(name = "idx_st_department", columnList = "department"),
                @Index(name = "idx_st_scope", columnList = "scope_type, scope_id"),
                @Index(name = "idx_st_status", columnList = "status"),
                @Index(name = "idx_st_manager", columnList = "manager_user_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTeamEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false, unique = true, length = 64)
    private String teamId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "department", nullable = false, length = 64)
    private String department;

    @Column(name = "department_id", length = 64)
    private String departmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 32)
    private SupportScopeType scopeType;

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @Column(name = "manager_user_id")
    private Long managerUserId;

    @Column(name = "manager_email", length = 128)
    private String managerEmail;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

