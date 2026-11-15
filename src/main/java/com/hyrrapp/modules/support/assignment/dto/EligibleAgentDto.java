package com.hyrrapp.modules.support.assignment.dto;

import java.util.List;

public class EligibleAgentDto {
    private Long userId;
    private String email;
    private String displayName;
    private String role;
    private String companyScope;
    private boolean active;
    private List<String> assignedQueues;

    public EligibleAgentDto() {}

    public EligibleAgentDto(Long userId, String email, String displayName, String role,
                            String companyScope, boolean active, List<String> assignedQueues) {
        this.userId = userId;
        this.email = email;
        this.displayName = displayName;
        this.role = role;
        this.companyScope = companyScope;
        this.active = active;
        this.assignedQueues = assignedQueues;
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getCompanyScope() { return companyScope; }
    public void setCompanyScope(String companyScope) { this.companyScope = companyScope; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public List<String> getAssignedQueues() { return assignedQueues; }
    public void setAssignedQueues(List<String> assignedQueues) { this.assignedQueues = assignedQueues; }
}

