package com.hyrrapp.modules.support.technical.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_diagnostic_handoff_records",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sdhr_handoff_id", columnNames = {"handoff_id"})
        },
        indexes = {
                @Index(name = "idx_sdhr_case_id", columnList = "case_id"),
                @Index(name = "idx_sdhr_to_eng", columnList = "to_engineer_id"),
                @Index(name = "idx_sdhr_to_team", columnList = "to_team_id"),
                @Index(name = "idx_sdhr_status", columnList = "status"),
                @Index(name = "idx_sdhr_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDiagnosticHandoffEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "handoff_id", nullable = false, unique = true, length = 64)
    private String handoffId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "from_engineer_id", length = 128)
    private String fromEngineerId;

    @Column(name = "from_engineer_name", length = 128)
    private String fromEngineerName;

    @Column(name = "from_team_id", length = 64)
    private String fromTeamId;

    @Column(name = "from_team_name", length = 128)
    private String fromTeamName;

    @Column(name = "to_engineer_id", length = 128)
    private String toEngineerId;

    @Column(name = "to_engineer_name", length = 128)
    private String toEngineerName;

    @Column(name = "to_team_id", length = 64)
    private String toTeamId;

    @Column(name = "to_team_name", length = 128)
    private String toTeamName;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "investigation_summary", columnDefinition = "TEXT")
    private String investigationSummary;

    @Column(name = "outstanding_questions", columnDefinition = "TEXT")
    private String outstandingQuestions;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "initiated_by", nullable = false, length = 128)
    private String initiatedBy;

    @Column(name = "response_notes", columnDefinition = "TEXT")
    private String responseNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}

