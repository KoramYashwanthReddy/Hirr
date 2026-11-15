package com.hyrrapp.modules.support.contracts.service;

import com.hyrrapp.modules.support.contracts.dto.*;

import java.util.List;
import java.util.Optional;

public interface ContractGovernanceService {
    ContractGovernanceSummaryDto getSummary();
    List<ApiContractDto> getAllContracts();
    Optional<ApiContractDto> getContractById(String id);
    List<ApiContractDto> getContractsByClassification(String classification);
    ContractValidationReportDto validateContractGovernance();
    ContractCompatibilityCheckDto checkCompatibility(String contractId);
}

