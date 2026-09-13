package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "company_change_requests")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyChangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "ticket_number", nullable = false)
    private String ticketNumber; // e.g. RC-2026-001

    @Column(name = "section", nullable = false)
    private String section; // basic, contact, documents, financials

    @Column(name = "target_field", nullable = false)
    private String targetField; // Company Name, Legal Entity Type, etc.

    @Column(name = "current_value", length = 500)
    private String currentValue;

    @Column(name = "requested_value", length = 500, nullable = false)
    private String requestedValue;

    @Column(name = "reason", length = 1000, nullable = false)
    private String reason;

    @Column(name = "proof_file_name")
    private String proofFileName;

    @Column(name = "proof_file_data", columnDefinition = "BYTEA")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARBINARY)
    private byte[] proofFileData;

    @Column(name = "status", nullable = false)
    private String status; // PENDING_REVIEW, UNDER_AUDIT, APPROVED, REJECTED

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "admin_notes")
    private String adminNotes;

    @PrePersist
    protected void onCreate() {
        if (submittedAt == null) {
            submittedAt = LocalDateTime.now();
        }
        if (status == null) {
            status = "PENDING_REVIEW";
        }
    }
}
