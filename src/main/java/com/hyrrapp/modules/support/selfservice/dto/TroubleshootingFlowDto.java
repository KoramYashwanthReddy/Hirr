package com.hyrrapp.modules.support.selfservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingFlowDto {
    private String flowId;
    private String title;
    private String description;
    private String issueType;
    private String applicableContext;
    private String targetRole;
    private String lifecycleState; // DRAFT, PUBLISHED, ARCHIVED
    private String entryNodeId;

    @Builder.Default
    private List<TroubleshootingNodeDto> nodes = new ArrayList<>();

    private int flowVersion;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

