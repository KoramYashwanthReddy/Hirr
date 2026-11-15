package com.hyrrapp.modules.support.agent.workspace.dto;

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
public class AgentInboxTicketDto {

    private Long id;
    private String publicReference;
    private String subject;
    private String descriptionPreview;
    private String status;
    private String priority;
    private String severity;
    private String urgency;
    private String customerImpact;
    private Long categoryId;
    private String categoryName;
    private Long subcategoryId;
    private String subcategoryName;
    private List<String> tags;
    private Long requesterUserId;
    private String requesterEmail;
    private String requesterName;
    private String companyId;
    private String channel;
    private String resolutionSummary;
    private String assignedQueueId;
    private String assignedQueueName;
    private Long assignedAgentId;
    private String assignedAgentName;
    private String assignedAgentEmail;
    private Instant assignedAt;
    private Instant createdAt;
    private Instant updatedAt;
    private long version;
}
