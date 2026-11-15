package com.hyrrapp.modules.support.experience.dto;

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
public class RepeatContactDto {
    private String repeatId;
    private String originalTicketReference;
    private Long originalTicketId;
    private String subsequentTicketReference;
    private Long subsequentTicketId;
    private Long customerId;
    private String customerEmail;
    private String companyId;
    private String companyName;
    private String matchingMethod;
    private String matchingConfidence;
    private String matchingReason;
    private Double elapsedHours;
    private String policyVersion;
    private Boolean isResolutionFailure;
    private String status;
    private LocalDateTime detectionTimestamp;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<CorrectionDto> corrections;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CorrectionDto {
        private String originalStatus;
        private String newStatus;
        private String originalConfidence;
        private String newConfidence;
        private String correctionReason;
        private Long actorId;
        private String actorName;
        private LocalDateTime correctedAt;
    }
}

