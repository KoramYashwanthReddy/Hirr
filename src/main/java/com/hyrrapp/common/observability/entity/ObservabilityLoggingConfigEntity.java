package com.hyrrapp.common.observability.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity managing operator-configured dynamic log level overrides with audit history (Module 106).
 */
@Entity
@Table(name = "support_observability_logging_configs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObservabilityLoggingConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "logger_name", nullable = false, unique = true, length = 255)
    private String loggerName;

    @Column(name = "configured_level", nullable = false, length = 32)
    @Builder.Default
    private String configuredLevel = "INFO";

    @Column(name = "effective_level", nullable = false, length = 32)
    @Builder.Default
    private String effectiveLevel = "INFO";

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "updated_by", nullable = false, length = 255)
    @Builder.Default
    private String updatedBy = "system";

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private OffsetDateTime updatedAt = OffsetDateTime.now();
}

