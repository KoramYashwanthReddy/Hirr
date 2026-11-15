package com.hyrrapp.modules.support.customer.feedback.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportFeedbackRecordDto {

    private String feedbackId;
    private Long ticketId;
    private String publicReference;
    private Long requesterUserId;
    private String requesterEmail;
    private String requesterName;
    private Integer rating;
    private String ratingLabel;
    private String feedbackCategory;
    private String feedbackCategoryLabel;
    private String comment;
    private Instant createdAt;
}

