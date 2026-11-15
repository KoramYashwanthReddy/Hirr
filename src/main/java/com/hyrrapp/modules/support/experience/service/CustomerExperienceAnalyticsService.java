package com.hyrrapp.modules.support.experience.service;

import com.hyrrapp.modules.support.experience.dto.CategoryBreakdownDto;
import com.hyrrapp.modules.support.experience.dto.CustomerEffortAnalyticsDto;
import com.hyrrapp.modules.support.experience.dto.RepeatContactAnalyticsDto;
import com.hyrrapp.modules.support.experience.dto.SatisfactionTrendDto;

import java.time.LocalDateTime;
import java.util.List;

public interface CustomerExperienceAnalyticsService {
    Double calculateAverageCsat(String companyId, LocalDateTime start, LocalDateTime end);
    Double calculateCsatPositiveRate(String companyId, LocalDateTime start, LocalDateTime end);
    CustomerEffortAnalyticsDto getCustomerEffortAnalytics(String companyId, LocalDateTime start, LocalDateTime end);
    RepeatContactAnalyticsDto getRepeatContactAnalytics(String companyId, LocalDateTime start, LocalDateTime end);
    Double calculateResponseRate(String companyId, LocalDateTime start, LocalDateTime end);
    List<SatisfactionTrendDto> getTrends(String companyId, LocalDateTime start, LocalDateTime end, String interval);
    List<CategoryBreakdownDto> getCategoryBreakdowns(String companyId, LocalDateTime start, LocalDateTime end);
}

