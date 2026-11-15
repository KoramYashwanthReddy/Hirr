package com.hyrrapp.modules.support.analytics.forecasting.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_forecasting_capacity_audit_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportForecastingAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", nullable = false, length = 128)
    private String userEmail;

    @Column(name = "domain", nullable = false, length = 32)
    private String domain; // DEMAND_FORECAST, CAPACITY_PLANNING, RECURRING_PROBLEMS

    @Column(name = "action", nullable = false, length = 32)
    private String action; // FORECAST_QUERY, SCENARIO_SIMULATION, CANDIDATE_REVIEW

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "filter_params", columnDefinition = "TEXT")
    private String filterParams;

    @Column(name = "execution_duration_ms", nullable = false)
    private Long executionDurationMs;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

