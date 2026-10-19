package com.hyrrapp.modules.calendar.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calendar_audit_logs",
        indexes = {
                @Index(name = "idx_cal_audit_timestamp", columnList = "timestamp"),
                @Index(name = "idx_cal_audit_company_ts", columnList = "company_id, timestamp"),
                @Index(name = "idx_cal_audit_action_ts", columnList = "action, timestamp"),
                @Index(name = "idx_cal_audit_actor_ts", columnList = "actor_email, timestamp"),
                @Index(name = "idx_cal_audit_resource", columnList = "resource_type, resource_id"),
                @Index(name = "idx_cal_audit_outcome", columnList = "outcome"),
                @Index(name = "idx_cal_audit_severity", columnList = "severity")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_email", nullable = false, length = 150)
    private String actorEmail;

    @Column(name = "actor_role", length = 50)
    private String actorRole;

    @Column(name = "action", nullable = false, length = 100)
    private String action;

    @Column(name = "resource_type", nullable = false, length = 50)
    private String resourceType;

    @Column(name = "resource_id", length = 255)
    private String resourceId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_name", length = 150)
    private String companyName;

    @Column(name = "outcome", nullable = false, length = 20)
    @Builder.Default
    private String outcome = "ALLOWED";

    @Column(name = "severity", nullable = false, length = 20)
    @Builder.Default
    private String severity = "LOW";

    @Column(name = "message", length = 1000)
    private String message;

    @Column(name = "change_summary", length = 2000)
    private String changeSummary;

    @Column(name = "error_code", length = 100)
    private String errorCode;

    @Column(name = "ip_address", length = 50)
    private String ipAddress;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "timestamp", nullable = false)
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}
