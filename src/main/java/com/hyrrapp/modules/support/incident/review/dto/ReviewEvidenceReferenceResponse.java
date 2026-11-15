package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewEvidenceReferenceResponse {

    private Long id;
    private Long reviewId;
    private String evidenceReference;
    private String evidenceTitle;
    private String evidenceType;
    private String uriOrLocation;
    private String fileHashSha256;
    private String confidentialityLevel;
    private String notes;
    private String uploadedByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

