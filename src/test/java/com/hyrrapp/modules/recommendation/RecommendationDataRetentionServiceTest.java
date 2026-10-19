package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.recommendation.repository.RecommendationHistoryRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationDataRetentionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 05: Data Retention & Lifecycle Tests")
class RecommendationDataRetentionServiceTest {

    @Mock
    private RecommendationHistoryRepository historyRepository;

    @Mock
    private RecommendationImpressionRepository impressionRepository;

    private RecommendationDataRetentionServiceImpl retentionService;

    @BeforeEach
    void setUp() {
        retentionService = new RecommendationDataRetentionServiceImpl(historyRepository, impressionRepository);
    }

    @Test
    @DisplayName("Should execute automated retention cleanup across history and impressions")
    void shouldExecuteAutomatedRetentionCleanup() {
        when(historyRepository.deleteExpiredHistory(any(LocalDateTime.class))).thenReturn(25);
        when(impressionRepository.deleteOldImpressions(any(LocalDateTime.class))).thenReturn(150);

        int totalPurged = retentionService.executeRetentionCleanup();

        assertEquals(175, totalPurged);
        verify(historyRepository).deleteExpiredHistory(any(LocalDateTime.class));
        verify(impressionRepository).deleteOldImpressions(any(LocalDateTime.class));
    }

    @Test
    @DisplayName("Should purge old impressions based on configurable retention days")
    void shouldPurgeOldImpressions() {
        when(impressionRepository.deleteOldImpressions(any(LocalDateTime.class))).thenReturn(80);

        int purged = retentionService.purgeOldImpressions(90);

        assertEquals(80, purged);
        verify(impressionRepository).deleteOldImpressions(any(LocalDateTime.class));
    }
}
