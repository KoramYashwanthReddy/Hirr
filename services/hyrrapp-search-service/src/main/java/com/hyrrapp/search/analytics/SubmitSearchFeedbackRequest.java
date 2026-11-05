package com.hyrrapp.search.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for submitting explicit search quality feedback (Module 56).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitSearchFeedbackRequest {

    private String domain;
    private SearchFeedbackCategory category;
    private String searchRequestId;
    private String sessionRef;
    private Integer ratingScore; // Optional rating (1 to 5)
}

