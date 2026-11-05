package com.hyrrapp.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "email_studio_audit_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailStudioAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_key", nullable = false, length = 100)
    private String templateKey;

    @Column(name = "locale", nullable = false, length = 20)
    private String locale;

    @Column(name = "version_number")
    private Integer versionNumber;

    @Column(name = "previous_active_version")
    private Integer previousActiveVersion;

    @Column(name = "new_active_version")
    private Integer newActiveVersion;

    @Column(name = "operation", nullable = false, length = 60)
    private String operation;

    @Column(name = "outcome", nullable = false, length = 40)
    private String outcome;

    @Column(name = "actor_id", nullable = false, length = 120)
    private String actorId;

    @Column(name = "actor_role", length = 60)
    private String actorRole;

    @Column(name = "masked_recipient", length = 120)
    private String maskedRecipient;

    @Column(name = "change_reason", length = 500)
    private String changeReason;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

