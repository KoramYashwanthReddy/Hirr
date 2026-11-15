package com.hyrrapp.modules.support.workload.dto;

import java.util.List;

public class AgentCandidateDto {
    private Long agentUserId;
    private String displayName;
    private String email;
    private String role;
    private String availabilityStatus; // AVAILABLE, BUSY, AWAY, OFFLINE
    private int activeTickets;
    private int maxCapacity;
    private int remainingCapacity;
    private int suitabilityScore; // 0 to 100
    private String scoreExplanation;
    private boolean hasMatchingSkills;
    private List<String> matchedSkills;
    private boolean isQueueMember;
    private boolean eligible;

    public AgentCandidateDto() {}

    public AgentCandidateDto(Long agentUserId, String displayName, String email, String role,
                             String availabilityStatus, int activeTickets, int maxCapacity,
                             int remainingCapacity, int suitabilityScore, String scoreExplanation,
                             boolean hasMatchingSkills, List<String> matchedSkills,
                             boolean isQueueMember, boolean eligible) {
        this.agentUserId = agentUserId;
        this.displayName = displayName;
        this.email = email;
        this.role = role;
        this.availabilityStatus = availabilityStatus;
        this.activeTickets = activeTickets;
        this.maxCapacity = maxCapacity;
        this.remainingCapacity = remainingCapacity;
        this.suitabilityScore = suitabilityScore;
        this.scoreExplanation = scoreExplanation;
        this.hasMatchingSkills = hasMatchingSkills;
        this.matchedSkills = matchedSkills;
        this.isQueueMember = isQueueMember;
        this.eligible = eligible;
    }

    public Long getAgentUserId() { return agentUserId; }
    public void setAgentUserId(Long agentUserId) { this.agentUserId = agentUserId; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getAvailabilityStatus() { return availabilityStatus; }
    public void setAvailabilityStatus(String availabilityStatus) { this.availabilityStatus = availabilityStatus; }

    public int getActiveTickets() { return activeTickets; }
    public void setActiveTickets(int activeTickets) { this.activeTickets = activeTickets; }

    public int getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(int maxCapacity) { this.maxCapacity = maxCapacity; }

    public int getRemainingCapacity() { return remainingCapacity; }
    public void setRemainingCapacity(int remainingCapacity) { this.remainingCapacity = remainingCapacity; }

    public int getSuitabilityScore() { return suitabilityScore; }
    public void setSuitabilityScore(int suitabilityScore) { this.suitabilityScore = suitabilityScore; }

    public String getScoreExplanation() { return scoreExplanation; }
    public void setScoreExplanation(String scoreExplanation) { this.scoreExplanation = scoreExplanation; }

    public boolean isHasMatchingSkills() { return hasMatchingSkills; }
    public void setHasMatchingSkills(boolean hasMatchingSkills) { this.hasMatchingSkills = hasMatchingSkills; }

    public List<String> getMatchedSkills() { return matchedSkills; }
    public void setMatchedSkills(List<String> matchedSkills) { this.matchedSkills = matchedSkills; }

    public boolean isQueueMember() { return isQueueMember; }
    public void setQueueMember(boolean queueMember) { isQueueMember = queueMember; }

    public boolean isEligible() { return eligible; }
    public void setEligible(boolean eligible) { this.eligible = eligible; }
}

