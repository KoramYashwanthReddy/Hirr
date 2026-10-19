package com.hyrrapp.modules.billing.risk;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_risk_signals", indexes = {
        @Index(name = "idx_risk_sig_assess", columnList = "assessment_id"),
        @Index(name = "idx_risk_sig_code", columnList = "signal_code")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskSignalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "signal_id", nullable = false, unique = true, length = 128)
    private String signalId;

    @Column(name = "assessment_id", nullable = false, length = 128)
    private String assessmentId;

    @Column(name = "signal_type", nullable = false, length = 50)
    private String signalType;

    @Column(name = "signal_code", nullable = false, length = 100)
    private String signalCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RiskSignalSeverity severity;

    @Column(name = "score_contribution", nullable = false)
    @Builder.Default
    private Integer scoreContribution = 0;

    @Column(name = "safe_explanation", nullable = false, length = 500)
    private String safeExplanation;

    @Column(name = "evidence_reference", length = 255)
    private String evidenceReference;

    @Column(name = "detection_timestamp", nullable = false)
    private LocalDateTime detectionTimestamp;

    @PrePersist
    public void onPrePersist() {
        if (this.detectionTimestamp == null) {
            this.detectionTimestamp = LocalDateTime.now();
        }
    }
}
