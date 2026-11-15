package com.hyrrapp.modules.support.queue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public class CreateSupportQueueRequest {
    @NotBlank(message = "Queue ID is required")
    @Size(max = 64, message = "Queue ID must not exceed 64 characters")
    private String queueId;

    @NotBlank(message = "Queue name is required")
    @Size(max = 120, message = "Queue name must not exceed 120 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotBlank(message = "Scope type is required (GLOBAL or COMPANY)")
    private String scopeType;

    private String companyId;

    private Boolean enabled;

    private Boolean isDefault;

    private List<String> supportedCategories;

    private List<String> allowedRoles;

    private String departmentId;

    private String teamId;

    private String specialistRoleRequirement;

    public CreateSupportQueueRequest() {}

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

    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    public Boolean getIsDefault() { return isDefault; }
    public void setIsDefault(Boolean isDefault) { this.isDefault = isDefault; }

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
}

