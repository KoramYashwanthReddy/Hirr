package com.hyrrapp.modules.support.workload.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class UpdateCapacityRequest {

    @NotNull(message = "Max capacity is required")
    @Min(value = 1, message = "Max capacity must be at least 1")
    @Max(value = 50, message = "Max capacity cannot exceed 50")
    private Integer maxCapacity;

    private String reason;

    public UpdateCapacityRequest() {}

    public UpdateCapacityRequest(Integer maxCapacity, String reason) {
        this.maxCapacity = maxCapacity;
        this.reason = reason;
    }

    public Integer getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(Integer maxCapacity) { this.maxCapacity = maxCapacity; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}

