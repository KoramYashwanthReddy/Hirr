package com.hyrrapp.modules.support.selfservice.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTroubleshootingFlowRequest {

    @Size(max = 256, message = "Title must not exceed 256 characters")
    private String title;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    @Size(max = 64, message = "Issue type must not exceed 64 characters")
    private String issueType;

    @Size(max = 64, message = "Applicable context must not exceed 64 characters")
    private String applicableContext;

    @Size(max = 64, message = "Target role must not exceed 64 characters")
    private String targetRole;

    @Size(max = 64, message = "Entry node ID must not exceed 64 characters")
    private String entryNodeId;

    private List<TroubleshootingNodeDto> nodes;
}

