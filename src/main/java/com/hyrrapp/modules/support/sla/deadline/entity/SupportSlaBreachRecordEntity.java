package com.hyrrapp.modules.support.sla.deadline.entity;

import com.hyrrapp.modules.support.sla.deadline.dto.BreachReason;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_sla_breach_records",
        uniqueConstraints = @UniqueConstraint(name = "uq_sla_breach_occurrence",
                columnNames = {"ticket_reference", "commitment_type", "breach_reason"}),
        indexes = {@Index(name = "idx_sla_brch_ticket", columnList = "ticket_reference"),
                @Index(name = "idx_sla_brch_status", columnList = "status"),
                @Index(name = "idx_sla_brch_time", columnList = "breach_confirmed_at")})
@Getter
@Setter
@NoArgsConstructor
public class SupportSlaBreachRecordEntity {
    @Id
    @Column(length = 64)
    private String id;
    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;
    @Enumerated(EnumType.STRING)
    @Column(name = "commitment_type", nullable = false, length = 32)
    private SlaCommitmentType commitmentType;
    @Column(name = "deadline_id", length = 64)
    private String deadlineId;
    @Column(nullable = false)
    private Instant deadline;
    @Column(name = "breach_confirmed_at", nullable = false)
    private Instant breachConfirmedAt;
    @Column(name = "actual_completion_at")
    private Instant actualCompletionAt;
    @Column(name = "policy_id", nullable = false, length = 64)
    private String policyId;
    @Column(name = "policy_version", nullable = false)
    private int policyVersion;
    @Column(name = "schedule_id", length = 64)
    private String scheduleId;
    @Column(name = "target_minutes", nullable = false)
    private long targetMinutes;
    @Column(name = "business_minutes_accumulated_at_breach", nullable = false)
    private long businessMinutesAccumulatedAtBreach;
    @Column(name = "overdue_minutes", nullable = false)
    private long overdueMinutes;
    @Enumerated(EnumType.STRING)
    @Column(name = "breach_reason", nullable = false, length = 128)
    private BreachReason breachReason;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BreachStatus status;
    @Column(name = "evaluated_by", nullable = false, length = 128)
    private String evaluatedBy;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
