package com.hyrrapp.modules.support.selfservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingSessionDto {
    private String sessionId;
    private String flowId;
    private String flowTitle;
    private int flowVersion;
    private Long userId;
    private String userEmail;
    private String companyId;
    private String currentNodeId;
    private TroubleshootingNodeDto currentNode;
    private String sessionStatus; // ACTIVE, COMPLETED, ESCALATED, ABANDONED
    private String finalOutcome; // RESOLVED, NOT_RESOLVED, ESCALATED, ABANDONED
    private int stepsCompleted;

    @Builder.Default
    private List<Map<String, Object>> history = new ArrayList<>();

    private String ticketReference;
    private LocalDateTime startedAt;
    private LocalDateTime lastActivityAt;
    private LocalDateTime completedAt;
}

