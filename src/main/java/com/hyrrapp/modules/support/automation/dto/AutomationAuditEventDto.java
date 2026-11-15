package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationAuditEventDto {
    private String eventId;
    private String ruleId;
    private String action;
    private Long actorId;
    private String actorName;
    private String summary;
    private LocalDateTime createdAt;
}

