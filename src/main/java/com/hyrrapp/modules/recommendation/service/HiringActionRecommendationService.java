package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.HiringActionOverviewDto;
import com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CreateRecruiterTaskRequest;
import com.hyrrapp.modules.recommendation.dto.request.HiringActionFilterRequest;
import com.hyrrapp.modules.recommendation.entity.RecruiterTask;

import java.util.List;

/**
 * Service contract for Module 19: Recruiter Productivity & Hiring Action Recommendation Engine.
 */
public interface HiringActionRecommendationService {

    /**
     * Retrieves personalized, explainable hiring actions and priority tasks for the authenticated recruiter.
     */
    PageResponse<HiringActionRecommendationDto> getRecommendedHiringActions(UserPrincipal principal, HiringActionFilterRequest filter);

    /**
     * Calculates real productivity overview statistics and pending metrics for the recruiter's tenant.
     */
    HiringActionOverviewDto getHiringActionOverview(UserPrincipal principal);

    /**
     * Inspects a single hiring action recommendation with full explanation and supporting evidence.
     */
    HiringActionRecommendationDto getHiringActionDetail(UserPrincipal principal, String actionId);

    /**
     * Dismisses an action recommendation so it is suppressed from future attention feeds.
     */
    void dismissHiringAction(UserPrincipal principal, String actionId, String reason);

    /**
     * Transitions an action recommendation to IN_PROGRESS state.
     */
    HiringActionRecommendationDto startHiringAction(UserPrincipal principal, String actionId);

    /**
     * Creates a manual recruiter task and invalidates cache.
     */
    RecruiterTask createRecruiterTask(UserPrincipal principal, CreateRecruiterTaskRequest request);

    /**
     * Toggles the completion status of a recruiter task.
     */
    RecruiterTask toggleTaskComplete(UserPrincipal principal, Long taskId);

    /**
     * Deletes or dismisses a recruiter task.
     */
    void deleteTask(UserPrincipal principal, Long taskId);

    /**
     * Retrieves live list of recruiter tasks.
     */
    List<HiringActionRecommendationDto> getRecruiterTasks(UserPrincipal principal);
}
