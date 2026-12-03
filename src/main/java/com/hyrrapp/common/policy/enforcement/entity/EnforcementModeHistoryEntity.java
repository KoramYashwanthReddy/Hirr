package com.hyrrapp.common.policy.enforcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "iam_enforcement_mode_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnforcementModeHistoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_id", nullable = false, length = 64)
    private String configId;

    @Column(name = "domain_id", nullable = false, length = 80)
    private String domainId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "previous_mode", nullable = false, length = 32)
    private String previousMode;

    @Column(name = "next_mode", nullable = false, length = 32)
    private String nextMode;

    @Column(name = "actor", nullable = false, length = 160)
    private String actor;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "evidence_digest", nullable = false, length = 64)
    private String evidenceDigest;

    @Column(name = "resulting_revision", nullable = false)
    private Long resultingRevision;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
