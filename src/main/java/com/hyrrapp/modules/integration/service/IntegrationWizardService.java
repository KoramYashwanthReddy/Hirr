package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.WizardRequests.*;
import com.hyrrapp.modules.integration.dto.WizardRequirementsDto;
import com.hyrrapp.modules.integration.dto.WizardSessionDto;

public interface IntegrationWizardService {

    WizardSessionDto createSession(UserPrincipal principal);

    WizardSessionDto getSession(UserPrincipal principal, String sessionId);

    WizardSessionDto selectProvider(UserPrincipal principal, String sessionId, SelectProviderRequest request);

    WizardSessionDto selectScope(UserPrincipal principal, String sessionId, SelectScopeRequest request);

    WizardRequirementsDto getRequirements(UserPrincipal principal, String sessionId);

    WizardSessionDto submitConfiguration(UserPrincipal principal, String sessionId, SubmitConfigurationRequest request);

    WizardSessionDto initiateAuthorization(UserPrincipal principal, String sessionId, AuthorizeRequest request);

    WizardSessionDto validateConnection(UserPrincipal principal, String sessionId);

    WizardSessionDto completeSetup(UserPrincipal principal, String sessionId, CompleteSetupRequest request);

    void cancelSession(UserPrincipal principal, String sessionId);
}
