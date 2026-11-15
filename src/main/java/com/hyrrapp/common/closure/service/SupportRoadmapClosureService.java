package com.hyrrapp.common.closure.service;

import com.hyrrapp.common.closure.dto.*;

import java.util.List;

public interface SupportRoadmapClosureService {
    RoadmapClosureCatalogDto getCatalog();
    List<ProductionAcceptanceScorecardDto> getScorecard();
    List<ModuleAuditItemDto> getRoadmapStatus();
    List<ReleaseGateDto> getReleaseGates();
    ReleaseGateDto evaluateReleaseGate(ExecuteReleaseGateCheckRequest request, String actor);
    List<ReleaseDecisionDto> getReleaseDecisions();
    ReleaseDecisionDto submitReleaseDecision(SubmitReleaseDecisionRequest request, String actor, String role);
    RoadmapClosureSummaryDto getClosureSummary();
    RoadmapClosureSummaryDto certifyRoadmapClosure(String actor, String summary);
    List<ClosureAuditDto> getAuditLedger();
}

