package com.hyrrapp.common.resilience.service;

import com.hyrrapp.common.resilience.dto.*;

import java.util.List;

public interface SupportResilienceManagementService {

    ResilienceCatalogDto getCatalog();

    ResilienceDashboardSummaryDto getDashboardSummary();

    List<CircuitBreakerStatusDto> getAllCircuitStates();

    CircuitBreakerStatusDto getCircuitState(String dependencyId);

    CircuitBreakerStatusDto tripCircuit(String dependencyId, String actor, CircuitTripRequest request);

    CircuitBreakerStatusDto resetCircuit(String dependencyId, String actor, CircuitResetRequest request);

    List<ResiliencePolicyDto> getAllPolicies();

    ResiliencePolicyDto getPolicy(String policyId);

    ResiliencePolicyDto createPolicy(CreateResiliencePolicyRequest request, String actor);

    ResiliencePolicyDto updatePolicy(String policyId, UpdateResiliencePolicyRequest request, String actor);

    List<ResilienceEventDto> getRecentEvents(String dependencyId);

    SimulateResilienceResponse simulateExecution(String policyId, SimulateResilienceRequest request, String actor);
}

