package com.hyrrapp.common.iam.risk;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.risk.AccessRiskModels.*;

@Entity
@Table(name = "iam_access_risk_scans")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccessRiskScanEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "scan_code", nullable = false, unique = true, length = 64) private String scanCode;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private RiskScopeType scopeType;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "triggered_by") private Long triggeredBy;
    @Enumerated(EnumType.STRING) @Column(name = "scan_mode", nullable = false, length = 20) private ScanMode scanMode;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ScanStatus status;
    @Column(name = "findings_detected", nullable = false) @Builder.Default private int findingsDetected = 0;
    @Column(name = "findings_deduplicated", nullable = false) @Builder.Default private int findingsDeduplicated = 0;
    @Column(name = "started_at", nullable = false) private Instant startedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Column(name = "error_message", length = 500) private String errorMessage;
    @Column(name = "idempotency_key", length = 120) private String idempotencyKey;
}
