package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.ActivityRecordRequest;
import com.hyrrapp.recommendation.dto.BatchActivityRequest;
import com.hyrrapp.recommendation.dto.BatchImpressionRequest;
import com.hyrrapp.recommendation.dto.ImpressionRecordRequest;
import com.hyrrapp.recommendation.entity.RecommendationActivity;
import com.hyrrapp.recommendation.entity.RecommendationImpression;
import com.hyrrapp.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationTrackingServiceImpl implements RecommendationTrackingService {

    private final RecommendationImpressionRepository impressionRepository;
    private final RecommendationActivityRepository activityRepository;

    @Override
    @Transactional
    public RecommendationImpression recordImpression(RecommendationPrincipal principal, ImpressionRecordRequest request) {
        Long userId = principal.getId();

        if (request.getIdempotencyKey() != null) {
            Optional<RecommendationImpression> existing = impressionRepository.findByUserIdAndIdempotencyKey(userId, request.getIdempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        RecommendationImpression impression = RecommendationImpression.builder()
                .userId(userId)
                .category(request.getCategory())
                .targetId(request.getTargetId())
                .trackingId(request.getTrackingId())
                .position(request.getPosition())
                .dwellTimeMs(request.getDwellTimeMs())
                .idempotencyKey(request.getIdempotencyKey())
                .sourcePlacement(request.getSourcePlacement())
                .build();

        return impressionRepository.save(impression);
    }

    @Override
    @Transactional
    public List<RecommendationImpression> recordBatchImpressions(RecommendationPrincipal principal, BatchImpressionRequest request) {
        List<RecommendationImpression> saved = new ArrayList<>();
        if (request == null || request.getImpressions() == null) {
            return saved;
        }

        for (ImpressionRecordRequest item : request.getImpressions()) {
            saved.add(recordImpression(principal, item));
        }
        return saved;
    }

    @Override
    @Transactional
    public RecommendationActivity recordActivity(RecommendationPrincipal principal, ActivityRecordRequest request) {
        Long userId = principal.getId();

        if (request.getIdempotencyKey() != null) {
            Optional<RecommendationActivity> existing = activityRepository.findByUserIdAndIdempotencyKey(userId, request.getIdempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        RecommendationActivity activity = RecommendationActivity.builder()
                .userId(userId)
                .activityType(request.getActivityType())
                .category(request.getCategory())
                .targetId(request.getTargetId())
                .trackingId(request.getTrackingId())
                .position(request.getPosition())
                .dwellTimeMs(request.getDwellTimeMs())
                .sourcePlacement(request.getSourcePlacement())
                .metadata(request.getMetadata())
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        return activityRepository.save(activity);
    }

    @Override
    @Transactional
    public List<RecommendationActivity> recordBatchActivities(RecommendationPrincipal principal, BatchActivityRequest request) {
        List<RecommendationActivity> saved = new ArrayList<>();
        if (request == null || request.getActivities() == null) {
            return saved;
        }

        for (ActivityRecordRequest item : request.getActivities()) {
            saved.add(recordActivity(principal, item));
        }
        return saved;
    }
}
