package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sq_calibration_sessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityCalibrationSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 64)
    private String sessionId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "scheduled_at", nullable = false)
    @Builder.Default
    private LocalDateTime scheduledAt = LocalDateTime.now();

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, IN_PROGRESS, COMPLETED, CANCELLED

    @Column(name = "form_id", nullable = false, length = 64)
    private String formId;

    @Column(name = "form_version", nullable = false)
    @Builder.Default
    private Integer formVersion = 1;

    @Column(name = "sample_ticket_reference", nullable = false, length = 32)
    private String sampleTicketReference;

    @Column(name = "agreement_percentage")
    private Double agreementPercentage;

    @Column(name = "discrepancy_summary", columnDefinition = "TEXT")
    private String discrepancySummary;

    @Column(name = "outcome_notes", columnDefinition = "TEXT")
    private String outcomeNotes;

    @Column(name = "created_by_id", nullable = false)
    private Long createdById;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<QualityCalibrationParticipantEntity> participants = new ArrayList<>();

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<QualityCalibrationComparisonEntity> comparisons = new ArrayList<>();
}

