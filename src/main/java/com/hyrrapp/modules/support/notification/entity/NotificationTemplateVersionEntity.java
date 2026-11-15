package com.hyrrapp.modules.support.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_notification_template_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationTemplateVersionEntity {

    @Id
    @Column(name = "version_id", length = 64)
    private String versionId;

    @Column(name = "template_id", length = 64, nullable = false)
    private String templateId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "subject_template", length = 500, nullable = false)
    private String subjectTemplate;

    @Column(name = "title_template", length = 255, nullable = false)
    private String titleTemplate;

    @Column(name = "body_template", columnDefinition = "TEXT", nullable = false)
    private String bodyTemplate;

    @Column(name = "variable_schema_json", columnDefinition = "TEXT")
    private String variableSchemaJson;

    @Column(name = "status", length = 32, nullable = false)
    private String status;

    @Column(name = "published_by", length = 100)
    private String publishedBy;

    @Column(name = "published_at")
    private Instant publishedAt;

    @PrePersist
    public void onPrePersist() {
        if (publishedAt == null) publishedAt = Instant.now();
        if (status == null) status = "PUBLISHED";
    }
}

