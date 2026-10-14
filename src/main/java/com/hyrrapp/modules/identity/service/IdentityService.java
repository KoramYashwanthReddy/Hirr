package com.hyrrapp.modules.identity.service;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.identity.dto.IdentityProviderDtos;
import java.util.List;
public interface IdentityService {
    List<IdentityProviderDtos.ProviderResponse> publicProviders();
    List<IdentityProviderDtos.ProviderResponse> companyProviders(UserPrincipal principal, Long companyId);
    IdentityProviderDtos.ProviderResponse save(UserPrincipal principal, IdentityProviderDtos.UpsertRequest request);
    IdentityProviderDtos.AuthorizationResponse beginLogin(Long providerId, boolean link, UserPrincipal principal);
    Object callback(Long providerId, String code, String state);
    List<IdentityProviderDtos.LinkedIdentityResponse> linked(UserPrincipal principal);
    void unlink(UserPrincipal principal, Long identityId);
}
