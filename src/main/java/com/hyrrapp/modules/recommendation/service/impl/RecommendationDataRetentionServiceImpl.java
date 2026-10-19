package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.modules.recommendation.repository.RecommendationHistoryRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.service.RecommendationDataRetentionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationDataRetentionServiceImpl implements RecommendationDataRetentionService {

    private final RecommendationHistoryRepository historyRepository;
    private final RecommendationImpressionRepository impressionRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository activityRepository;

    private static final int DEFAULT_IMPRESSION_RETENTION_DAYS = 180;

    @Override
    @Transactional
    public int executeRetentionCleanup() {
        log.info("Starting recommendation data retention cleanup cycle...");
        int purgedHistory = purgeExpiredHistory();
        int purgedImpressions = purgeOldImpressions(DEFAULT_IMPRESSION_RETENTION_DAYS);
        int purgedActivities = 0;
        if (activityRepository != null) {
            LocalDateTime cutoff = LocalDateTime.now().minusDays(DEFAULT_IMPRESSION_RETENTION_DAYS);
            purgedActivities = activityRepository.deleteOldActivities(cutoff);
            log.info("Purged {} aged recommendation activities (cutoff: {})", purgedActivities, cutoff);
        }
        int total = purgedHistory + purgedImpressions + purgedActivities;
        log.info("Completed recommendation data retention cleanup: purged {} history, {} impressions, {} activities (total: {})",
                purgedHistory, purgedImpressions, purgedActivities, total);
        return total;
    }

    @Override
    @Transactional
    public int purgeOldImpressions(int retentionDays) {
        int days = retentionDays > 0 ? retentionDays : DEFAULT_IMPRESSION_RETENTION_DAYS;
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
        int deleted = impressionRepository.deleteOldImpressions(cutoff);
        log.info("Purged {} aged recommendation impressions older than {} (cutoff: {})", deleted, days, cutoff);
        return deleted;
    }

    @Override
    @Transactional
    public int purgeExpiredHistory() {
        LocalDateTime now = LocalDateTime.now();
        int deleted = historyRepository.deleteExpiredHistory(now);
        log.info("Purged {} expired recommendation history entries (cutoff: {})", deleted, now);
        return deleted;
    }
}
