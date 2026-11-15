package com.hyrrapp.modules.support.security.protection.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.protection.dto.*;
import com.hyrrapp.modules.support.security.protection.entity.SupportServiceIdentityEntity;

import java.util.List;
import java.util.Optional;

public interface SupportServiceIdentityService {

    List<ServiceIdentityDto> listServiceIdentities(Long companyId);

    ServiceKeyIssuedResponse createServiceIdentity(CreateServiceIdentityRequest request, UserPrincipal principal);

    ServiceKeyIssuedResponse rotateServiceKey(String serviceCode, UserPrincipal principal);

    void revokeServiceIdentity(String serviceCode, String reason, UserPrincipal principal);

    Optional<SupportServiceIdentityEntity> authenticateServiceKey(String rawApiKey);

    ServiceIdentityDto getServiceIdentity(String serviceCode);
}

