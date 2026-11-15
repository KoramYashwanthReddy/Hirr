package com.hyrrapp.modules.support.workload.dto;

import java.util.List;

public class TeamWorkloadSummaryDto {
    private int totalAgents;
    private int availableAgents;
    private int busyAgents;
    private int awayAgents;
    private int offlineAgents;
    private int totalCapacity;
    private int totalAssignedActiveTickets;
    private double teamUtilizationPercent;
    private int overCapacityAgentCount;
    private List<AgentWorkloadDto> agents;

    public TeamWorkloadSummaryDto() {}

    public TeamWorkloadSummaryDto(int totalAgents, int availableAgents, int busyAgents,
                                  int awayAgents, int offlineAgents, int totalCapacity,
                                  int totalAssignedActiveTickets, double teamUtilizationPercent,
                                  int overCapacityAgentCount, List<AgentWorkloadDto> agents) {
        this.totalAgents = totalAgents;
        this.availableAgents = availableAgents;
        this.busyAgents = busyAgents;
        this.awayAgents = awayAgents;
        this.offlineAgents = offlineAgents;
        this.totalCapacity = totalCapacity;
        this.totalAssignedActiveTickets = totalAssignedActiveTickets;
        this.teamUtilizationPercent = teamUtilizationPercent;
        this.overCapacityAgentCount = overCapacityAgentCount;
        this.agents = agents;
    }

    public int getTotalAgents() { return totalAgents; }
    public void setTotalAgents(int totalAgents) { this.totalAgents = totalAgents; }

    public int getAvailableAgents() { return availableAgents; }
    public void setAvailableAgents(int availableAgents) { this.availableAgents = availableAgents; }

    public int getBusyAgents() { return busyAgents; }
    public void setBusyAgents(int busyAgents) { this.busyAgents = busyAgents; }

    public int getAwayAgents() { return awayAgents; }
    public void setAwayAgents(int awayAgents) { this.awayAgents = awayAgents; }

    public int getOfflineAgents() { return offlineAgents; }
    public void setOfflineAgents(int offlineAgents) { this.offlineAgents = offlineAgents; }

    public int getTotalCapacity() { return totalCapacity; }
    public void setTotalCapacity(int totalCapacity) { this.totalCapacity = totalCapacity; }

    public int getTotalAssignedActiveTickets() { return totalAssignedActiveTickets; }
    public void setTotalAssignedActiveTickets(int totalAssignedActiveTickets) { this.totalAssignedActiveTickets = totalAssignedActiveTickets; }

    public double getTeamUtilizationPercent() { return teamUtilizationPercent; }
    public void setTeamUtilizationPercent(double teamUtilizationPercent) { this.teamUtilizationPercent = teamUtilizationPercent; }

    public int getOverCapacityAgentCount() { return overCapacityAgentCount; }
    public void setOverCapacityAgentCount(int overCapacityAgentCount) { this.overCapacityAgentCount = overCapacityAgentCount; }

    public List<AgentWorkloadDto> getAgents() { return agents; }
    public void setAgents(List<AgentWorkloadDto> agents) { this.agents = agents; }
}

