package com.hyrrapp.modules.support.technical.troubleshooting.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_diagnostic_error_observations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sdeo_error_id", columnNames = {"error_id"})
        },
        indexes = {
                @Index(name = "idx_sdeo_error_id", columnList = "error_id"),
                @Index(name = "idx_sdeo_case_id", columnList = "case_id"),
                @Index(name = "idx_sdeo_category", columnList = "category"),
                @Index(name = "idx_sdeo_http_status", columnList = "http_status"),
                @Index(name = "idx_sdeo_correlation_id", columnList = "correlation_id"),
                @Index(name = "idx_sdeo_service_comp", columnList = "service_component"),
                @Index(name = "idx_sdeo_severity", columnList = "severity"),
                @Index(name = "idx_sdeo_status", columnList = "status"),
                @Index(name = "idx_sdeo_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDiagnosticErrorObservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "error_id", nullable = false, unique = true, length = 64)
    private String errorId;

    @Column(name = "case_id", length = 64)
    private String caseId;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "http_method", length = 16)
    private String httpMethod;

    @Column(name = "endpoint_template", length = 255)
    private String endpointTemplate;

    @Column(name = "correlation_id", nullable = false, length = 128)
    private String correlationId;

    @Column(name = "service_component", nullable = false, length = 128)
    private String serviceComponent;

    @Column(name = "error_summary", nullable = false, length = 255)
    private String errorSummary;

    @Column(name = "sanitized_details", columnDefinition = "TEXT")
    private String sanitizedDetails;

    @Column(name = "environment", nullable = false, length = 64)
    @Builder.Default
    private String environment = "PRODUCTION";

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "UNRESOLVED";

    @Column(name = "occurrence_count", nullable = false)
    @Builder.Default
    private Integer occurrenceCount = 1;

    @Column(name = "first_seen_at", nullable = false)
    @Builder.Default
    private LocalDateTime firstSeenAt = LocalDateTime.now();

    @Column(name = "last_seen_at", nullable = false)
    @Builder.Default
    private LocalDateTime lastSeenAt = LocalDateTime.now();

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

