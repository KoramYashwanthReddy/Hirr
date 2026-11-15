package com.hyrrapp.modules.support.workload.dto;

import java.time.Instant;

public class AgentAvailabilityDto {
    private Long userId;
    private String displayName;
    private String email;
    private String role;
    private String companyScope;
    private String status; // AVAILABLE, BUSY, AWAY, OFFLINE
    private String statusReason;
    private int maxCapacity;
    private int activeTicketsCount;
    private int remainingCapacity;
    private Instant lastUpdatedAt;
    private Long updatedByUserId;
    private Long version;

    public AgentAvailabilityDto() {}

    public AgentAvailabilityDto(Long userId, String displayName, String email, String role,
                                String companyScope, String status, String statusReason,
                                int maxCapacity, int activeTicketsCount, int remainingCapacity,
                                Instant lastUpdatedAt, Long updatedByUserId, Long version) {
        this.userId = userId;
        this.displayName = displayName;
        this.email = email;
        this.role = role;
        this.companyScope = companyScope;
        this.status = status;
        this.statusReason = statusReason;
        this.maxCapacity = maxCapacity;
        this.activeTicketsCount = activeTicketsCount;
        this.remainingCapacity = remainingCapacity;
        this.lastUpdatedAt = lastUpdatedAt;
        this.updatedByUserId = updatedByUserId;
        this.version = version;
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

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

    public int getActiveTicketsCount() { return activeTicketsCount; }
    public void setActiveTicketsCount(int activeTicketsCount) { this.activeTicketsCount = activeTicketsCount; }

    public int getRemainingCapacity() { return remainingCapacity; }
    public void setRemainingCapacity(int remainingCapacity) { this.remainingCapacity = remainingCapacity; }

    public Instant getLastUpdatedAt() { return lastUpdatedAt; }
    public void setLastUpdatedAt(Instant lastUpdatedAt) { this.lastUpdatedAt = lastUpdatedAt; }

    public Long getUpdatedByUserId() { return updatedByUserId; }
    public void setUpdatedByUserId(Long updatedByUserId) { this.updatedByUserId = updatedByUserId; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}

