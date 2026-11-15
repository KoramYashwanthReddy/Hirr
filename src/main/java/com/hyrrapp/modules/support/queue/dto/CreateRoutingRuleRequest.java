package com.hyrrapp.modules.support.queue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public class CreateRoutingRuleRequest {
    @NotBlank(message = "Rule ID is required")
    @Size(max = 64, message = "Rule ID must not exceed 64 characters")
    private String ruleId;

    @NotBlank(message = "Rule name is required")
    @Size(max = 120, message = "Rule name must not exceed 120 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotNull(message = "Evaluation priority is required")
    private Integer evaluationPriority;

    private Boolean enabled;

    @NotBlank(message = "Scope type is required")
    private String scopeType;

    private String companyId;

    private List<RuleConditionDto> conditions;

    @NotBlank(message = "Destination queue ID is required")
    @Size(max = 64, message = "Destination queue ID must not exceed 64 characters")
    private String destinationQueueId;

    private Boolean stopProcessing;

    public CreateRoutingRuleRequest() {}

    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getEvaluationPriority() { return evaluationPriority; }
    public void setEvaluationPriority(Integer evaluationPriority) { this.evaluationPriority = evaluationPriority; }

    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }

    public List<RuleConditionDto> getConditions() { return conditions; }
    public void setConditions(List<RuleConditionDto> conditions) { this.conditions = conditions; }

    public String getDestinationQueueId() { return destinationQueueId; }
    public void setDestinationQueueId(String destinationQueueId) { this.destinationQueueId = destinationQueueId; }

    public Boolean getStopProcessing() { return stopProcessing; }
    public void setStopProcessing(Boolean stopProcessing) { this.stopProcessing = stopProcessing; }
}

