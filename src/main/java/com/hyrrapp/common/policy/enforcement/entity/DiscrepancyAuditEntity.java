package com.hyrrapp.common.policy.enforcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "iam_discrepancy_audit")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DiscrepancyAuditEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discrepancy_id", nullable = false, length = 64)
    private String discrepancyId;

    @Column(name = "action", nullable = false, length = 40)
    private String action;

    @Column(name = "previous_state", length = 40)
    private String previousState;

    @Column(name = "next_state", nullable = false, length = 40)
    private String nextState;

    @Column(name = "actor", nullable = false, length = 160)
    private String actor;

    @Column(name = "details", nullable = false, length = 1000)
    private String details;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
