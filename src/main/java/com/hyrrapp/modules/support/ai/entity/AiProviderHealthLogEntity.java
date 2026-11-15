package com.hyrrapp.modules.support.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ai_provider_health_logs",
        indexes = {
                @Index(name = "idx_saiphl_provider_id", columnList = "provider_id"),
                @Index(name = "idx_saiphl_checked_at", columnList = "checked_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiProviderHealthLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // HEALTHY, DEGRADED, UNAVAILABLE, TIMEOUT

    @Column(name = "latency_ms", nullable = false)
    @Builder.Default
    private Long latencyMs = 0L;

    @Column(name = "error_category", length = 64)
    private String errorCategory;

    @Column(name = "diagnostic_details", columnDefinition = "TEXT")
    private String diagnosticDetails;

    @Column(name = "checked_by_user_id", nullable = false, length = 64)
    private String checkedByUserId;

    @CreationTimestamp
    @Column(name = "checked_at", nullable = false, updatable = false)
    private LocalDateTime checkedAt;
}

