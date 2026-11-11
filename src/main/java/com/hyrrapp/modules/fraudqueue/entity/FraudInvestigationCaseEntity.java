package com.hyrrapp.modules.fraudqueue.entity;

import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.SubjectType;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fraud_investigation_cases")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudInvestigationCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_reference", nullable = false, unique = true, length = 64)
    private String caseReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 64)
    private SubjectType subjectType;

    @Column(name = "subject_id", nullable = false, length = 128)
    private String subjectId;

    @Column(name = "referral_id")
    private Long referralId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "referral_id", insertable = false, updatable = false)
    private ReferralSubmissionEntity referral;

    @Column(name = "campaign_id")
    private Long campaignId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", insertable = false, updatable = false)
    private ReferralCampaignEntity campaign;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private CasePriority priority = CasePriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private CaseStatus status = CaseStatus.NEW;

    @Column(name = "assigned_to_user_id")
    private Long assignedToUserId;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "investigation_objective", columnDefinition = "TEXT")
    private String investigationObjective;

    @Column(name = "risk_score", nullable = false)
    @Builder.Default
    private Integer riskScore = 0;

    @Column(name = "risk_category", nullable = false, length = 32)
    @Builder.Default
    private String riskCategory = "LOW";

    @Column(name = "primary_signal_type", length = 64)
    private String primarySignalType;

    @Column(name = "resolution_decision", length = 64)
    private String resolutionDecision;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Version
    @Column(name = "case_version", nullable = false)
    @Builder.Default
    private Integer caseVersion = 1;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "investigationCase", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<FraudCaseAlertEntity> alerts = new ArrayList<>();

    @OneToMany(mappedBy = "investigationCase", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<FraudInvestigationNoteEntity> notes = new ArrayList<>();

    @OneToMany(mappedBy = "investigationCase", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<FraudCaseDecisionEntity> decisions = new ArrayList<>();

    @OneToMany(mappedBy = "investigationCase", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<FraudEnforcementActionEntity> enforcementActions = new ArrayList<>();
}
