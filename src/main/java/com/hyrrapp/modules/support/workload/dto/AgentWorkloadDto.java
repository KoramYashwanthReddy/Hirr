package com.hyrrapp.modules.support.workload.dto;

import java.util.List;
import java.util.Map;

public class AgentWorkloadDto {
    private Long agentUserId;
    private String displayName;
    private String email;
    private String role;
    private String companyScope;
    private String status; // AVAILABLE, BUSY, AWAY, OFFLINE
    private String statusReason;
    private int maxCapacity;
    private int activeTicketCount;
    private int remainingCapacity;
    private double utilizationPercent;
    private Map<String, Integer> statusBreakdown;
    private Map<String, Integer> priorityBreakdown;
    private List<String> assignedQueues;
    private List<AgentSkillDto> skills;

    public AgentWorkloadDto() {}

    public AgentWorkloadDto(Long agentUserId, String displayName, String email, String role,
                            String companyScope, String status, String statusReason,
                            int maxCapacity, int activeTicketCount, int remainingCapacity,
                            double utilizationPercent, Map<String, Integer> statusBreakdown,
                            Map<String, Integer> priorityBreakdown, List<String> assignedQueues,
                            List<AgentSkillDto> skills) {
        this.agentUserId = agentUserId;
        this.displayName = displayName;
        this.email = email;
        this.role = role;
        this.companyScope = companyScope;
        this.status = status;
        this.statusReason = statusReason;
        this.maxCapacity = maxCapacity;
        this.activeTicketCount = activeTicketCount;
        this.remainingCapacity = remainingCapacity;
        this.utilizationPercent = utilizationPercent;
        this.statusBreakdown = statusBreakdown;
        this.priorityBreakdown = priorityBreakdown;
        this.assignedQueues = assignedQueues;
        this.skills = skills;
    }

    public Long getAgentUserId() { return agentUserId; }
    public void setAgentUserId(Long agentUserId) { this.agentUserId = agentUserId; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getCompanyScope() { return companyScope; }
    public void setCompanyScope(String companyScope) { this.companyScope = companyScope; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getStatusReason() { return statusReason; }
    public void setStatusReason(String statusReason) { this.statusReason = statusReason; }

    public int getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(int maxCapacity) { this.maxCapacity = maxCapacity; }

    public int getActiveTicketCount() { return activeTicketCount; }
    public void setActiveTicketCount(int activeTicketCount) { this.activeTicketCount = activeTicketCount; }

    public int getRemainingCapacity() { return remainingCapacity; }
    public void setRemainingCapacity(int remainingCapacity) { this.remainingCapacity = remainingCapacity; }

    public double getUtilizationPercent() { return utilizationPercent; }
    public void setUtilizationPercent(double utilizationPercent) { this.utilizationPercent = utilizationPercent; }

    public Map<String, Integer> getStatusBreakdown() { return statusBreakdown; }
    public void setStatusBreakdown(Map<String, Integer> statusBreakdown) { this.statusBreakdown = statusBreakdown; }

    public Map<String, Integer> getPriorityBreakdown() { return priorityBreakdown; }
    public void setPriorityBreakdown(Map<String, Integer> priorityBreakdown) { this.priorityBreakdown = priorityBreakdown; }

    public List<String> getAssignedQueues() { return assignedQueues; }
    public void setAssignedQueues(List<String> assignedQueues) { this.assignedQueues = assignedQueues; }

    public List<AgentSkillDto> getSkills() { return skills; }
    public void setSkills(List<AgentSkillDto> skills) { this.skills = skills; }
}

