package com.hyrrapp.modules.user.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProfileConsistencyDto {

    private Long userId;
    private boolean entitlementGranted; // true if PRO or PREMIUM (AI_RESUME_INSIGHTS)
    private boolean hasResumeDocument;
    private String primaryResumeFilename;
    private LocalDateTime primaryResumeUploadedAt;
    private Long fileSizeBytes;
    private LocalDateTime profileLastUpdatedAt;
    private int consistencyScore; // 0 - 100
    private String alignmentStatus; // SYNCED, ATTENTION_RECOMMENDED, NO_RESUME
    private List<ConsistencyFindingDto> findings;
    private String upgradePrompt; // null if entitled, else explains AI_RESUME_INSIGHTS upgrade

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConsistencyFindingDto {
        private String type; // DATE_STALENESS, MISSING_RESUME, TITLE_MISMATCH, INDUSTRY_ALIGNMENT, MULTIPLE_RESUMES
        private String severity; // HIGH, MEDIUM, INFO
        private String title;
        private String observation;
        private String suggestedAction;
    }
}
