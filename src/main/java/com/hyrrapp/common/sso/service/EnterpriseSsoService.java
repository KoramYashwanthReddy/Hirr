package com.hyrrapp.common.sso.service;

import com.hyrrapp.common.sso.dto.*;
import com.hyrrapp.common.sso.entity.SsoScimCredentialEntity;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;

public interface EnterpriseSsoService {

    SsoCatalogDto getCatalog();

    SsoSummaryDto getSummary(Long companyId);

    SsoConfigurationDto getConfigByCompany(Long companyId);

    SsoConfigurationDto getConfigById(String configId);

    SsoConfigurationDto createConfig(CreateSsoConfigRequest request, String actor, String actorRole);

    SsoConfigurationDto updateConfig(String configId, UpdateSsoConfigRequest request, String actor, String actorRole);

    SsoValidationResultDto validateConfig(String configId, String actor, String actorRole);

    SsoConfigurationDto activateConfig(String configId, String actor, String actorRole);

    SsoConfigurationDto updateEnforcement(String configId, String enforcementMode, String actor, String actorRole);

    SsoInitiateResponse initiateSso(String corporateDomain, Long companyId, String redirectUri);

    AuthResponse processCallback(SsoCallbackRequest request, String ipAddress);

    default AuthResponse processCallback(SsoCallbackRequest request, String ipAddress, HttpServletRequest httpRequest) {
        return processCallback(request, ipAddress);
    }

    List<SsoFederatedIdentityDto> listFederatedIdentities(Long companyId);

    void unlinkFederatedIdentity(String federatedIdentityId, String actor, String actorRole);

    List<SsoRoleMappingDto> listRoleMappings(Long companyId);

    SsoRoleMappingDto createRoleMapping(Long companyId, CreateRoleMappingRequest request, String actor, String actorRole);

    void deleteRoleMapping(String mappingId, String actor, String actorRole);

    List<SsoScimCredentialDto> listScimCredentials(Long companyId);

    GeneratedScimCredentialResponse generateScimCredential(Long companyId, GenerateScimCredentialRequest request, String actor, String actorRole);

    void revokeScimCredential(String credentialId, String actor, String actorRole);

    List<SsoAuditLedgerDto> getAuditLedger(Long companyId);

    boolean isSsoRequiredForEmail(String email);

    SsoScimCredentialEntity validateScimBearerToken(String rawBearerToken);

    ScimServiceProviderConfigDto scimGetServiceProviderConfig();

    ScimListResponse<ScimUserDto> scimGetUsers(String filter, Integer startIndex, Integer count, Long companyId);

    ScimUserDto scimGetUser(String scimUserId, Long companyId);

    ScimUserDto scimCreateUser(ScimUserDto userDto, Long companyId);

    ScimUserDto scimPatchUser(String scimUserId, Map<String, Object> patchRequest, Long companyId);
}

