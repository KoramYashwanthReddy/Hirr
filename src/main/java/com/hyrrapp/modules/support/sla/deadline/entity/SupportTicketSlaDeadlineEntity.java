package com.hyrrapp.modules.support.sla.deadline.entity;

import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_ticket_sla_deadlines", indexes = {@Index(name = "idx_sla_dl_ticket", columnList = "ticket_reference"),
                @Index(name = "idx_sla_dl_status", columnList = "status"),
                @Index(name = "idx_sla_dl_deadline", columnList = "calculated_deadline")})
@Getter
@Setter
@NoArgsConstructor
public class SupportTicketSlaDeadlineEntity {
    @Id
    @Column(length = 64)
    private String id;
    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;
    @Enumerated(EnumType.STRING)
    @Column(name = "commitment_type", nullable = false, length = 32)
    private SlaCommitmentType commitmentType;
    @Column(name = "policy_id", nullable = false, length = 64)
    private String policyId;
    @Column(name = "policy_version", nullable = false)
    private int policyVersion;
    @Column(name = "clock_id", length = 64)
    private String clockId;
    @Column(name = "schedule_id", length = 64)
    private String scheduleId;
    @Column(name = "schedule_timezone", nullable = false, length = 64)
    private String scheduleTimezone;
    @Column(name = "target_minutes", nullable = false)
    private long targetMinutes;
    @Column(name = "business_hours_only", nullable = false)
    private boolean businessHoursOnly;
    @Column(name = "calculated_deadline", nullable = false)
    private Instant calculatedDeadline;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeadlineStatus status;
    @Column(name = "actual_completion_at")
    private Instant actualCompletionAt;
    @Column(name = "breached_at")
    private Instant breachedAt;
    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;
    @Column(name = "business_minutes_accumulated", nullable = false)
    private long businessMinutesAccumulated;
    @Column(name = "remaining_business_minutes", nullable = false)
    private long remainingBusinessMinutes;
    @Column(name = "overdue_minutes", nullable = false)
    private long overdueMinutes;
    @Column(name = "recalculation_count", nullable = false)
    private int recalculationCount;
    @Column(name = "last_recalculation_reason", length = 256)
    private String lastRecalculationReason;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    @Column(nullable = false)
    private Long version;
}
