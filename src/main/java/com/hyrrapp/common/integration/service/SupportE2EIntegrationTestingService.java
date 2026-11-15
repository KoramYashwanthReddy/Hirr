package com.hyrrapp.common.integration.service;

import com.hyrrapp.common.integration.dto.*;

import java.util.List;

public interface SupportE2EIntegrationTestingService {
    IntegrationCatalogDto getCatalog();
    IntegrationSummaryDto getDashboardSummary();
    List<IntegrationTestSuiteDto> getAllSuites();
    IntegrationTestSuiteDto getSuite(String suiteId);
    List<IntegrationTestScenarioDto> getSuiteScenarios(String suiteId);
    IntegrationTestSuiteDto triggerIntegrationSuite(TriggerIntegrationSuiteRequest request, String actor);
    List<BoundaryHealthDto> getBoundaryHealth();
    List<IntegrationAuditDto> getAuditEvents(String suiteId);
    List<IntegrationAuditDto> getAllAuditEvents();
    IntegrationAssertionResultDto executeBoundaryAssertion(String boundaryKey, boolean simulateFailure);
}

