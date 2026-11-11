package com.hyrrapp.modules.fraudqueue.entity;

import com.hyrrapp.modules.fraudqueue.model.DecisionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_case_decisions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudCaseDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private FraudInvestigationCaseEntity investigationCase;

    @Column(name = "decision_reference", nullable = false, unique = true, length = 64)
    private String decisionReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_type", nullable = false, length = 64)
    private DecisionType decisionType;

    @Column(name = "rationale", nullable = false, columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "evidence_considered", columnDefinition = "TEXT")
    private String evidenceConsidered;

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @Column(name = "decided_by_user_id", nullable = false)
    private Long decidedByUserId;

    @CreationTimestamp
    @Column(name = "decided_at", nullable = false, updatable = false)
    private LocalDateTime decidedAt;
}
