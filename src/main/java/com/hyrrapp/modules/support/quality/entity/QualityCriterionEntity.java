package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "sq_criteria")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityCriterionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "criterion_id", nullable = false, unique = true, length = 64)
    private String criterionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "form_id", referencedColumnName = "form_id", nullable = false)
    private QualityFormEntity form;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "category", nullable = false, length = 64)
    private String category; // COMMUNICATION_QUALITY, ACCURACY_OF_INFORMATION, TROUBLESHOOTING_QUALITY, POLICY_COMPLIANCE, SECURITY_PRIVACY, RESOLUTION_COMPLETENESS, DOCUMENTATION_QUALITY, PROFESSIONAL_CONDUCT

    @Column(name = "required_flag", nullable = false)
    @Builder.Default
    private Boolean requiredFlag = true;

    @Column(name = "max_points", nullable = false)
    @Builder.Default
    private Double maxPoints = 10.0;

    @Column(name = "response_type", nullable = false, length = 32)
    @Builder.Default
    private String responseType = "RATING"; // PASS_FAIL, RATING, YES_NO_NA, POINTS, TEXT_FEEDBACK

    @Column(name = "critical_failure", nullable = false)
    @Builder.Default
    private Boolean criticalFailure = false;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(name = "options_json", columnDefinition = "TEXT")
    private String optionsJson;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

