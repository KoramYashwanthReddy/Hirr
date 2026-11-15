package com.hyrrapp.modules.support.trustsafety.misconduct.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_report_info_requests", indexes = {
        @Index(name = "idx_tsrir_report_id", columnList = "report_id"),
        @Index(name = "idx_tsrir_responded", columnList = "is_responded")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyReportInfoRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_id", nullable = false)
    private Long reportId;

    @Column(name = "report_reference", nullable = false, length = 64)
    private String reportReference;

    @Column(name = "requested_by_id", nullable = false, length = 64)
    private String requestedById;

    @Column(name = "requested_by_name", nullable = false)
    private String requestedByName;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(name = "is_responded", nullable = false)
    @Builder.Default
    private Boolean isResponded = false;

    @Column(name = "response_text", columnDefinition = "TEXT")
    private String responseText;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

