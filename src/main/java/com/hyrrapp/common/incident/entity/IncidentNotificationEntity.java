package com.hyrrapp.common.incident.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_incident_notifications")
public class IncidentNotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "notification_id", nullable = false, unique = true, length = 64)
    private String notificationId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "decision_type", nullable = false, length = 64)
    private String decisionType;

    @Column(name = "rationale", nullable = false, columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "recipient_category", nullable = false, length = 64)
    private String recipientCategory;

    @Column(name = "approval_status", nullable = false, length = 32)
    @Builder.Default
    private String approvalStatus = "PENDING_APPROVAL";

    @Column(name = "decision_owner", nullable = false, length = 128)
    private String decisionOwner;

    @Column(name = "approved_by", length = 128)
    private String approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "delivery_channel", length = 64)
    @Builder.Default
    private String deliveryChannel = "INTERNAL_CONSOLE";

    @Column(name = "delivery_status", nullable = false, length = 32)
    @Builder.Default
    private String deliveryStatus = "PENDING_APPROVAL";

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

