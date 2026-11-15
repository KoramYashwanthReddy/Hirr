package com.hyrrapp.common.compliance.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_compliance_frameworks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceFrameworkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "framework_id", length = 60, nullable = false, unique = true)
    private String frameworkId;

    @Column(name = "name", length = 150, nullable = false)
    private String name;

    @Column(name = "version", length = 40, nullable = false)
    private String version;

    @Column(name = "publisher", length = 100, nullable = false)
    private String publisher;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "is_applicable", nullable = false)
    @Builder.Default
    private Boolean isApplicable = true;

    @Column(name = "applicability_rationale", columnDefinition = "TEXT")
    private String applicabilityRationale;

    @Column(name = "status", length = 40, nullable = false)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }
}

