package com.hyrrapp.modules.support.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_notification_templates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationTemplateEntity {

    @Id
    @Column(name = "template_id", length = 64)
    private String templateId;

    @Column(name = "template_key", length = 100, nullable = false, unique = true)
    private String templateKey;

    @Column(name = "name", length = 255, nullable = false)
    private String name;

    @Column(name = "category", length = 64, nullable = false)
    private String category;

    @Column(name = "channel", length = 32, nullable = false)
    private String channel;

    @Column(name = "subject_template", length = 500, nullable = false)
    private String subjectTemplate;

    @Column(name = "title_template", length = 255, nullable = false)
    private String titleTemplate;

    @Column(name = "body_template", columnDefinition = "TEXT", nullable = false)
    private String bodyTemplate;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // DRAFT, VALIDATED, PUBLISHED, RETIRED

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "variable_schema_json", columnDefinition = "TEXT")
    private String variableSchemaJson;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (version == null) version = 1;
        if (status == null) status = "DRAFT";
        if (channel == null) channel = "MULTI_CHANNEL";
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

