package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Enterprise entity recording generated verification exports, historical metadata,
 * filter parameters, and temporary artifact references (Module 27).
 */
@Entity
@Table(
        name = "verification_report_exports",
        indexes = {
                @Index(name = "idx_verif_export_id", columnList = "export_id", unique = true),
                @Index(name = "idx_verif_export_user", columnList = "requested_by_user_id"),
                @Index(name = "idx_verif_export_company", columnList = "company_id"),
                @Index(name = "idx_verif_export_status", columnList = "status"),
                @Index(name = "idx_verif_export_created", columnList = "created_at DESC"),
                @Index(name = "idx_verif_export_expiry", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationReportExport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "export_id", nullable = false, unique = true, length = 64)
    private String exportId;

    @Column(name = "report_type", nullable = false, length = 50)
    private String reportType;

    @Column(name = "export_format", nullable = false, length = 20)
    @Builder.Default
    private String exportFormat = "CSV";

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "requested_by_user_id")
    private Long requestedByUserId;

    @Column(name = "requested_by_email", nullable = false, length = 100)
    private String requestedByEmail;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "filter_params_json", columnDefinition = "TEXT")
    private String filterParamsJson;

    @Column(name = "record_count", nullable = false)
    @Builder.Default
    private int recordCount = 0;

    @Column(name = "file_name", length = 255)
    private String fileName;

    @Column(name = "file_content", columnDefinition = "BYTEA")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARBINARY)
    private byte[] fileContent;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.status == null) {
            this.status = "COMPLETED";
        }
        if (this.expiresAt == null) {
            // Default 7 days retention for generated exports
            this.expiresAt = now.plusDays(7);
        }
    }
}
