package com.hyrrapp.modules.referral.event.dto;

import com.hyrrapp.modules.referral.event.model.EventFailureClassification;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentEventFailureDto {
    private Long id;
    private String eventId;
    private String eventType;
    private String aggregateType;
    private Long aggregateId;
    private String tenantId;
    private EventFailureClassification failureClassification;
    private String errorMessage;
    private String stackTrace;
    private Integer attemptCount;
    private String payloadSnapshot;
    private String correlationId;
    private Boolean resolved;
    private LocalDateTime resolvedAt;
    private Long resolvedByUserId;
    private String resolutionNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

