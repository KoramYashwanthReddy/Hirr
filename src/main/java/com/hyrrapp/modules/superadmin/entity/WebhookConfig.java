package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "webhook_configs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebhookConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name; // e.g. "Slack Notifications", "Zapier Pipeline Sync"

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "url", nullable = false, length = 1000)
    private String url;

    @Column(name = "events", nullable = false)
    private String events; // e.g. "user.created, job.applied, interview.scheduled"

    @Column(name = "secret_token")
    private String secretToken;

    @Column(name = "active", nullable = false)
    private Boolean active;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Version
    @Column(name = "config_version", nullable = false)
    private Integer configVersion;

    @Column(name = "last_triggered")
    private LocalDateTime lastTriggered;

    @Column(name = "last_status")
    private String lastStatus; // SUCCESS, FAILED, PENDING

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.active == null) {
            this.active = true;
        }
        if (this.status == null) {
            this.status = this.active ? "ACTIVE" : "DISABLED";
        }
        if (this.configVersion == null) {
            this.configVersion = 0;
        }
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
