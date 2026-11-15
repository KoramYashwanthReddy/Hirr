package com.hyrrapp.common.continuity.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_continuity_runbooks")
public class ContinuityRunbookEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "runbook_id", nullable = false, unique = true, length = 64)
    private String runbookId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "scenario_code", nullable = false, length = 64)
    private String scenarioCode;

    @Column(name = "trigger_conditions", nullable = false, length = 500)
    private String triggerConditions;

    @Column(name = "preconditions", nullable = false, length = 500)
    private String preconditions;

    @Column(name = "required_roles", nullable = false, length = 255)
    private String requiredRoles;

    @Column(name = "execution_steps_json", nullable = false, columnDefinition = "TEXT")
    private String executionStepsJson;

    @Column(name = "validation_checks_json", nullable = false, columnDefinition = "TEXT")
    private String validationChecksJson;

    @Column(name = "abort_criteria", nullable = false, length = 500)
    private String abortCriteria;

    @Column(name = "escalation_contacts", nullable = false, length = 255)
    private String escalationContacts;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
