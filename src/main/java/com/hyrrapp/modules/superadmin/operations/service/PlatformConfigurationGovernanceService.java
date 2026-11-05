package com.hyrrapp.modules.superadmin.operations.service;

import com.hyrrapp.modules.superadmin.operations.dto.*;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationCategory;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationChangeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PlatformConfigurationGovernanceService {

    PlatformConfigurationChangeDto proposeConfiguration(ProposeConfigurationRequest request, String requesterEmail, String correlationId);

    PlatformConfigurationChangeDto submitForApproval(String changeRef, String actorEmail);

    PlatformConfigurationChangeDto approveConfiguration(String changeRef, ApproveConfigurationRequest request, String approverEmail);

    PlatformConfigurationChangeDto rejectConfiguration(String changeRef, RejectConfigurationRequest request, String actorEmail);

    PlatformConfigurationChangeDto publishConfiguration(String changeRef, String actorEmail);

    PlatformConfigurationChangeDto rollbackConfiguration(String changeRef, RollbackConfigurationRequest request, String actorEmail);

    PlatformConfigurationChangeDto getConfigurationByRef(String changeRef);

    Page<PlatformConfigurationChangeDto> listConfigurations(ConfigurationChangeStatus status, ConfigurationCategory category, Pageable pageable);

    long countPendingApprovals();
}

