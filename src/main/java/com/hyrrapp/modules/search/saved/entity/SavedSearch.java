package com.hyrrapp.modules.search.saved.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Authoritative entity for saved search criteria and automated search alert configurations (Module 72).
 */
@Entity
@Table(
        name = "search_saved_searches",
        indexes = {
                @Index(name = "idx_saved_searches_owner_domain", columnList = "owner_user_id, domain"),
                @Index(name = "idx_saved_searches_alert_status", columnList = "alert_enabled, status, next_execution_at"),
                @Index(name = "idx_saved_searches_tenant", columnList = "tenant_id, owner_user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavedSearch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "search_id", nullable = false, unique = true, length = 64)
    private String searchId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Builder.Default
    @Column(name = "domain", nullable = false, length = 50)
    private String domain = "JOB";

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Builder.Default
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 0L;

    @Column(name = "query_text", length = 500)
    private String queryText;

    @Column(name = "query_definition_json", nullable = false, columnDefinition = "TEXT")
    private String queryDefinitionJson;

    @Builder.Default
    @Column(name = "schema_version", nullable = false)
    private Integer schemaVersion = 1;

    @Builder.Default
    @Column(name = "alert_enabled", nullable = false)
    private Boolean alertEnabled = false;

    @Builder.Default
    @Column(name = "alert_frequency", nullable = false, length = 50)
    private String alertFrequency = "DAILY"; // EVERY_15_MINUTES, HOURLY, DAILY, WEEKLY

    @Builder.Default
    @Column(name = "notification_channel", nullable = false, length = 50)
    private String notificationChannel = "IN_APP_AND_EMAIL"; // IN_APP_AND_EMAIL, IN_APP_ONLY, EMAIL_ONLY

    @Builder.Default
    @Column(name = "status", nullable = false, length = 50)
    private String status = "ACTIVE"; // ACTIVE, PAUSED, DISABLED

    @Column(name = "last_executed_at")
    private LocalDateTime lastExecutedAt;

    @Column(name = "last_notified_at")
    private LocalDateTime lastNotifiedAt;

    @Column(name = "next_execution_at")
    private LocalDateTime nextExecutionAt;

    @Builder.Default
    @Column(name = "last_result_count", nullable = false)
    private Integer lastResultCount = 0;

    @Builder.Default
    @Column(name = "last_new_result_count", nullable = false)
    private Integer lastNewResultCount = 0;

    @Builder.Default
    @Column(name = "execution_count", nullable = false)
    private Integer executionCount = 0;

    @Builder.Default
    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
        if (this.searchId == null || this.searchId.isBlank()) {
            this.searchId = "ss_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

