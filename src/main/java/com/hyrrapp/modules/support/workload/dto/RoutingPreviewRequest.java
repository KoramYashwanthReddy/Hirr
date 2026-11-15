package com.hyrrapp.modules.support.workload.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoutingPreviewRequest {

    @NotBlank(message = "ticketReference is required")
    private String ticketReference;

    private String targetQueueId;
    private String preferredPolicyId;
}

