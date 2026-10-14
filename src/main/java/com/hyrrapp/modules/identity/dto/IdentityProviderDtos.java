package com.hyrrapp.modules.identity.dto;
import jakarta.validation.constraints.*;
public final class IdentityProviderDtos {
    private IdentityProviderDtos() {}
    public record ProviderResponse(Long id, Long companyId, String displayName, String issuer, String clientId, String redirectUri, boolean enabled, boolean allowAccountLinking, boolean allowJustInTimeProvisioning, String allowedEmailDomains, String status) {}
    public record UpsertRequest(@NotNull Long companyId, @NotBlank @Size(max=100) String displayName, @NotBlank @Size(max=500) String issuer, @NotBlank @Size(max=200) String clientId, @Size(max=2000) String clientSecret, @NotBlank @Size(max=1000) String redirectUri, boolean enabled, boolean allowAccountLinking, boolean allowJustInTimeProvisioning, @Size(max=500) String allowedEmailDomains) {}
    public record AuthorizationResponse(String authorizationUrl, String state) {}
    public record LinkedIdentityResponse(Long id, String provider, String issuer, String subjectHint, String providerEmail) {}
}
