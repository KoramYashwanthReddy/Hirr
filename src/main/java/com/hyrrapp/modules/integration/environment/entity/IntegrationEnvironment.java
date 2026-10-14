package com.hyrrapp.modules.integration.environment.entity;

import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_environments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_integ_env_scope_key", columnNames = {"scope", "company_id", "user_id", "env_key"})
        },
        indexes = {
                @Index(name = "idx_integ_env_scope_company", columnList = "scope, company_id"),
                @Index(name = "idx_integ_env_scope_user", columnList = "scope, user_id"),
                @Index(name = "idx_integ_env_status", columnList = "status"),
                @Index(name = "idx_integ_env_order", columnList = "order_index")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationEnvironment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "env_key", nullable = false, length = 50)
    private String envKey;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "environment_type", nullable = false, length = 30)
    @Builder.Default
    private EnvironmentType environmentType = EnvironmentType.DEVELOPMENT;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private EnvironmentLifecycleStatus status = EnvironmentLifecycleStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    @Builder.Default
    private IntegrationScope scope = IntegrationScope.COMPANY;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "order_index", nullable = false)
    @Builder.Default
    private Integer orderIndex = 0;

    @Column(name = "is_production", nullable = false)
    @Builder.Default
    private boolean isProduction = false;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.status == null) {
            this.status = EnvironmentLifecycleStatus.ACTIVE;
        }
        if (this.environmentType == null) {
            this.environmentType = EnvironmentType.DEVELOPMENT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
