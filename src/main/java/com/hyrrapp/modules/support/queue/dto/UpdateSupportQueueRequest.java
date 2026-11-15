package com.hyrrapp.modules.support.queue.dto;

import jakarta.validation.constraints.Size;
import java.util.List;

public class UpdateSupportQueueRequest {
    @Size(max = 120, message = "Queue name must not exceed 120 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private Boolean enabled;

    private Boolean isDefault;

    private List<String> supportedCategories;

    private List<String> allowedRoles;

    private String departmentId;

    private String teamId;

    private String specialistRoleRequirement;

    public UpdateSupportQueueRequest() {}

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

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

