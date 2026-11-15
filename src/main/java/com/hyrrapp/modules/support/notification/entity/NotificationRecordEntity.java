package com.hyrrapp.modules.support.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_notification_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationRecordEntity {

    @Id
    @Column(name = "record_id", length = 64)
    private String recordId;

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    @Column(name = "recipient_email", length = 255)
    private String recipientEmail;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "category", length = 64, nullable = false)
    private String category;

    @Column(name = "event_type", length = 64)
    private String eventType;

    @Column(name = "template_id", length = 64)
    private String templateId;

    @Column(name = "template_version")
    private Integer templateVersion;

    @Column(name = "title", length = 255, nullable = false)
    private String title;

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(name = "rendered_subject", length = 500)
    private String renderedSubject;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "is_read", nullable = false)
    private Boolean isRead;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // PENDING, DISPATCHED, SUPPRESSED

    @Column(name = "suppression_reason", length = 255)
    private String suppressionReason;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (isRead == null) isRead = false;
        if (status == null) status = "DISPATCHED";
    }
}

