package com.hyrrapp.modules.support.department.entity;

import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_departments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_support_dept_id", columnNames = {"department_id"}),
                @UniqueConstraint(name = "uk_support_dept_code", columnNames = {"code"}),
                @UniqueConstraint(name = "uk_support_dept_name_scope", columnNames = {"name", "scope_type", "scope_id"})
        },
        indexes = {
                @Index(name = "idx_sd_dept_id", columnList = "department_id"),
                @Index(name = "idx_sd_code", columnList = "code"),
                @Index(name = "idx_sd_status", columnList = "status"),
                @Index(name = "idx_sd_scope", columnList = "scope_type, scope_id"),
                @Index(name = "idx_sd_parent", columnList = "parent_department_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDepartmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "department_id", nullable = false, unique = true, length = 64)
    private String departmentId;

    @Column(name = "code", nullable = false, unique = true, length = 64)
    private String code;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "parent_department_id", length = 64)
    private String parentDepartmentId;

    @Column(name = "manager_user_id")
    private Long managerUserId;

    @Column(name = "manager_email", length = 128)
    private String managerEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 32)
    private SupportScopeType scopeType;

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "updated_by", nullable = false, length = 128)
    private String updatedBy;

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

