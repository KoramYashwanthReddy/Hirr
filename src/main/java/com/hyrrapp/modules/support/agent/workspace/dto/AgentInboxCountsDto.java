package com.hyrrapp.modules.support.agent.workspace.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentInboxCountsDto {

    private long all;
    private long open;
    private long inProgress;
    private long waiting;
    private long resolved;
    private long closed;
    private long criticalPriority;
    private long sev1Count;
}

