package com.hyrrapp.modules.support.workload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class UpdateAvailabilityRequest {

    @NotBlank(message = "Availability status is required")
    @Pattern(regexp = "^(AVAILABLE|BUSY|AWAY|OFFLINE)$", message = "Invalid status. Must be AVAILABLE, BUSY, AWAY, or OFFLINE")
    private String status;

    private String statusReason;

    public UpdateAvailabilityRequest() {}

    public UpdateAvailabilityRequest(String status, String statusReason) {
        this.status = status;
        this.statusReason = statusReason;
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getStatusReason() { return statusReason; }
    public void setStatusReason(String statusReason) { this.statusReason = statusReason; }
}

