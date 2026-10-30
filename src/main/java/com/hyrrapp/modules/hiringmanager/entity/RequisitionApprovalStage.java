package com.hyrrapp.modules.hiringmanager.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "requisition_approval_stages", uniqueConstraints = {
        @UniqueConstraint(name = "uq_ras_req_stage", columnNames = {"requisition_id", "stage_order"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RequisitionApprovalStage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "requisition_id", nullable = false)
    private Long requisitionId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "stage_order", nullable = false)
    private Integer stageOrder;

    @Column(name = "stage_name", nullable = false, length = 100)
    private String stageName;

    @Column(name = "approver_role", length = 50)
    private String approverRole;

    @Column(name = "approver_user_id")
    private Long approverUserId;

    @Column(name = "approver_email", length = 120)
    private String approverEmail;

    @Column(name = "approver_name", length = 120)
    private String approverName;

    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @Column(name = "deadline")
    private LocalDateTime deadline;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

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

