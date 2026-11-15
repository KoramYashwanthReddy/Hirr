package com.hyrrapp.modules.support.copilot.service;

import com.hyrrapp.modules.support.copilot.dto.*;

import java.util.List;

public interface SupportCaseCopilotService {

    CopilotCatalogDto getCatalog();

    CopilotWorkspaceOverviewDto getWorkspaceOverview(String ticketReference, CopilotAuthContext auth);

    CopilotSummaryDto getLatestSummary(String ticketReference, CopilotAuthContext auth);

    CopilotSummaryDto generateSummary(String ticketReference, boolean forceRefresh, CopilotAuthContext auth);

    List<CopilotRecommendationDto> getRecommendations(String ticketReference, CopilotAuthContext auth);

    List<CopilotRecommendationDto> generateRecommendations(String ticketReference, CopilotAuthContext auth);

    CopilotRecommendationDto decideRecommendation(
            String ticketReference,
            String recommendationId,
            RecommendationDecisionRequest request,
            CopilotAuthContext auth);

    CopilotDraftDto getLatestDraft(String ticketReference, CopilotAuthContext auth);

    CopilotDraftDto generateDraft(String ticketReference, GenerateDraftRequest request, CopilotAuthContext auth);

    CopilotDraftDto reviewDraft(
            String ticketReference,
            String draftId,
            ReviewDraftRequest request,
            CopilotAuthContext auth);

    List<CopilotMissingInfoDto> getMissingInformation(String ticketReference, CopilotAuthContext auth);

    List<CopilotMissingInfoDto> detectMissingInformation(String ticketReference, CopilotAuthContext auth);

    CopilotMissingInfoDto dismissMissingInfo(
            String ticketReference,
            String findingId,
            DismissMissingInfoRequest request,
            CopilotAuthContext auth);

    CopilotClassificationDto getLatestClassification(String ticketReference, CopilotAuthContext auth);

    CopilotClassificationDto recommendClassification(String ticketReference, CopilotAuthContext auth);

    CopilotClassificationDto decideClassification(
            String ticketReference,
            String classificationId,
            ClassificationDecisionRequest request,
            CopilotAuthContext auth);

    CopilotFeedbackDto submitFeedback(
            String ticketReference,
            SubmitCopilotFeedbackRequest request,
            CopilotAuthContext auth);

    List<CopilotFeedbackDto> getFeedbackHistory(String ticketReference, CopilotAuthContext auth);

    CopilotUsageMetricsDto getUsageMetrics(String companyId, CopilotAuthContext auth);
}

