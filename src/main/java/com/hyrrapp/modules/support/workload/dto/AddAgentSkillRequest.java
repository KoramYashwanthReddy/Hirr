package com.hyrrapp.modules.support.workload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class AddAgentSkillRequest {

    @NotBlank(message = "Skill code is required")
    private String skillCode;

    @NotBlank(message = "Proficiency level is required")
    @Pattern(regexp = "^(NOVICE|INTERMEDIATE|EXPERT)$", message = "Proficiency level must be NOVICE, INTERMEDIATE, or EXPERT")
    private String proficiencyLevel = "INTERMEDIATE";

    public AddAgentSkillRequest() {}

    public AddAgentSkillRequest(String skillCode, String proficiencyLevel) {
        this.skillCode = skillCode;
        this.proficiencyLevel = proficiencyLevel;
    }

    public String getSkillCode() { return skillCode; }
    public void setSkillCode(String skillCode) { this.skillCode = skillCode; }

    public String getProficiencyLevel() { return proficiencyLevel; }
    public void setProficiencyLevel(String proficiencyLevel) { this.proficiencyLevel = proficiencyLevel; }
}

