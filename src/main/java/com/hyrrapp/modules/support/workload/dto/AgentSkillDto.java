package com.hyrrapp.modules.support.workload.dto;

import java.time.Instant;

public class AgentSkillDto {
    private Long id;
    private Long agentUserId;
    private String skillCode;
    private String skillName;
    private String description;
    private String proficiencyLevel; // NOVICE, INTERMEDIATE, EXPERT
    private String verificationStatus; // PROPOSED, VERIFIED, REJECTED
    private Long verifiedByUserId;
    private Instant verifiedAt;
    private Instant createdAt;

    public AgentSkillDto() {}

    public AgentSkillDto(Long id, Long agentUserId, String skillCode, String skillName,
                         String description, String proficiencyLevel, String verificationStatus,
                         Long verifiedByUserId, Instant verifiedAt, Instant createdAt) {
        this.id = id;
        this.agentUserId = agentUserId;
        this.skillCode = skillCode;
        this.skillName = skillName;
        this.description = description;
        this.proficiencyLevel = proficiencyLevel;
        this.verificationStatus = verificationStatus;
        this.verifiedByUserId = verifiedByUserId;
        this.verifiedAt = verifiedAt;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAgentUserId() { return agentUserId; }
    public void setAgentUserId(Long agentUserId) { this.agentUserId = agentUserId; }

    public String getSkillCode() { return skillCode; }
    public void setSkillCode(String skillCode) { this.skillCode = skillCode; }

    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getProficiencyLevel() { return proficiencyLevel; }
    public void setProficiencyLevel(String proficiencyLevel) { this.proficiencyLevel = proficiencyLevel; }

    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }

    public Long getVerifiedByUserId() { return verifiedByUserId; }
    public void setVerifiedByUserId(Long verifiedByUserId) { this.verifiedByUserId = verifiedByUserId; }

    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

