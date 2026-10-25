package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.ActivityRecordRequest;
import com.hyrrapp.recommendation.dto.BatchActivityRequest;
import com.hyrrapp.recommendation.dto.BatchImpressionRequest;
import com.hyrrapp.recommendation.dto.ImpressionRecordRequest;
import com.hyrrapp.recommendation.entity.RecommendationActivity;
import com.hyrrapp.recommendation.entity.RecommendationImpression;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;

import java.util.List;

public interface RecommendationTrackingService {

    RecommendationImpression recordImpression(RecommendationPrincipal principal, ImpressionRecordRequest request);

    List<RecommendationImpression> recordBatchImpressions(RecommendationPrincipal principal, BatchImpressionRequest request);

    RecommendationActivity recordActivity(RecommendationPrincipal principal, ActivityRecordRequest request);

    List<RecommendationActivity> recordBatchActivities(RecommendationPrincipal principal, BatchActivityRequest request);
}
