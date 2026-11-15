package com.hyrrapp.modules.support.omnichannel.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiateChannelHandoffRequest {

    @NotBlank(message = "Source channel is required")
    private String sourceChannel;

    @NotBlank(message = "Target channel is required")
    private String targetChannel;

    @NotBlank(message = "Target customer endpoint is required")
    private String targetEndpoint;

    @NotBlank(message = "Handoff reason is required")
    @Size(min = 5, max = 1000, message = "Handoff reason must be between 5 and 1000 characters")
    private String handoffReason;

    private Long assignedAgentId;
    private String assignedAgentEmail;
}

