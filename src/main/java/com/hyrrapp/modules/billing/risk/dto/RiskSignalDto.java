package com.hyrrapp.modules.billing.risk.dto;

import com.hyrrapp.modules.billing.risk.RiskSignalSeverity;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskSignalDto {

    private String signalId;
    private String signalType;
    private String signalCode;
    private RiskSignalSeverity severity;
    private Integer scoreContribution;
    private String safeExplanation;
    private String evidenceReference;
    private LocalDateTime detectionTimestamp;
}
