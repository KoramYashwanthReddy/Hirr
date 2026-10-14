package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
public class EvidenceExportRequest {
    @NotNull(message = "Export format is required (CSV or JSON)")
    private String format = "CSV";

    private GovernanceEventType eventType;
    private GovernanceEventSeverity severity;
    private GovernanceOutcome outcome;
    private String resourceType;
    private String query;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime from;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime to;

    private Integer maxRows = 2000;
    private String reason;
}
