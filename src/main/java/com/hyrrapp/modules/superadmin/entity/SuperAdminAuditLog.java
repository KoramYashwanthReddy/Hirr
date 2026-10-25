package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Entity
@Table(
        name = "super_admin_audit_logs",
        indexes = {
                @Index(name = "idx_audit_timestamp", columnList = "timestamp"),
                @Index(name = "idx_audit_action", columnList = "action"),
                @Index(name = "idx_audit_event_ref", columnList = "event_ref"),
                @Index(name = "idx_audit_category", columnList = "category"),
                @Index(name = "idx_audit_severity", columnList = "severity"),
                @Index(name = "idx_audit_tenant_id", columnList = "tenant_id"),
                @Index(name = "idx_audit_correlation_id", columnList = "correlation_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuperAdminAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_ref", length = 64)
    private String eventRef;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", nullable = false, length = 100)
    private String actorEmail;

    @Column(name = "target_id")
    private Long targetId;

    @Column(name = "target_email", length = 100)
    private String targetEmail;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Column(name = "category", length = 64)
    private String category;

    @Column(name = "outcome", length = 32)
    private String outcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", length = 32)
    private AuditSeverity severity;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "sanitized_metadata", length = 2000)
    private String sanitizedMetadata;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "integrity_hash", length = 64)
    private String integrityHash;

    @Column(name = "previous_hash", length = 64)
    private String previousHash;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = LocalDateTime.now();
        }
        if (this.eventRef == null) {
            this.eventRef = "AUD-" + this.timestamp.format(DateTimeFormatter.ofPattern("yyyyMMdd")) +
                    "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }
        if (this.category == null) {
            this.category = deriveCategory(this.action);
        }
        if (this.outcome == null) {
            this.outcome = this.action != null && this.action.toUpperCase().contains("FAILED") ? "FAILURE" : "SUCCESS";
        }
        if (this.severity == null) {
            this.severity = deriveSeverity(this.action);
        }
    }

    private static String deriveCategory(String act) {
        if (act == null) return AuditCategory.SYSTEM_OPERATION.name();
        String u = act.toUpperCase();
        if (u.contains("LOGIN") || u.contains("AUTH") || u.contains("PASSWORD") || u.contains("OTP")) return AuditCategory.AUTHENTICATION.name();
        if (u.contains("ROLE") || u.contains("PERMISSION") || u.contains("ACCESS_DENIED")) return AuditCategory.AUTHORIZATION.name();
        if (u.contains("COMPANY")) return AuditCategory.TENANT_GOVERNANCE.name();
        if (u.contains("BILLING") || u.contains("PAYMENT") || u.contains("REFUND") || u.contains("INVOICE")) return AuditCategory.BILLING.name();
        if (u.contains("SECURITY") || u.contains("INCIDENT") || u.contains("LOCKOUT")) return AuditCategory.SECURITY_INCIDENT.name();
        if (u.contains("SETTINGS") || u.contains("MAINTENANCE") || u.contains("CONFIG")) return AuditCategory.PLATFORM_ADMINISTRATION.name();
        if (u.contains("USER")) return AuditCategory.USER_MANAGEMENT.name();
        if (u.contains("JOB")) return AuditCategory.JOB_MANAGEMENT.name();
        if (u.contains("APPLICATION") || u.contains("PIPELINE")) return AuditCategory.APPLICATION_LIFECYCLE.name();
        if (u.contains("EXPORT")) return AuditCategory.DATA_EXPORT.name();
        return AuditCategory.SYSTEM_OPERATION.name();
    }

    private static AuditSeverity deriveSeverity(String act) {
        if (act == null) return AuditSeverity.INFO;
        String u = act.toUpperCase();
        if (u.contains("PURGE") || u.contains("LOCKOUT") || u.contains("SECURITY_INCIDENT") || u.contains("TAMPER")) return AuditSeverity.CRITICAL;
        if (u.contains("DELETE") || u.contains("FAILED") || u.contains("DENIED") || u.contains("SUSPEND")) return AuditSeverity.HIGH;
        if (u.contains("ROLE") || u.contains("SETTINGS") || u.contains("CONFIG") || u.contains("MAINTENANCE")) return AuditSeverity.MEDIUM;
        if (u.contains("UPDATE") || u.contains("EXPORT")) return AuditSeverity.LOW;
        return AuditSeverity.INFO;
    }
}
