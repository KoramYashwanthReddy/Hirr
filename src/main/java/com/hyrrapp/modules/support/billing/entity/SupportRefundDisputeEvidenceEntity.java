package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_refund_dispute_evidence", indexes = {
        @Index(name = "idx_srde_dispute_id", columnList = "dispute_id"),
        @Index(name = "idx_srde_request_id", columnList = "refund_request_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRefundDisputeEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dispute_id")
    private Long disputeId;

    @Column(name = "refund_request_id")
    private Long refundRequestId;

    @Column(name = "evidence_type", nullable = false, length = 64)
    private String evidenceType;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_size_bytes", nullable = false)
    private Long fileSizeBytes;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "storage_path", nullable = false, length = 500)
    private String storagePath;

    @Column(name = "sanitized_description", columnDefinition = "TEXT")
    private String sanitizedDescription;

    @Column(name = "uploaded_by_id", nullable = false, length = 100)
    private String uploadedById;

    @Column(name = "uploaded_by_name", nullable = false, length = 150)
    private String uploadedByName;

    @Column(name = "uploaded_at", nullable = false)
    private LocalDateTime uploadedAt;

    @PrePersist
    protected void onCreate() {
        if (uploadedAt == null) uploadedAt = LocalDateTime.now();
    }
}
