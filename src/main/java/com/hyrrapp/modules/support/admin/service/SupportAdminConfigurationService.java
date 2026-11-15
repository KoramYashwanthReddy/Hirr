package com.hyrrapp.modules.support.admin.service;

import com.hyrrapp.modules.support.admin.dto.*;

import java.util.List;

public interface SupportAdminConfigurationService {

    SupportAdminOverviewDto getOverview(Long userId, String userRole, String callerCompanyScope);

    List<ConfigurationDomainMetadataDto> listDomains(Long userId, String userRole, String callerCompanyScope);

    ConfigurationDomainMetadataDto getDomainMetadata(SupportConfigurationDomain domain, Long userId, String userRole, String callerCompanyScope);

    SupportConfigValidationResultDto validateConfiguration(SupportConfigValidationRequest request, Long userId, String userName, String userRole, String callerCompanyScope);

    CentralizedConfigOperationResultDto executeOperation(CentralizedConfigOperationRequest request, Long userId, String userName, String userRole, String callerCompanyScope);

    List<SupportAdminAuditLogDto> getAuditLogs(SupportConfigurationDomain domain, String scopeId, int page, int size, String callerCompanyScope);
}

