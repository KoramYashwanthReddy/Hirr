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
public class AutomationEscalationRecordDto {
    private String escalationRecordId;
    private String executionId;
    private String ruleId;
    private int ruleVersion;
    private String ticketReference;
    private String companyId;
    private String triggerType;
    private String triggerEventId;
    private String escalationInstanceId;
    private String targetTeamOrQueue;
    private String escalationReason;
    private String slaClockState;
    private String status;
    private LocalDateTime createdAt;
}

