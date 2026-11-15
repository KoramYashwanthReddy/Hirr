package com.hyrrapp.modules.support.architecture.service;

import com.hyrrapp.modules.support.architecture.dto.ArchitectureValidationReportDto;
import com.hyrrapp.modules.support.architecture.dto.BoundedContextDto;
import com.hyrrapp.modules.support.architecture.dto.CandidateServiceDto;
import com.hyrrapp.modules.support.architecture.dto.DataOwnershipItemDto;
import com.hyrrapp.modules.support.architecture.dto.DomainEventDefinitionDto;
import com.hyrrapp.modules.support.architecture.dto.SupportArchitectureOverviewDto;

import java.util.List;

public interface SupportArchitectureService {

    SupportArchitectureOverviewDto getArchitectureOverview();

    List<BoundedContextDto> listBoundedContexts();

    BoundedContextDto getBoundedContextById(String contextId);

    List<CandidateServiceDto> listCandidateServices();

    List<DomainEventDefinitionDto> listDomainEvents();

    List<DataOwnershipItemDto> listDataOwnership();

    ArchitectureValidationReportDto validateArchitecture();
}

