package com.hyrrapp.modules.fraudgovernance.dto;

import com.hyrrapp.modules.fraudgovernance.model.MonitoringEventType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonitoringEventDto {
    private Long id;
    private String eventReference;
    private Long ruleId;
    private String ruleCode;
    private Long companyId;
    private MonitoringEventType eventType;
    private String severity;
    private String title;
    private String description;
    private String detailsJson;
    private LocalDateTime createdAt;
}

