package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityEventAlertDto {
    private Long incidentId;
    private String fingerprint;
    private String title;
    private String summary;
    private AlertSeverity severity;
    private AlertStatus status;
    private Integer occurrenceCount;
    private LocalDateTime firstDetectedAt;
    private LocalDateTime lastDetectedAt;
}
