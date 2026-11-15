package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewFindingResponse {

    private Long id;
    private Long reviewId;
    private String findingReference;
    private String findingType;
    private String category;
    private String description;
    private String detailedExplanation;
    private Integer sequenceOrder;
    private String confidenceLevel;
    private Boolean isPrimaryRootCause;
    private String evidenceSummary;
    private Integer associatedActionCount;
    private String createdByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

