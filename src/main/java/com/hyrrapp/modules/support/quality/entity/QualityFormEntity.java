package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sq_forms")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityFormEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "form_id", nullable = false, unique = true, length = 64)
    private String formId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "applicable_category", nullable = false, length = 64)
    @Builder.Default
    private String applicableCategory = "ALL";

    @Column(name = "review_type", nullable = false, length = 64)
    @Builder.Default
    private String reviewType = "POST_RESOLUTION";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, PUBLISHED, RETIRED

    @Column(name = "current_version", nullable = false)
    @Builder.Default
    private Integer currentVersion = 1;

    @Column(name = "scoring_model", nullable = false, length = 32)
    @Builder.Default
    private String scoringModel = "WEIGHTED_PERCENTAGE";

    @Column(name = "pass_threshold", nullable = false)
    @Builder.Default
    private Double passThreshold = 85.0;

    @Column(name = "created_by_id", nullable = false)
    private Long createdById;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "form", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("displayOrder ASC")
    @Builder.Default
    private List<QualityCriterionEntity> criteria = new ArrayList<>();
}

