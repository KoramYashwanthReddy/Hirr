package com.hyrrapp.common.iam.sod;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.sod.SodModels.ConflictStatus;
import static com.hyrrapp.common.iam.sod.SodModels.SodRuleType;

@Entity
@Table(name = "iam_sod_conflicts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SodConflictEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "rule_id") private Long ruleId;
    @Enumerated(EnumType.STRING) @Column(name = "conflict_type", nullable = false, length = 32) private SodRuleType conflictType;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "dual_control_request_id") private Long dualControlRequestId;
    @Column(name = "subject_a", nullable = false, length = 180) private String subjectA;
    @Column(name = "subject_b", nullable = false, length = 180) private String subjectB;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) @Builder.Default private ConflictStatus status = ConflictStatus.OPEN;
    @Column(name = "detected_at", nullable = false) private Instant detectedAt;
    @Column(name = "investigator_id") private Long investigatorId;
    @Column(name = "remediation_notes", length = 1000) private String remediationNotes;
    @Column(name = "resolved_at") private Instant resolvedAt;
    @Version @Column(nullable = false) private long version;
}
