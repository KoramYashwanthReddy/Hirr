package com.hyrrapp.modules.support.team.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTeamSummaryDto {
    private int totalTeams;
    private int activeTeams;
    private int inactiveTeams;
    private int archivedTeams;
    private int totalMemberships;
    private int activeMemberships;
    private int suspendedMemberships;
    private int globalTeamsCount;
    private int companyTeamsCount;
    private List<String> availableDepartments;
}

