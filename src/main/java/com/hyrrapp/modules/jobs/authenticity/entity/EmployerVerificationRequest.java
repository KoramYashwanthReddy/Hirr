package com.hyrrapp.modules.jobs.authenticity.entity;

import com.hyrrapp.modules.jobs.authenticity.enums.EmployerVerificationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "employer_verification_requests",
        indexes = {
                @Index(name = "idx_emp_verif_req_company_id", columnList = "company_id"),
                @Index(name = "idx_emp_verif_req_user_id", columnList = "user_id"),
                @Index(name = "idx_emp_verif_req_status", columnList = "status"),
                @Index(name = "idx_emp_verif_req_created_at", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployerVerificationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "business_registration_number", length = 100)
    private String businessRegistrationNumber;

    @Column(name = "official_website", length = 500)
    private String officialWebsite;

    @Column(name = "official_email")
    private String officialEmail;

    @Column(name = "contact_phone", length = 50)
    private String contactPhone;

    @Column(name = "document_url", length = 1000)
    private String documentUrl;

    @Column(name = "document_type", length = 100)
    private String documentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private EmployerVerificationStatus status = EmployerVerificationStatus.PENDING_REVIEW;

    @Column(name = "reviewed_by")
    private String reviewedBy;

    @Column(name = "review_notes", length = 2000)
    private String reviewNotes;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.updatedAt == null) this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
