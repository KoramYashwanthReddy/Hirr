package com.hyrrapp.modules.support.persistence.service;

import com.hyrrapp.modules.support.persistence.dto.*;

import java.util.List;
import java.util.Optional;

public interface PersistenceGovernanceService {
    PersistenceGovernanceSummaryDto getSummary();
    List<PersistenceDomainDto> getAllDomains();
    Optional<PersistenceDomainDto> getDomainById(String id);
    List<PersistenceDomainDto> getDomainsByIsolation(String isolationModel);
    List<CrossDomainDependencyDto> getCrossDomainDependencies();
    PersistenceValidationReportDto validatePersistenceGovernance();
}

