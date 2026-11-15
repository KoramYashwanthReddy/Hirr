package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "sq_calibration_comparisons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityCalibrationComparisonEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", referencedColumnName = "session_id", nullable = false)
    private QualityCalibrationSessionEntity session;

    @Column(name = "criterion_id", nullable = false, length = 64)
    private String criterionId;

    @Column(name = "criterion_title", nullable = false)
    private String criterionTitle;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Column(name = "response_value", length = 128)
    private String responseValue;

    @Column(name = "awarded_points")
    private Double awardedPoints;

    @Column(name = "discrepancy_flag", nullable = false)
    @Builder.Default
    private Boolean discrepancyFlag = false;
}

