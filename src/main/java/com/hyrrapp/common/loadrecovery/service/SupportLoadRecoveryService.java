package com.hyrrapp.common.loadrecovery.service;

import com.hyrrapp.common.loadrecovery.dto.*;

import java.util.List;

public interface SupportLoadRecoveryService {
    LoadRecoveryCatalogDto getCatalog();
    LoadRecoverySummaryDto getDashboardSummary();
    List<LoadExperimentDto> getAllExperiments();
    LoadExperimentDto getExperiment(String experimentId);
    LoadExperimentDto triggerLoadExperiment(TriggerLoadExperimentRequest request, String actor);
    List<ChaosInjectionDto> getAllChaosInjections();
    ChaosInjectionDto injectChaos(TriggerChaosInjectionRequest request, String actor);
    List<DisasterRecoveryDrillDto> getAllDrills();
    DisasterRecoveryDrillDto triggerDrill(TriggerDisasterRecoveryDrillRequest request, String actor);
    List<WorkloadProfileScorecardDto> getProfileScorecards();
    List<LoadDrillAuditDto> getAuditEvents(String experimentId);
    List<LoadDrillAuditDto> getAllAuditEvents();
}

