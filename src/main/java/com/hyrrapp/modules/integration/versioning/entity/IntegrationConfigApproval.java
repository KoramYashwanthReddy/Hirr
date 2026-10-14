package com.hyrrapp.modules.integration.versioning.entity;

import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import com.hyrrapp.modules.integration.versioning.model.ChangeClassification;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_config_approvals",
        indexes = {
                @Index(name = "idx_integ_cfg_appr_cfg", columnList = "config_id"),
                @Index(name = "idx_integ_cfg_appr_env", columnList = "environment_id, approval_status"),
                @Index(name = "idx_integ_cfg_appr_inst", columnList = "instance_id, approval_status"),
                @Index(name = "idx_integ_cfg_appr_status", columnList = "approval_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationConfigApproval {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_id", nullable = false)
    private Long configId;

    @Column(name = "environment_id", nullable = false)
    private Long environmentId;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 30)
    @Builder.Default
    private ChangeApprovalStatus approvalStatus = ChangeApprovalStatus.PENDING_REVIEW;

    @Column(name = "requested_by", nullable = false, length = 100)
    private String requestedBy;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_comments", length = 1000)
    private String reviewComments;

    @Column(name = "config_checksum", nullable = false, length = 64)
    private String configChecksum;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", length = 20)
    private ChangeRiskLevel riskLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_classification", length = 40)
    private ChangeClassification changeClassification;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.requestedAt == null) {
            this.requestedAt = LocalDateTime.now();
        }
        if (this.approvalStatus == null) {
            this.approvalStatus = ChangeApprovalStatus.PENDING_REVIEW;
        }
    }
}
