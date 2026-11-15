package com.hyrrapp.modules.support.monitoring.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "support_automation_investigations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationInvestigationEntity {

    @Id
    @Column(name = "investigation_id", length = 64)
    private String investigationId;

    @Column(name = "source_module", length = 32, nullable = false)
    private String sourceModule; // WORKFLOW_AUTOMATION, BACKGROUND_JOB, NOTIFICATION_DELIVERY, WEBHOOK_DELIVERY

    @Column(name = "source_record_id", length = 64, nullable = false)
    private String sourceRecordId;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // OPEN, INVESTIGATING, MITIGATION_IN_PROGRESS, RESOLVED, CLOSED, REOPENED

    @Column(name = "severity", length = 32, nullable = false)
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "failure_category", length = 64, nullable = false)
    private String failureCategory;

    @Column(name = "observed_symptoms", columnDefinition = "TEXT")
    private String observedSymptoms;

    @Column(name = "suspected_cause", columnDefinition = "TEXT")
    private String suspectedCause;

    @Column(name = "confirmed_root_cause", columnDefinition = "TEXT")
    private String confirmedRootCause;

    @Column(name = "remediation_summary", columnDefinition = "TEXT")
    private String remediationSummary;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "assigned_investigator", length = 100)
    private String assignedInvestigator;

    @Column(name = "opened_by", length = 100, nullable = false)
    private String openedBy;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "related_ticket_reference", length = 64)
    private String relatedTicketReference;

    @Column(name = "related_incident_reference", length = 64)
    private String relatedIncidentReference;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @OneToMany(mappedBy = "investigation", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<InvestigationNoteEntity> notes = new ArrayList<>();

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (status == null) status = "OPEN";
        if (severity == null) severity = "MEDIUM";
        if (failureCategory == null) failureCategory = "UNKNOWN_FAILURE";
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

