package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewParticipantResponse {

    private Long id;
    private Long reviewId;
    private String userId;
    private String participantName;
    private String participantEmail;
    private String roleName;
    private String department;
    private Boolean attendedReviewMeeting;
    private String contributionNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

