package com.hyrrapp.modules.support.manager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeamOperationalSummaryDto {
    private String teamId;
    private String teamName;
    private String departmentId;
    private String departmentName;
    private String leadEmail;
    private int activeMemberCount;
    private long assignedActiveTickets;
    private long assignedBreachedTickets;
    private long assignedApproachingTickets;
    private long assignedHighPriorityTickets;
    private String status;
}

