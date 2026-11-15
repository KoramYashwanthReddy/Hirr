package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityCalibrationSessionDto {
    private String sessionId;
    private String title;
    private String description;
    private LocalDateTime scheduledAt;
    private String status;
    private String formId;
    private Integer formVersion;
    private String sampleTicketReference;
    private Double agreementPercentage;
    private String discrepancySummary;
    private String outcomeNotes;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<CalibrationParticipantDto> participants;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CalibrationParticipantDto {
        private Long reviewerId;
        private String reviewerName;
        private String status;
        private Double scoreAwarded;
        private LocalDateTime submittedAt;
    }
}

