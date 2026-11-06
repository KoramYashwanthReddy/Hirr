package com.hyrrapp.modules.resumeintelligence.review.dto;

import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewAuditAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewAuditEventDto {
    private Long id;
    private Long stagingId;
    private Long resumeVersionId;
    private Long actorId;
    private String actorEmail;
    private ReviewAuditAction actionType;
    private int revisionNumber;
    private String fieldIdentifier;
    private String previousValue;
    private String newValue;
    private String notes;
    private LocalDateTime createdAt;
}

