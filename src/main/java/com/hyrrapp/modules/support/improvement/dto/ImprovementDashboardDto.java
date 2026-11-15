package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImprovementDashboardDto {
    private long activePlans;
    private long pendingApprovalPlans;
    private long openActionItems;
    private long overdueActionItems;
    private long upcomingCoachingSessions;
    private long completedCoachingSessions;
    private long assessmentsDue;
    private long verifiedImprovementsAchieved;
    private long activeProcessInitiatives;
    private long initiativesAwaitingApproval;
}

