package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "sq_calibration_participants")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityCalibrationParticipantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", referencedColumnName = "session_id", nullable = false)
    private QualityCalibrationSessionEntity session;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Column(name = "reviewer_name", length = 128)
    private String reviewerName;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "INVITED"; // INVITED, SUBMITTED, REVIEWED

    @Column(name = "score_awarded")
    private Double scoreAwarded;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;
}

