package com.hyrrapp.common.compliance.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_compliance_control_mappings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceControlMappingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mapping_id", length = 60, nullable = false, unique = true)
    private String mappingId;

    @Column(name = "requirement_id", length = 60, nullable = false)
    private String requirementId;

    @Column(name = "control_id", length = 60, nullable = false)
    private String controlId;

    @Column(name = "mapping_rationale", columnDefinition = "TEXT")
    private String mappingRationale;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

