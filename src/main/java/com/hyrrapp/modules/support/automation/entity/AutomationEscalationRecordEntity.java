package com.hyrrapp.modules.support.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "app_automation_escalation_records")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationEscalationRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "escalation_record_id", nullable = false, unique = true, length = 64)
    private String escalationRecordId;

    @Column(name = "execution_id", nullable = false, length = 64)
    private String executionId;

    @Column(name = "rule_id", nullable = false, length = 64)
    private String ruleId;

    @Column(name = "rule_version", nullable = false)
    private int ruleVersion;

    @Column(name = "ticket_reference", nullable = false, length = 128)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 64)
    private String companyId;

    @Column(name = "trigger_type", nullable = false, length = 64)
    private String triggerType;

    @Column(name = "trigger_event_id", nullable = false, length = 128)
    private String triggerEventId;

    @Column(name = "escalation_instance_id", length = 64)
    private String escalationInstanceId;

    @Column(name = "target_team_or_queue", length = 128)
    private String targetTeamOrQueue;

    @Column(name = "escalation_reason", nullable = false, columnDefinition = "TEXT")
    private String escalationReason;

    @Column(name = "sla_clock_state", nullable = false, length = 32)
    private String slaClockState;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

