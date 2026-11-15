package com.hyrrapp.modules.support.assignment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class UnassignTicketRequest {
    @NotBlank(message = "Unassignment reason is required")
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;

    private Long expectedVersion;

    public UnassignTicketRequest() {}

    public UnassignTicketRequest(String reason, Long expectedVersion) {
        this.reason = reason;
        this.expectedVersion = expectedVersion;
    }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Long getExpectedVersion() { return expectedVersion; }
    public void setExpectedVersion(Long expectedVersion) { this.expectedVersion = expectedVersion; }
}

