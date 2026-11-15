package com.hyrrapp.modules.support.ticket.dto;

import com.hyrrapp.modules.support.ticket.classification.dto.CustomFieldValueDto;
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
public class TicketDto {
    private Long id;
    private String publicReference;
    private Long requesterUserId;
    private String requesterEmail;
    private String requesterName;
    private String companyId;
    private String subject;
    private String description;
    private String status;
    private String priority;
    private String channel;

    // Module 22 Classification fields
    private Long categoryId;
    private String categoryCode;
    private String categoryName;
    private Long subcategoryId;
    private String subcategoryCode;
    private String subcategoryName;
    private List<String> tags;
    private List<CustomFieldValueDto> customFields;

    // Module 23 Priority, Severity, Urgency & Customer Impact
    private String severity;
    private String urgency;
    private String customerImpact;
    private String customerReportedUrgency;
    private String customerReportedImpact;
    private String recommendedPriority;
    private String priorityOverrideReason;

    // Module 24 Ticket Lifecycle & State Machine
    private String resolutionSummary;
    private String waitingReason;
    private Instant resolvedAt;
    private Instant closedAt;

    // Module 32 Support Queue Management & Routing
    private String assignedQueueId;
    private String assignedQueueName;

    // SRUI-09 Team Assignment & Scope
    private String assignedTeamId;
    private String assignedTeamName;

    // Module 33 Agent Ownership & Ticket Transfer
    private Long assignedAgentId;
    private String assignedAgentName;
    private String assignedAgentEmail;
    private Instant assignedAt;

    private Instant createdAt;
    private Instant updatedAt;
    private long version;
}
