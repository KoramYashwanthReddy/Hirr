package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Recommendation Persistence Entity Contract Tests")
class RecommendationPersistenceEntityTest {

    @Test
    @DisplayName("Should instantiate and verify RecommendationFeedback entity fields and lifecycle")
    void shouldVerifyRecommendationFeedbackEntity() {
        RecommendationFeedback feedback = RecommendationFeedback.builder()
                .userId(1001L)
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .feedbackType(FeedbackType.RELEVANT)
                .reason("Direct skill and location match")
                .trackingId("trk-feed-1001-501")
                .companyId(42L)
                .build();

        // Simulate @PrePersist
        feedback.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        feedback.setUpdatedAt(LocalDateTime.now().minusMinutes(5));

        assertThat(feedback.getUserId()).isEqualTo(1001L);
        assertThat(feedback.getCategory()).isEqualTo(RecommendationCategory.JOBS);
        assertThat(feedback.getTargetId()).isEqualTo(501L);
        assertThat(feedback.getFeedbackType()).isEqualTo(FeedbackType.RELEVANT);
        assertThat(feedback.getReason()).isEqualTo("Direct skill and location match");
        assertThat(feedback.getTrackingId()).isEqualTo("trk-feed-1001-501");
        assertThat(feedback.getCompanyId()).isEqualTo(42L);

        // Update state
        feedback.setFeedbackType(FeedbackType.SAVE);
        feedback.setUpdatedAt(LocalDateTime.now());

        assertThat(feedback.getFeedbackType()).isEqualTo(FeedbackType.SAVE);
        assertThat(feedback.getUpdatedAt()).isAfterOrEqualTo(feedback.getCreatedAt());
    }

    @Test
    @DisplayName("Should instantiate and verify RecommendationImpression entity fields")
    void shouldVerifyRecommendationImpressionEntity() {
        LocalDateTime now = LocalDateTime.now();
        RecommendationImpression impression = RecommendationImpression.builder()
                .userId(2002L)
                .category(RecommendationCategory.COMPANIES)
                .targetId(88L)
                .trackingId("trk-imp-2002-88")
                .sourcePlacement("DISCOVERY_COMPANIES_PAGE")
                .createdAt(now)
                .build();

        assertThat(impression.getUserId()).isEqualTo(2002L);
        assertThat(impression.getCategory()).isEqualTo(RecommendationCategory.COMPANIES);
        assertThat(impression.getTargetId()).isEqualTo(88L);
        assertThat(impression.getTrackingId()).isEqualTo("trk-imp-2002-88");
        assertThat(impression.getSourcePlacement()).isEqualTo("DISCOVERY_COMPANIES_PAGE");
        assertThat(impression.getCreatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Should instantiate and verify UserSavedJob entity fields")
    void shouldVerifyUserSavedJobEntity() {
        LocalDateTime now = LocalDateTime.now();
        UserSavedJob savedJob = UserSavedJob.builder()
                .userId(3003L)
                .jobId(777L)
                .createdAt(now)
                .build();

        assertThat(savedJob.getUserId()).isEqualTo(3003L);
        assertThat(savedJob.getJobId()).isEqualTo(777L);
        assertThat(savedJob.getCreatedAt()).isEqualTo(now);
    }
}
