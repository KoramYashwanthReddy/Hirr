package com.hyrrapp.modules.support.sla.compliance.dto;

import com.hyrrapp.modules.support.sla.compliance.investigation.dto.InvestigationStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachReason;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BreachReportItemDto {

    private String breachId;
    private String ticketReference;
    private String ticketSubject;
    private String companyId;
    private SlaCommitmentType commitmentType;
    private String priority;
    private String categoryName;
    private String assignedQueueName;
    private String assignedTeamName;
    private Instant deadline;
    private Instant breachConfirmedAt;
    private long overdueMinutes;
    private BreachReason breachReason;
    private BreachStatus status;
    private boolean hasEscalation;
    private Integer escalationLevel;
    private String investigationId;
    private InvestigationStatus investigationStatus;
}

