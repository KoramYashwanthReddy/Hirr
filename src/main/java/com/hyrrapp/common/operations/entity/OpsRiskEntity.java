package com.hyrrapp.common.operations.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ops_risks")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsRiskEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "risk_id", nullable = false, unique = true, length = 64)
    private String riskId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "severity", nullable = false, length = 32)
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "status", nullable = false, length = 32)
    private String status; // OPEN, MITIGATING, CLOSED, ACCEPTED

    @Column(name = "owner_email", nullable = false, length = 255)
    private String ownerEmail;

    @Column(name = "target_resolution_date")
    private Instant targetResolutionDate;

    @Column(name = "mitigation_plan", columnDefinition = "TEXT")
    private String mitigationPlan;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (severity == null) severity = "MEDIUM";
        if (status == null) status = "OPEN";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}

