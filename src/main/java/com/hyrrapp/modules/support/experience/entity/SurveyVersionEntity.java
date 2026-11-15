package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cx_survey_versions", uniqueConstraints = {
    @UniqueConstraint(name = "uq_cxs_survey_version", columnNames = {"survey_id", "version_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SurveyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_id", nullable = false, unique = true, length = 64)
    private String versionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "survey_id", referencedColumnName = "survey_id", nullable = false)
    private SurveyEntity survey;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PUBLISHED"; // PUBLISHED, SUPERSEDED, ARCHIVED

    @Column(name = "survey_snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String surveySnapshotJson;

    @Column(name = "published_by_id")
    private Long publishedById;

    @Column(name = "published_at", nullable = false)
    @Builder.Default
    private LocalDateTime publishedAt = LocalDateTime.now();

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

