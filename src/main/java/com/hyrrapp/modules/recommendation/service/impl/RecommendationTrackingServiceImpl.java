package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.ActivityRecordRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchActivityRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchImpressionRequest;
import com.hyrrapp.modules.recommendation.dto.request.ImpressionRecordRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationActivityDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationActivity;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationTrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationTrackingServiceImpl implements RecommendationTrackingService {

    private final RecommendationImpressionRepository impressionRepository;
    private final RecommendationActivityRepository activityRepository;
    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationMapper recommendationMapper;
    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    private static final int MAX_BATCH_SIZE = 100;

    @Override
    @Transactional
    public RecommendationImpression recordImpression(UserPrincipal principal, ImpressionRecordRequest request) {
        validateUser(principal);
        if (request == null || request.getCategory() == null || request.getTargetId() == null) {
            throw new IllegalArgumentException("Impression request must include valid category and target ID");
        }

        Long userId = principal.getId();

        // Idempotency check: prevent duplicate writes during client rerenders
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<RecommendationImpression> existing = impressionRepository.findByUserIdAndIdempotencyKey(
                    userId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.debug("Skipping duplicate impression record for key '{}'", request.getIdempotencyKey());
                return existing.get();
            }
        }

        RecommendationImpression entity = recommendationMapper.toImpressionEntity(userId, request);
        if (entity.getTrackingId() == null || entity.getTrackingId().isBlank()) {
            entity.setTrackingId(UUID.randomUUID().toString());
        }
        if (entity.getSourcePlacement() == null || entity.getSourcePlacement().isBlank()) {
            entity.setSourcePlacement("DEFAULT_FEED");
        }

        return impressionRepository.save(entity);
    }

    @Override
    @Transactional
    public List<RecommendationImpression> recordBatchImpressions(UserPrincipal principal, BatchImpressionRequest batchRequest) {
        validateUser(principal);
        if (batchRequest == null || batchRequest.getImpressions() == null || batchRequest.getImpressions().isEmpty()) {
            return Collections.emptyList();
        }

        if (batchRequest.getImpressions().size() > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("Batch size exceeds maximum limit of " + MAX_BATCH_SIZE + " items");
        }

        Long userId = principal.getId();
        Set<String> seenKeys = new HashSet<>();
        List<RecommendationImpression> entitiesToPersist = new ArrayList<>();

        for (ImpressionRecordRequest item : batchRequest.getImpressions()) {
            if (item == null || item.getCategory() == null || item.getTargetId() == null) {
                continue;
            }

            // In-batch and database deduplication
            if (item.getIdempotencyKey() != null && !item.getIdempotencyKey().isBlank()) {
                String trimmedKey = item.getIdempotencyKey().trim();
                if (seenKeys.contains(trimmedKey)) {
                    continue;
                }
                seenKeys.add(trimmedKey);

                if (impressionRepository.existsByUserIdAndIdempotencyKey(userId, trimmedKey)) {
                    continue;
                }
            }

            RecommendationImpression entity = recommendationMapper.toImpressionEntity(userId, item);
            if (entity.getTrackingId() == null || entity.getTrackingId().isBlank()) {
                entity.setTrackingId(batchRequest.getBatchId() != null ? batchRequest.getBatchId() : UUID.randomUUID().toString());
            }
            if (entity.getSourcePlacement() == null || entity.getSourcePlacement().isBlank()) {
                entity.setSourcePlacement(batchRequest.getSourcePlacement() != null ? batchRequest.getSourcePlacement() : "BATCH_FEED");
            }
            entitiesToPersist.add(entity);
        }

        if (entitiesToPersist.isEmpty()) {
            return Collections.emptyList();
        }

        return impressionRepository.saveAll(entitiesToPersist);
    }

    @Override
    @Transactional
    public RecommendationActivityDto recordActivity(UserPrincipal principal, ActivityRecordRequest request) {
        validateUser(principal);
        if (request == null || request.getActivityType() == null || request.getCategory() == null || request.getTargetId() == null) {
            throw new IllegalArgumentException("Activity record request must include activity type, category, and target ID");
        }

        Long userId = principal.getId();

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<RecommendationActivity> existing = activityRepository.findByUserIdAndIdempotencyKey(
                    userId, request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.debug("Skipping duplicate activity record for key '{}'", request.getIdempotencyKey());
                return recommendationMapper.toRecommendationActivityDto(existing.get());
            }
        }

        RecommendationActivity entity = recommendationMapper.toActivityEntity(userId, request);
        if (entity.getTrackingId() == null || entity.getTrackingId().isBlank()) {
            entity.setTrackingId(UUID.randomUUID().toString());
        }
        if (entity.getSourcePlacement() == null || entity.getSourcePlacement().isBlank()) {
            entity.setSourcePlacement("DEFAULT_FEED");
        }

        RecommendationActivity saved = activityRepository.save(entity);

        // Invalidate feed cache if this is a negative signal (e.g. dismissal) or strong conversion
        if (request.getActivityType().isNegativeSignal() || request.getActivityType().isPositiveSignal()) {
            invalidateUserDashboardCache(userId);
        }

        return recommendationMapper.toRecommendationActivityDto(saved);
    }

    @Override
    @Transactional
    public List<RecommendationActivityDto> recordBatchActivities(UserPrincipal principal, BatchActivityRequest batchRequest) {
        validateUser(principal);
        if (batchRequest == null || batchRequest.getActivities() == null || batchRequest.getActivities().isEmpty()) {
            return Collections.emptyList();
        }

        if (batchRequest.getActivities().size() > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("Batch size exceeds maximum limit of " + MAX_BATCH_SIZE + " items");
        }

        Long userId = principal.getId();
        Set<String> seenKeys = new HashSet<>();
        List<RecommendationActivity> entitiesToPersist = new ArrayList<>();
        boolean hasSignalingActivity = false;

        for (ActivityRecordRequest item : batchRequest.getActivities()) {
            if (item == null || item.getActivityType() == null || item.getCategory() == null || item.getTargetId() == null) {
                continue;
            }

            if (item.getIdempotencyKey() != null && !item.getIdempotencyKey().isBlank()) {
                String trimmedKey = item.getIdempotencyKey().trim();
                if (seenKeys.contains(trimmedKey)) {
                    continue;
                }
                seenKeys.add(trimmedKey);

                if (activityRepository.existsByUserIdAndIdempotencyKey(userId, trimmedKey)) {
                    continue;
                }
            }

            RecommendationActivity entity = recommendationMapper.toActivityEntity(userId, item);
            if (entity.getTrackingId() == null || entity.getTrackingId().isBlank()) {
                entity.setTrackingId(batchRequest.getBatchId() != null ? batchRequest.getBatchId() : UUID.randomUUID().toString());
            }
            if (entity.getSourcePlacement() == null || entity.getSourcePlacement().isBlank()) {
                entity.setSourcePlacement("BATCH_ACTIVITY");
            }

            if (item.getActivityType().isNegativeSignal() || item.getActivityType().isPositiveSignal()) {
                hasSignalingActivity = true;
            }

            entitiesToPersist.add(entity);
        }

        if (entitiesToPersist.isEmpty()) {
            return Collections.emptyList();
        }

        List<RecommendationActivity> saved = activityRepository.saveAll(entitiesToPersist);
        if (hasSignalingActivity) {
            invalidateUserDashboardCache(userId);
        }

        return saved.stream()
                .map(recommendationMapper::toRecommendationActivityDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RecommendationActivityDto> getUserActivities(UserPrincipal principal, Pageable pageable) {
        validateUser(principal);
        int clampedSize = Math.min(Math.max(1, pageable.getPageSize()), 50);
        Pageable boundedPageable = PageRequest.of(pageable.getPageNumber(), clampedSize, pageable.getSort());

        Page<RecommendationActivity> page = activityRepository.findByUserId(principal.getId(), boundedPageable);
        return PageResponse.of(page.map(recommendationMapper::toRecommendationActivityDto));
    }

    private void validateUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required for activity and impression tracking");
        }
        securityValidator.assertUserNotAdmin(principal);
    }

    private void invalidateUserDashboardCache(Long userId) {
        try {
            CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
            if (cacheService != null) {
                cacheService.invalidateUserDashboard(userId);
                cacheService.invalidateUserInterestProfile(userId);
            }
        } catch (Exception e) {
            log.warn("Non-fatal: failed to invalidate cache for user #{}: {}", userId, e.getMessage());
        }
    }
}
