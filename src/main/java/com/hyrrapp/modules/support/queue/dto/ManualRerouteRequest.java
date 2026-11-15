package com.hyrrapp.modules.support.queue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ManualRerouteRequest {
    @NotBlank(message = "Destination queue ID is required")
    @Size(max = 64, message = "Destination queue ID must not exceed 64 characters")
    private String destinationQueueId;

    @NotBlank(message = "Reroute reason is required")
    @Size(max = 500, message = "Reroute reason must not exceed 500 characters")
    private String reason;

    public ManualRerouteRequest() {}

    public ManualRerouteRequest(String destinationQueueId, String reason) {
        this.destinationQueueId = destinationQueueId;
        this.reason = reason;
    }

    public String getDestinationQueueId() { return destinationQueueId; }
    public void setDestinationQueueId(String destinationQueueId) { this.destinationQueueId = destinationQueueId; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}

