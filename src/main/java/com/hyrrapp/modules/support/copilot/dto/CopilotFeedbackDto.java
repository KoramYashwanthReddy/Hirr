package com.hyrrapp.modules.support.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotFeedbackDto {
    private String feedbackId;
    private String ticketReference;
    private String companyId;
    private String targetType;
    private String targetId;
    private String usefulness;
    private String relevance;
    private String supportQuality;
    private String correctness;
    private String decision;
    private boolean editedBeforeUse;
    private String rejectionReason;
    private List<String> linkedSourceRefs;
    private String agentId;
    private Instant createdAt;
}

