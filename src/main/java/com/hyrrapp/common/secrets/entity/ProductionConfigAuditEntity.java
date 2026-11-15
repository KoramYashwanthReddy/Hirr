package com.hyrrapp.common.secrets.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_production_config_audits")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductionConfigAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_id", length = 80, nullable = false, unique = true)
    private String auditId;

    @Column(name = "config_key", length = 120, nullable = false)
    private String configKey;

    @Column(name = "environment", length = 60, nullable = false)
    @Builder.Default
    private String environment = "production";

    @Column(name = "is_compliant", nullable = false)
    @Builder.Default
    private Boolean isCompliant = true;

    @Column(name = "severity", length = 40, nullable = false)
    @Builder.Default
    private String severity = "HIGH"; // CRITICAL, HIGH, MEDIUM, LOW

    @Column(name = "validation_rule", length = 100, nullable = false)
    private String validationRule;

    @Column(name = "details", length = 500)
    private String details;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    @PrePersist
    public void onPrePersist() {
        if (checkedAt == null) checkedAt = Instant.now();
    }
}

