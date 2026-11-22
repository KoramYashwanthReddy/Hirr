package com.hyrrapp.modules.support.sla.entity;

import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_ticket_sla_clocks", indexes = {
        @Index(name = "idx_sla_clock_ticket", columnList = "ticket_reference"),
        @Index(name = "idx_sla_clock_state", columnList = "clock_state")})
@Getter
@Setter
@NoArgsConstructor
public class SupportTicketSlaClockEntity {
    @Id
    @Column(length = 64)
    private String id;
    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;
    @Enumerated(EnumType.STRING)
    @Column(name = "commitment_type", nullable = false, length = 32)
    private SlaCommitmentType commitmentType;
    @Column(name = "target_minutes", nullable = false)
    private long targetMinutes;
    @Column(name = "business_hours_only", nullable = false)
    private boolean businessHoursOnly;
    @Enumerated(EnumType.STRING)
    @Column(name = "clock_state", nullable = false, length = 32)
    private SlaClockState clockState;
    @Column(name = "schedule_id", length = 64)
    private String scheduleId;
    @Column(name = "policy_id", length = 64)
    private String policyId;
    @Column(name = "policy_version", nullable = false)
    private int policyVersion;
    @Column(name = "started_at", nullable = false)
    private Instant startedAt;
    @Column(name = "last_transition_at", nullable = false)
    private Instant lastTransitionAt;
    @Column(name = "paused_at")
    private Instant pausedAt;
    @Column(name = "completed_at")
    private Instant completedAt;
    @Column(name = "accumulated_business_minutes", nullable = false)
    private long accumulatedBusinessMinutes;
    @Column(name = "accumulated_calendar_minutes", nullable = false)
    private long accumulatedCalendarMinutes;
    @Column(name = "deadline")
    private Instant deadline;
}
