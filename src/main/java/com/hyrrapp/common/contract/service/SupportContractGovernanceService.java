package com.hyrrapp.common.contract.service;

import com.hyrrapp.common.contract.dto.*;

import java.util.List;

public interface SupportContractGovernanceService {

    ContractCatalogDto getCatalog();

    ContractDashboardSummaryDto getDashboardSummary();

    List<ApiContractDto> getAllApiContracts();

    ApiContractDto getApiContract(String contractId);

    ApiContractDto registerApiContract(CreateApiContractRequest request, String actor);

    List<EventContractDto> getAllEventContracts();

    EventContractDto getEventContract(String contractId);

    EventContractDto registerEventContract(CreateEventContractRequest request, String actor);

    List<ContractVerificationDto> getAllVerifications();

    ContractVerificationDto triggerVerification(TriggerVerificationRequest request, String actor);

    List<ContractBaselineDto> getAllBaselines();

    ContractBaselineDto approveBaseline(String baselineId, ApproveBaselineRequest request, String actor);

    CompatibilityAnalysisResultDto analyzeCompatibility(CompatibilityAnalysisRequest request);
}

