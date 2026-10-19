package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationSignalSummaryDto;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationActivitySignalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class RecommendationActivitySignalServiceImpl implements RecommendationActivitySignalService {

    private final RecommendationActivityRepository activityRepository;
    private final RecommendationImpressionRepository impressionRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final RecommendationSecurityValidator securityValidator;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService> feedbackServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired
    public RecommendationActivitySignalServiceImpl(
            RecommendationActivityRepository activityRepository,
            RecommendationImpressionRepository impressionRepository,
            RecommendationFeedbackRepository feedbackRepository,
            RecommendationSecurityValidator securityValidator,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService> feedbackServiceProvider) {
        this.activityRepository = activityRepository;
        this.impressionRepository = impressionRepository;
        this.feedbackRepository = feedbackRepository;
        this.securityValidator = securityValidator;
        this.feedbackServiceProvider = feedbackServiceProvider;
    }

    public RecommendationActivitySignalServiceImpl(
            RecommendationActivityRepository activityRepository,
            RecommendationImpressionRepository impressionRepository,
            RecommendationFeedbackRepository feedbackRepository,
            RecommendationSecurityValidator securityValidator) {
        this(activityRepository, impressionRepository, feedbackRepository, securityValidator, null);
    }

    private static final Set<RecommendationActivityType> POSITIVE_TYPES = Arrays.stream(RecommendationActivityType.values())
            .filter(RecommendationActivityType::isPositiveSignal)
            .collect(Collectors.toSet());

    private static final Set<RecommendationActivityType> NEGATIVE_TYPES = Arrays.stream(RecommendationActivityType.values())
            .filter(RecommendationActivityType::isNegativeSignal)
            .collect(Collectors.toSet());

    @Override
    @Transactional(readOnly = true)
    public List<Long> getInteractedTargetIds(Long userId, RecommendationCategory category, Collection<RecommendationActivityType> types, LocalDateTime since) {
        if (userId == null || category == null || types == null || types.isEmpty()) {
            return Collections.emptyList();
        }
        LocalDateTime cutoff = since != null ? since : LocalDateTime.now().minusDays(30);
        return activityRepository.findDistinctTargetIds(userId, category, types, cutoff);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> getPositiveSignalTargetIds(Long userId, RecommendationCategory category, LocalDateTime since) {
        return getInteractedTargetIds(userId, category, POSITIVE_TYPES, since);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> getNegativeSignalTargetIds(Long userId, RecommendationCategory category, LocalDateTime since) {
        if (userId == null || category == null) {
            return Collections.emptyList();
        }

        LocalDateTime cutoff = since != null ? since : LocalDateTime.now().minusDays(90);
        Set<Long> suppressedIds = new HashSet<>(getInteractedTargetIds(userId, category, NEGATIVE_TYPES, cutoff));

        // Union with explicit feedback dismissals
        try {
            com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService feedbackService = 
                    (feedbackServiceProvider != null) ? feedbackServiceProvider.getIfAvailable() : null;
            if (feedbackService != null) {
                suppressedIds.addAll(feedbackService.getSuppressedTargetIds(userId, category));
            } else {
                suppressedIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                        userId, category, FeedbackType.DISMISS));
                suppressedIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                        userId, category, FeedbackType.NOT_RELEVANT));
                suppressedIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                        userId, category, FeedbackType.NOT_INTERESTED));
            }
        } catch (Exception e) {
            log.debug("Non-fatal: could not query feedback service for negative signals: {}", e.getMessage());
        }

        return new ArrayList<>(suppressedIds);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> getCategoryInteractionCounts(Long userId, LocalDateTime since) {
        if (userId == null) {
            return Collections.emptyMap();
        }
        LocalDateTime cutoff = since != null ? since : LocalDateTime.now().minusDays(30);
        List<Object[]> rows = activityRepository.countActivitiesGroupedByCategory(userId, cutoff);
        Map<String, Long> counts = new HashMap<>();
        for (Object[] row : rows) {
            if (row != null && row.length >= 2 && row[0] != null) {
                counts.put(row[0].toString(), ((Number) row[1]).longValue());
            }
        }
        return counts;
    }

    @Override
    @Transactional(readOnly = true)
    public RecommendationSignalSummaryDto getSignalSummary(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to retrieve recommendation signal summary");
        }
        securityValidator.assertUserNotAdmin(principal);

        Long userId = principal.getId();
        LocalDateTime since30Days = LocalDateTime.now().minusDays(30);

        long totalImpressions = impressionRepository.countByUserId(userId);
        long totalActivities = activityRepository.countByUserId(userId);

        Map<String, Long> categoryCounts = getCategoryInteractionCounts(userId, since30Days);

        Map<String, List<Long>> recentPositives = new HashMap<>();
        Map<String, List<Long>> recentNegatives = new HashMap<>();

        long positiveCount = 0;
        long negativeCount = 0;

        for (RecommendationCategory cat : RecommendationCategory.values()) {
            List<Long> pos = getPositiveSignalTargetIds(userId, cat, since30Days);
            if (!pos.isEmpty()) {
                recentPositives.put(cat.name(), pos);
                positiveCount += pos.size();
            }

            List<Long> neg = getNegativeSignalTargetIds(userId, cat, since30Days);
            if (!neg.isEmpty()) {
                recentNegatives.put(cat.name(), neg);
                negativeCount += neg.size();
            }
        }

        return RecommendationSignalSummaryDto.builder()
                .userId(userId)
                .totalImpressions(totalImpressions)
                .totalActivities(totalActivities)
                .positiveSignalsCount(positiveCount)
                .negativeSignalsCount(negativeCount)
                .categoryActivityCounts(categoryCounts)
                .recentPositiveTargetIds(recentPositives)
                .recentNegativeTargetIds(recentNegatives)
                .build();
    }
}
