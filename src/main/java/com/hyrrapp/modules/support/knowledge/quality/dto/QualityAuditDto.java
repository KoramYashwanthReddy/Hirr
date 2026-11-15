package com.hyrrapp.modules.support.knowledge.quality.dto;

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
public class QualityAuditDto {
    private String auditId;
    private String articleId;
    private String articleTitle;
    private int revisionNumber;
    private String auditType;
    private String auditorId;
    private String auditorName;
    private String auditStatus;

    @Builder.Default
    private List<AuditChecklistItemDto> checklist = new ArrayList<>();

    private int totalScore;
    private String conclusionNotes;
    private int findingsCount;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}

