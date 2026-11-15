package com.hyrrapp.modules.support.queue.dto;

import java.time.Instant;
import java.util.List;

public class RoutingRuleDto {
    private String ruleId;
    private String name;
    private String description;
    private int evaluationPriority;
    private boolean enabled;
    private String scopeType; // GLOBAL, COMPANY
    private String companyId;
    private List<RuleConditionDto> conditions;
    private String destinationQueueId;
    private boolean stopProcessing;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version;

    public RoutingRuleDto() {}

    public RoutingRuleDto(String ruleId, String name, String description, int evaluationPriority,
                          boolean enabled, String scopeType, String companyId,
                          List<RuleConditionDto> conditions, String destinationQueueId,
                          boolean stopProcessing, Instant createdAt, Instant updatedAt, Long version) {
        this.ruleId = ruleId;
        this.name = name;
        this.description = description;
        this.evaluationPriority = evaluationPriority;
        this.enabled = enabled;
        this.scopeType = scopeType;
        this.companyId = companyId;
        this.conditions = conditions;
        this.destinationQueueId = destinationQueueId;
        this.stopProcessing = stopProcessing;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public int getEvaluationPriority() { return evaluationPriority; }
    public void setEvaluationPriority(int evaluationPriority) { this.evaluationPriority = evaluationPriority; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }

    public List<RuleConditionDto> getConditions() { return conditions; }
    public void setConditions(List<RuleConditionDto> conditions) { this.conditions = conditions; }

    public String getDestinationQueueId() { return destinationQueueId; }
    public void setDestinationQueueId(String destinationQueueId) { this.destinationQueueId = destinationQueueId; }

    public boolean isStopProcessing() { return stopProcessing; }
    public void setStopProcessing(boolean stopProcessing) { this.stopProcessing = stopProcessing; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}

