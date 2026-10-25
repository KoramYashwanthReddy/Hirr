package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.RecommendationAnalyticsResponseDto;
import com.hyrrapp.recommendation.dto.RecommendationMetricWindowDto;

public interface RecommendationAnalyticsService {

    RecommendationAnalyticsResponseDto getPerformanceAnalytics();

    RecommendationMetricWindowDto getMetricsForWindow(String window);
}
