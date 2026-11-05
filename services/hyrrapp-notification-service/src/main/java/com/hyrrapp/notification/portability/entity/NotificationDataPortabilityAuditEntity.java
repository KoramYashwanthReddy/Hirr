package com.hyrrapp.notification.portability.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "notification_data_portability_audits")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDataPortabilityAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "package_type", nullable = false, length = 50)
    private String packageType;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "actor", nullable = false, length = 100)
    private String actor;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "record_count", nullable = false)
    @Builder.Default
    private Integer recordCount = 0;

    @Column(name = "checksum", length = 100)
    private String checksum;

    @Column(name = "format_version", nullable = false, length = 20)
    @Builder.Default
    private String formatVersion = "1.0";

    @Column(name = "status", nullable = false, length = 50)
    private String status;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

