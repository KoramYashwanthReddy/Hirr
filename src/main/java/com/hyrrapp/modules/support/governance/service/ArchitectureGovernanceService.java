package com.hyrrapp.modules.support.governance.service;

import com.hyrrapp.modules.support.governance.dto.ArchitectureDecisionRecordDto;
import com.hyrrapp.modules.support.governance.dto.ArchitectureGovernanceSummaryDto;
import com.hyrrapp.modules.support.governance.dto.GovernanceValidationReportDto;
import com.hyrrapp.modules.support.governance.dto.ModuleAcceptanceCriterionDto;
import com.hyrrapp.modules.support.governance.dto.NonFunctionalRequirementDto;

import java.util.List;

public interface ArchitectureGovernanceService {

    ArchitectureGovernanceSummaryDto getGovernanceSummary();

    List<ArchitectureDecisionRecordDto> listAdrs(String status, String category);

    ArchitectureDecisionRecordDto getAdrById(String adrId);

    List<NonFunctionalRequirementDto> listNfrs(String qualityAttribute, String priority, String status);

    List<ModuleAcceptanceCriterionDto> listAcceptanceCriteria();

    GovernanceValidationReportDto validateGovernance();
}

