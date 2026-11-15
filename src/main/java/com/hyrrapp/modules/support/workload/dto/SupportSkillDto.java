package com.hyrrapp.modules.support.workload.dto;

public class SupportSkillDto {
    private Long id;
    private String skillCode;
    private String skillName;
    private String description;
    private String companyScope;
    private boolean active;

    public SupportSkillDto() {}

    public SupportSkillDto(Long id, String skillCode, String skillName, String description, String companyScope, boolean active) {
        this.id = id;
        this.skillCode = skillCode;
        this.skillName = skillName;
        this.description = description;
        this.companyScope = companyScope;
        this.active = active;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSkillCode() { return skillCode; }
    public void setSkillCode(String skillCode) { this.skillCode = skillCode; }

    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCompanyScope() { return companyScope; }
    public void setCompanyScope(String companyScope) { this.companyScope = companyScope; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}

