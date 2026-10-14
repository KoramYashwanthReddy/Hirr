package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.*;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;

import java.util.List;

public interface IntegrationInstanceService {

    List<IntegrationInstanceDto> listInstances(UserPrincipal principal,
                                              IntegrationScope scope,
                                              Long companyId,
                                              String providerId,
                                              IntegrationLifecycleState status);

    IntegrationInstanceDto getInstanceById(UserPrincipal principal, Long id);

    IntegrationInstanceDto createInstance(UserPrincipal principal, CreateIntegrationInstanceRequest request);

    IntegrationInstanceDto updateInstance(UserPrincipal principal, Long id, UpdateIntegrationInstanceRequest request);

    IntegrationInstanceDto changeStatus(UserPrincipal principal, Long id, ChangeInstanceStatusRequest request);

    IntegrationValidationResultDto validateConnection(UserPrincipal principal, Long id);

    IntegrationInstanceDto disconnectInstance(UserPrincipal principal, Long id, DisconnectIntegrationRequest request);

    IntegrationInstanceDto enableInstance(UserPrincipal principal, Long id);

    IntegrationInstanceDto disableInstance(UserPrincipal principal, Long id, String reason);

    IntegrationInstanceDto decommissionInstance(UserPrincipal principal, Long id, DecommissionIntegrationRequest request);

    void deleteInstance(UserPrincipal principal, Long id);

    List<IntegrationActivityLogDto> getInstanceActivity(UserPrincipal principal, Long id);
}
