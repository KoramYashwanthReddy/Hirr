package com.hyrrapp.common.acceptance.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_acceptance_defects")
public class SupportAcceptanceDefectEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "defect_id", nullable = false, unique = true, length = 64)
    private String defectId;

    @Column(name = "campaign_id", nullable = false, length = 64)
    private String campaignId;

    @Column(name = "title", nullable = false, length = 128)
    private String title;

    @Column(name = "dimension", nullable = false, length = 64)
    private String dimension;

    @Column(name = "severity", nullable = false, length = 32)
    private String severity;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "root_cause", nullable = false, columnDefinition = "TEXT")
    private String rootCause;

    @Column(name = "remediation_notes", nullable = false, columnDefinition = "TEXT")
    private String remediationNotes;

    @Column(name = "regression_test_ref", length = 128)
    private String regressionTestRef;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;
}

