package com.hyrrapp.common.observability.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity persisting captured diagnostic traces and span waterfalls for operational investigations (Module 106).
 */
@Entity
@Table(name = "support_observability_investigation_traces")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObservabilityInvestigationTraceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trace_id", nullable = false, length = 64)
    private String traceId;

    @Column(name = "span_id", nullable = false, length = 32)
    private String spanId;

    @Column(name = "parent_span_id", length = 32)
    private String parentSpanId;

    @Column(name = "correlation_id", nullable = false, length = 64)
    private String correlationId;

    @Column(name = "service_name", nullable = false, length = 128)
    @Builder.Default
    private String serviceName = "hyrrapp-backend";

    @Column(name = "operation_name", nullable = false, length = 255)
    private String operationName;

    @Column(name = "span_kind", nullable = false, length = 32)
    @Builder.Default
    private String spanKind = "SERVER";

    @Column(name = "status_code", nullable = false, length = 32)
    @Builder.Default
    private String statusCode = "OK";

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private Long durationMs = 0L;

    @Column(name = "attributes_json", columnDefinition = "TEXT")
    private String attributesJson;

    @Column(name = "events_json", columnDefinition = "TEXT")
    private String eventsJson;

    @Column(name = "recorded_by", length = 255)
    private String recordedBy;

    @Column(name = "recorded_at", nullable = false)
    @Builder.Default
    private OffsetDateTime recordedAt = OffsetDateTime.now();
}

