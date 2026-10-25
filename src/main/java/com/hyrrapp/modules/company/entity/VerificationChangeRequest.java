package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_change_requests",
        indexes = {
                @Index(name = "idx_verif_change_req_case_id", columnList = "verification_case_id"),
                @Index(name = "idx_verif_change_req_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationChangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "verification_case_id", nullable = false)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private CompanyVerificationCase verificationCase;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage_type", length = 50)
    private VerificationStageType stageType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id")
    private VerificationDocument document;

    @Column(name = "category", nullable = false, length = 100)
    private String category;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "required_action", columnDefinition = "TEXT")
    private String requiredAction;

    @Column(name = "requested_fields", columnDefinition = "TEXT")
    private String requestedFields;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "OPEN"; // OPEN, RESUBMITTED, RESOLVED, CANCELLED

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_user_id", nullable = false)
    private User requestedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "company_response", columnDefinition = "TEXT")
    private String companyResponse;

    @Column(name = "company_response_at")
    private LocalDateTime companyResponseAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public VerificationStageType getTargetStage() {
        return stageType != null ? stageType : null;
    }

    public void setTargetStage(VerificationStageType targetStage) {
        this.stageType = targetStage;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
