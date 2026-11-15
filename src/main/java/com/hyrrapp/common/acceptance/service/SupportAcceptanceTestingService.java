package com.hyrrapp.common.acceptance.service;

import com.hyrrapp.common.acceptance.dto.*;

import java.util.List;

public interface SupportAcceptanceTestingService {
    AcceptanceCatalogDto getCatalog();
    AcceptanceSummaryDto getDashboardSummary();
    List<AcceptanceCampaignDto> getAllCampaigns();
    AcceptanceCampaignDto getCampaign(String campaignId);
    List<AcceptanceExecutionDto> getCampaignExecutions(String campaignId);
    List<AcceptanceDefectDto> getAllDefects();
    AcceptanceCampaignDto triggerAcceptanceCampaign(TriggerAcceptanceCampaignRequest request, String actor);
    List<DimensionScorecardDto> getDimensionScorecards();
    AcceptanceBenchmarkResultDto runBenchmark(String workflow, Integer concurrency, Double budgetMs);
    List<AcceptanceAuditDto> getAuditEvents(String campaignId);
    List<AcceptanceAuditDto> getAllAuditEvents();
}

