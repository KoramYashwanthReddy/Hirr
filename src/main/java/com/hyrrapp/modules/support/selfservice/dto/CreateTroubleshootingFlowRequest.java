package com.hyrrapp.modules.support.selfservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTroubleshootingFlowRequest {

    @NotBlank(message = "Flow ID is required")
    @Size(max = 64, message = "Flow ID must not exceed 64 characters")
    private String flowId;

    @NotBlank(message = "Title is required")
    @Size(max = 256, message = "Title must not exceed 256 characters")
    private String title;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    @NotBlank(message = "Issue type is required")
    @Size(max = 64, message = "Issue type must not exceed 64 characters")
    private String issueType;

    @NotBlank(message = "Applicable context is required")
    @Size(max = 64, message = "Applicable context must not exceed 64 characters")
    private String applicableContext;

    @Size(max = 64, message = "Target role must not exceed 64 characters")
    private String targetRole;

    @NotBlank(message = "Entry node ID is required")
    @Size(max = 64, message = "Entry node ID must not exceed 64 characters")
    private String entryNodeId;

    @NotEmpty(message = "Flow must contain at least one node")
    @Builder.Default
    private List<TroubleshootingNodeDto> nodes = new ArrayList<>();
}

