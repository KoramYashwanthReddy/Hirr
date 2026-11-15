package com.hyrrapp.modules.support.queue.dto;

import jakarta.validation.constraints.Size;
import java.util.List;

public class UpdateRoutingRuleRequest {
    @Size(max = 120, message = "Rule name must not exceed 120 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private Integer evaluationPriority;

    private Boolean enabled;

    private List<RuleConditionDto> conditions;

    @Size(max = 64, message = "Destination queue ID must not exceed 64 characters")
    private String destinationQueueId;

    private Boolean stopProcessing;

    public UpdateRoutingRuleRequest() {}

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getEvaluationPriority() { return evaluationPriority; }
    public void setEvaluationPriority(Integer evaluationPriority) { this.evaluationPriority = evaluationPriority; }

    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    public List<RuleConditionDto> getConditions() { return conditions; }
    public void setConditions(List<RuleConditionDto> conditions) { this.conditions = conditions; }

    public String getDestinationQueueId() { return destinationQueueId; }
    public void setDestinationQueueId(String destinationQueueId) { this.destinationQueueId = destinationQueueId; }

    public Boolean getStopProcessing() { return stopProcessing; }
    public void setStopProcessing(Boolean stopProcessing) { this.stopProcessing = stopProcessing; }
}

