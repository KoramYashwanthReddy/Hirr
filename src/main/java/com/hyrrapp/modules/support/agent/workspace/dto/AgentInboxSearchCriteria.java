package com.hyrrapp.modules.support.agent.workspace.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentInboxSearchCriteria {

    private String query;
    private String status;
    private String priority;
    private String severity;
    private String category;
    private String companyId;
    private String queueId;
    private Long assignedAgentId;
    private Boolean unassignedOnly;
    private Instant dateFrom;
    private Instant dateTo;

    @Builder.Default
    private String sortField = "updatedAt";

    @Builder.Default
    private String sortDirection = "DESC";

    @Builder.Default
    private Integer page = 0;

    @Builder.Default
    private Integer size = 10;
}
