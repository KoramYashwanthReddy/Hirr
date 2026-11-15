package com.hyrrapp.common.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateExceptionRequest {
    private String assessmentId;
    private String itemId;
    private String reason;
    private String exceptionReason; // alias
    private String compensatingControls;
    private List<String> mitigatingControls; // alias
    private String residualRisk;
    private String justification; // alias
    private Instant expiresAt;

    public String resolveReason() {
        if (reason != null && !reason.isBlank()) return reason;
        return exceptionReason;
    }

    public String resolveCompensatingControls() {
        if (compensatingControls != null && !compensatingControls.isBlank()) return compensatingControls;
        if (mitigatingControls != null && !mitigatingControls.isEmpty()) return String.join("\n", mitigatingControls);
        return justification;
    }

    public String resolveResidualRisk() {
        if (residualRisk != null && !residualRisk.isBlank()) return residualRisk.toUpperCase();
        return "LOW";
    }
}
