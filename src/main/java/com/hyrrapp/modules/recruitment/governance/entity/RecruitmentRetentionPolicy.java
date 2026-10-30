package com.hyrrapp.modules.recruitment.governance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Data retention policy configuration entity for recruitment domains (Module 33).
 */
@Entity
@Table(name = "recruitment_retention_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentRetentionPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "data_category", nullable = false, unique = true, length = 64)
    private String dataCategory;

    @Column(name = "retention_duration_days", nullable = false)
    private Integer retentionDurationDays;

    @Column(name = "action", nullable = false, length = 32)
    private String action;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}

