package com.hyrrapp.modules.superadmin.operations.dto;

import com.hyrrapp.modules.superadmin.operations.enums.IncidentCategory;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentLifecycleStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentSeverity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminIncidentDto {
    private Long id;
    private String incidentId;
    private String title;
    private String description;
    private IncidentCategory category;
    private IncidentSeverity severity;
    private IncidentLifecycleStatus status;
    private String affectedService;
    private Long tenantId;
    private String assignedTo;
    private String reportedBy;
    private String linkedAlertId;
    private String correlationId;
    private String traceId;
    private String resolutionSummary;
    private String rootCause;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime acknowledgedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
    private List<AdminIncidentTimelineDto> timeline;
}

