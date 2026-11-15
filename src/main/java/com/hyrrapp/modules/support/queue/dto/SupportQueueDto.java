package com.hyrrapp.modules.support.queue.dto;

import java.time.Instant;
import java.util.List;

public class SupportQueueDto {
    private String queueId;
    private String name;
    private String description;
    private String scopeType; // GLOBAL, COMPANY
    private String companyId;
    private boolean enabled;
    private boolean isDefault;
    private List<String> supportedCategories;
    private List<String> allowedRoles;
    private String departmentId;
    private String teamId;
    private String specialistRoleRequirement;
    private int memberCount;
    private int activeTicketCount;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version;

    public SupportQueueDto() {}

    public SupportQueueDto(String queueId, String name, String description, String scopeType,
                           String companyId, boolean enabled, boolean isDefault,
                           List<String> supportedCategories, List<String> allowedRoles,
                           int memberCount, int activeTicketCount,
                           Instant createdAt, Instant updatedAt, Long version) {
        this.queueId = queueId;
        this.name = name;
        this.description = description;
        this.scopeType = scopeType;
        this.companyId = companyId;
        this.enabled = enabled;
        this.isDefault = isDefault;
        this.supportedCategories = supportedCategories;
        this.allowedRoles = allowedRoles;
        this.memberCount = memberCount;
        this.activeTicketCount = activeTicketCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public String getQueueId() { return queueId; }
    public void setQueueId(String queueId) { this.queueId = queueId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }

    public List<String> getSupportedCategories() { return supportedCategories; }
    public void setSupportedCategories(List<String> supportedCategories) { this.supportedCategories = supportedCategories; }

    public List<String> getAllowedRoles() { return allowedRoles; }
    public void setAllowedRoles(List<String> allowedRoles) { this.allowedRoles = allowedRoles; }

    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }

    public String getTeamId() { return teamId; }
    public void setTeamId(String teamId) { this.teamId = teamId; }

    public String getSpecialistRoleRequirement() { return specialistRoleRequirement; }
    public void setSpecialistRoleRequirement(String specialistRoleRequirement) { this.specialistRoleRequirement = specialistRoleRequirement; }

    public int getMemberCount() { return memberCount; }
    public void setMemberCount(int memberCount) { this.memberCount = memberCount; }

    public int getActiveTicketCount() { return activeTicketCount; }
    public void setActiveTicketCount(int activeTicketCount) { this.activeTicketCount = activeTicketCount; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}

