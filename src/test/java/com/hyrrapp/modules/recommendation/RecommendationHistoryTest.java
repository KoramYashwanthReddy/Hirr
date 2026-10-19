package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.recommendation.dto.response.RecommendationHistoryDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationHistory;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Recommendation Engine - Module 05: Recommendation History Entity & DTO Tests")
class RecommendationHistoryTest {

    @Test
    @DisplayName("Should initialize RecommendationHistory with default retention expiresAt on pre-persist")
    void shouldInitializeHistoryWithDefaultRetention() {
        RecommendationHistory history = RecommendationHistory.builder()
                .userId(501L)
                .category(RecommendationCategory.JOBS)
                .targetId(1001L)
                .matchScore(88.5)
                .trackingId("trk-abc-123")
                .build();

        history.onCreate();

        assertEquals(501L, history.getUserId());
        assertEquals(RecommendationCategory.JOBS, history.getCategory());
        assertEquals(1001L, history.getTargetId());
        assertEquals(88.5, history.getMatchScore());
        assertEquals("v1.0-hybrid", history.getAlgorithmVersion());
        assertNotNull(history.getCreatedAt());
        assertNotNull(history.getExpiresAt());
        assertTrue(history.getExpiresAt().isAfter(history.getCreatedAt().plusDays(88)));
    }

    @Test
    @DisplayName("Should map to RecommendationHistoryDto accurately")
    void shouldMapToDto() {
        LocalDateTime now = LocalDateTime.now();
        RecommendationHistoryDto dto = RecommendationHistoryDto.builder()
                .id(99L)
                .userId(502L)
                .category(RecommendationCategory.CANDIDATES)
                .targetId(2002L)
                .matchScore(92.0)
                .algorithmVersion("v2.1-ensemble")
                .trackingId("trk-xyz-789")
                .companyId(303L)
                .createdAt(now)
                .expiresAt(now.plusDays(60))
                .build();

        assertEquals(99L, dto.getId());
        assertEquals(502L, dto.getUserId());
        assertEquals(RecommendationCategory.CANDIDATES, dto.getCategory());
        assertEquals(2002L, dto.getTargetId());
        assertEquals(92.0, dto.getMatchScore());
        assertEquals("v2.1-ensemble", dto.getAlgorithmVersion());
        assertEquals("trk-xyz-789", dto.getTrackingId());
        assertEquals(303L, dto.getCompanyId());
    }
}
