package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeamSectionStatsResponse {
    private Long totalMembersCount;
    private Long activeMembersCount;
    private Long pendingInvitationsCount;
    private Long rolesConfiguredCount;
    private Long deletedMembersCount;

    private Map<String, Long> departmentBreakdown;
    private Map<String, Long> roleBreakdown;
}
