package com.hyrrapp.modules.identity.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.ExternalIdentity;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.ExternalIdentityRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.identity.dto.IdentityProviderDtos;
import com.hyrrapp.modules.identity.entity.IdentityProviderConfiguration;
import com.hyrrapp.modules.identity.repository.IdentityProviderConfigurationRepository;
import com.hyrrapp.modules.identity.service.IdentityService;
import com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service @Slf4j @RequiredArgsConstructor
public class IdentityServiceImpl implements IdentityService {
    private static final String OAUTH_STATE_PREFIX = "hirr:auth:oauth_state:";
    private final IdentityProviderConfigurationRepository providerRepository;
    private final StringRedisTemplate redisTemplate;
    private final ExternalIdentityRepository identityRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository memberRepository;
    private final VaultEncryptionService encryptionService;
    private final JwtTokenProvider tokenProvider;
    private final SuperAdminAuditLogService auditLogService;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override @Transactional(readOnly = true)
    public List<IdentityProviderDtos.ProviderResponse> publicProviders() { return providerRepository.findByEnabledTrue().stream().map(this::safe).toList(); }

    @Override @Transactional(readOnly = true)
    public List<IdentityProviderDtos.ProviderResponse> companyProviders(UserPrincipal p, Long companyId) { authorizeCompany(p, companyId); return providerRepository.findByCompanyId(companyId).stream().map(this::safe).toList(); }

    @Override @Transactional
    public IdentityProviderDtos.ProviderResponse save(UserPrincipal p, IdentityProviderDtos.UpsertRequest request) {
        authorizeCompany(p, request.companyId());
        validateIssuer(request.issuer());
        Company company = companyRepository.findById(request.companyId()).orElseThrow(() -> new BadRequestException("Company not found"));
        // One SSO connection per company keeps login routing deterministic.
        IdentityProviderConfiguration cfg = providerRepository.findByCompanyId(request.companyId()).stream().findFirst().orElse(null);
        if (cfg == null) cfg = new IdentityProviderConfiguration();
        cfg.setCompany(company); cfg.setDisplayName(request.displayName().trim()); cfg.setIssuer(normalizeIssuer(request.issuer()));
        cfg.setClientId(request.clientId().trim()); cfg.setRedirectUri(request.redirectUri().trim()); cfg.setEnabled(request.enabled());
        cfg.setAllowAccountLinking(request.allowAccountLinking());
        // JIT is intentionally disabled until company membership provisioning is wired to invitation/approval workflows.
        cfg.setAllowJustInTimeProvisioning(false);
        cfg.setAllowedEmailDomains(request.allowedEmailDomains()); cfg.setStatus(request.enabled() ? "CONFIGURED" : "DISABLED");
        if (request.clientSecret() != null && !request.clientSecret().isBlank()) {
            var enc = encryptionService.encrypt(request.clientSecret().trim(), secretAad(cfg));
            cfg.setEncryptedClientSecret(pack(enc));
        }
        IdentityProviderConfiguration saved = providerRepository.save(cfg);
        audit(p, saved.getId(), "IDENTITY_PROVIDER_UPDATED", "Updated OIDC configuration for company " + company.getId());
        return safe(saved);
    }

    @Override @Transactional
    public IdentityProviderDtos.AuthorizationResponse beginLogin(Long providerId, boolean link, UserPrincipal principal) {
        IdentityProviderConfiguration provider = providerRepository.findById(providerId).orElseThrow(() -> new BadRequestException("Identity provider not found"));
        if (!provider.isEnabled()) throw new BusinessException("Identity provider is disabled");
        if (link && (principal == null || principal.getId() == null)) throw new AccessDeniedException("Authentication is required to link an identity");
        var discovery = discovery(provider.getIssuer());
        String state = random(32), nonce = random(32), verifier = random(48);
        String payload = provider.getId() + "|" + (link ? principal.getId() : "") + "|"
                + (link ? "LINK" : "LOGIN") + "|" + nonce + "|" + verifier;
        redisTemplate.opsForValue().set(OAUTH_STATE_PREFIX + state, payload, Duration.ofMinutes(5));
        String challenge = base64Url(sha256(verifier));
        String url = UriComponentsBuilder.fromUriString(endpoint(discovery, "authorization_endpoint", provider))
                .queryParam("response_type", "code").queryParam("client_id", provider.getClientId())
                .queryParam("redirect_uri", provider.getRedirectUri()).queryParam("scope", "openid profile email")
                .queryParam("state", state).queryParam("nonce", nonce).queryParam("code_challenge", challenge).queryParam("code_challenge_method", "S256").build(true).toUriString();
        return new IdentityProviderDtos.AuthorizationResponse(url, state);
    }

    @Override @Transactional
    public Object callback(Long providerId, String code, String stateValue) {
        if (stateValue == null || stateValue.isBlank()) throw new BusinessException("Invalid or expired identity login state");
        String rawState = redisTemplate.opsForValue().getAndDelete(OAUTH_STATE_PREFIX + stateValue);
        if (rawState == null) throw new BusinessException("Invalid or expired identity login state");
        String[] state = rawState.split("\\|", -1);
        if (state.length != 5 || !String.valueOf(providerId).equals(state[0])) throw new BusinessException("Invalid or expired identity login state");
        IdentityProviderConfiguration provider = providerRepository.findById(providerId)
                .orElseThrow(() -> new BusinessException("Identity provider not found"));
        try {
            Map<String,Object> discovery = discovery(provider.getIssuer());
            Map<String,Object> token = exchange(discovery, provider, code, state[4]);
            String rawIdToken = Objects.toString(token.get("id_token"), "");
            if (rawIdToken.isBlank()) throw new BusinessException("Provider did not return an ID token");
            Jwt jwt = decoder(provider, discovery).decode(rawIdToken);
            if (!state[3].equals(jwt.getClaimAsString("nonce"))) throw new BusinessException("Invalid OIDC nonce");
            String subject = jwt.getSubject();
            if (subject == null || subject.isBlank()) throw new BusinessException("Provider subject is missing");
            ExternalIdentity identity = identityRepository.findByProviderAndIssuerAndProviderSubject(OAuthProvider.OIDC, provider.getIssuer(), subject).orElse(null);
            User user;
            if (identity != null) {
                user = identity.getUser();
                if (!user.isActive()) throw new AccessDeniedException("HirrApp account is suspended");
            } else if ("LINK".equals(state[2])) {
                user = userRepository.findById(Long.parseLong(state[1])).orElseThrow(() -> new AccessDeniedException("Account not found"));
                if (!provider.isAllowAccountLinking()) throw new AccessDeniedException("Account linking is disabled for this provider");
                ExternalIdentity created = ExternalIdentity.builder().user(user).provider(OAuthProvider.OIDC).issuer(provider.getIssuer()).providerSubject(subject).providerEmail(verifiedEmail(jwt)).build();
                identityRepository.save(created); auditByUser(user, provider.getId(), "EXTERNAL_IDENTITY_LINKED", "Linked OIDC identity");
                return AuthResponse.builder().accessToken(tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user))).tokenType("Bearer").user(UserResponse.fromEntity(user)).build();
            } else {
                throw new AccessDeniedException("This identity is not linked to a HirrApp account. Sign in with your existing account, then link it from Identity Settings.");
            }
            provider.setLastSuccessfulAuthentication(LocalDateTime.now()); providerRepository.save(provider);
            return AuthResponse.builder().accessToken(tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user))).tokenType("Bearer").user(UserResponse.fromEntity(user)).build();
        } catch (RuntimeException ex) {
            provider.setLastFailedAuthentication(LocalDateTime.now()); providerRepository.save(provider);
            throw ex;
        }
    }

    @Override @Transactional(readOnly = true)
    public List<IdentityProviderDtos.LinkedIdentityResponse> linked(UserPrincipal p) { require(p); return identityRepository.findByUserId(p.getId()).stream().map(i -> new IdentityProviderDtos.LinkedIdentityResponse(i.getId(), i.getProvider().name(), i.getIssuer(), mask(i.getProviderSubject()), i.getProviderEmail())).toList(); }

    @Override @Transactional
    public void unlink(UserPrincipal p, Long identityId) {
        require(p); ExternalIdentity i = identityRepository.findById(identityId).orElseThrow(() -> new BadRequestException("Identity not found"));
        if (!i.getUser().getId().equals(p.getId())) throw new AccessDeniedException("Cannot unlink another user's identity");
        if (i.getUser().getPassword() == null || i.getUser().getPassword().isBlank()) throw new BusinessException("Add a password or recovery method before unlinking the only identity");
        identityRepository.delete(i); auditByUser(i.getUser(), null, "EXTERNAL_IDENTITY_UNLINKED", "Unlinked external identity");
    }

    private Map<String,Object> discovery(String issuer) { validateIssuer(issuer); try { return RestClient.create().get().uri(normalizeIssuer(issuer) + "/.well-known/openid-configuration").accept(MediaType.APPLICATION_JSON).retrieve().body(new org.springframework.core.ParameterizedTypeReference<>() {}); } catch (Exception e) { throw new BusinessException("Unable to load trusted OIDC discovery metadata"); } }
    private String required(Map<String,Object> discovery, String key) { String value = Objects.toString(discovery.get(key), ""); if (value.isBlank()) throw new BusinessException("OIDC discovery metadata is missing " + key); return value; }
    private String endpoint(Map<String,Object> discovery, String key, IdentityProviderConfiguration provider) { String value = required(discovery, key); try { URI candidate = URI.create(value); URI issuer = URI.create(provider.getIssuer()); if (!"https".equalsIgnoreCase(candidate.getScheme()) || !issuer.getHost().equalsIgnoreCase(candidate.getHost())) throw new BusinessException("OIDC discovery endpoint is not trusted"); return value; } catch (BusinessException e) { throw e; } catch (Exception e) { throw new BusinessException("OIDC discovery endpoint is invalid"); } }
    private Map<String,Object> exchange(Map<String,Object> d, IdentityProviderConfiguration p, String code, String verifier) { MultiValueMap<String,String> form = new LinkedMultiValueMap<>(); form.add("grant_type", "authorization_code"); form.add("code", code); form.add("redirect_uri", p.getRedirectUri()); form.add("client_id", p.getClientId()); form.add("code_verifier", verifier); String secret = unpack(p.getEncryptedClientSecret(), secretAad(p)); if (!secret.isBlank()) form.add("client_secret", secret); return RestClient.create().post().uri(endpoint(d, "token_endpoint", p)).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(new org.springframework.core.ParameterizedTypeReference<>() {}); }
    private JwtDecoder decoder(IdentityProviderConfiguration p, Map<String,Object> d) { NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(endpoint(d, "jwks_uri", p)).build(); decoder.setJwtValidator(new AudienceValidator(p.getClientId(), JwtValidators.createDefaultWithIssuer(p.getIssuer()))); return decoder; }
    private record AudienceValidator(String expected, OAuth2TokenValidator<Jwt> delegate) implements OAuth2TokenValidator<Jwt> { public OAuth2TokenValidatorResult validate(Jwt jwt) { var base = delegate.validate(jwt); return !base.hasErrors() && jwt.getAudience().contains(expected) ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "OIDC audience validation failed", null)); } }
    private String verifiedEmail(Jwt jwt) { Boolean verified = jwt.getClaim("email_verified"); return Boolean.TRUE.equals(verified) ? jwt.getClaimAsString("email") : null; }
    private void authorizeCompany(UserPrincipal p, Long companyId) { require(p); if (p.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"))) return; CompanyMember m = memberRepository.findByUserIdAndCompanyId(p.getId(), companyId).orElseThrow(() -> new AccessDeniedException("Company access denied")); if (m.getStatus() != CompanyMemberStatus.ACTIVE || (m.getRole() != CompanyRole.COMPANY_OWNER && m.getRole() != CompanyRole.COMPANY_ADMIN)) throw new AccessDeniedException("Only company administrators can manage SSO"); }
    private void require(UserPrincipal p) { if (p == null || p.getId() == null) throw new AccessDeniedException("Authentication is required"); }
    private IdentityProviderDtos.ProviderResponse safe(IdentityProviderConfiguration c) { return new IdentityProviderDtos.ProviderResponse(c.getId(), c.getCompany().getId(), c.getDisplayName(), c.getIssuer(), c.getClientId(), c.getRedirectUri(), c.isEnabled(), c.isAllowAccountLinking(), false, c.getAllowedEmailDomains(), c.getStatus()); }
    private void validateIssuer(String issuer) { URI u; try { u = URI.create(normalizeIssuer(issuer)); } catch (Exception e) { throw new BadRequestException("Issuer must be a valid HTTPS URL"); } if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getHost().equalsIgnoreCase("localhost") || u.getHost().equals("127.0.0.1")) throw new BadRequestException("Issuer must use a trusted HTTPS host"); }
    private String normalizeIssuer(String s) { return s.trim().replaceAll("/+$", ""); }
    private String secretAad(IdentityProviderConfiguration c) { return "identity-provider:" + c.getIssuer() + "|client:" + c.getClientId(); }
    private String pack(EncryptedPayload p) { return p.cipherText() + "|" + p.nonce() + "|" + p.keyVersion() + "|" + p.algorithm(); }
    private String unpack(String packed, String aad) { if (packed == null || packed.isBlank()) return ""; String[] p = packed.split("\\|", -1); if (p.length != 4) throw new BusinessException("Stored identity secret is invalid"); return encryptionService.decrypt(new EncryptedPayload(p[0], p[1], p[2], p[3]), aad); }
    private String random(int n) { byte[] b = new byte[n]; secureRandom.nextBytes(b); return base64Url(b); }
    private byte[] sha256(String s) { try { return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.US_ASCII)); } catch (Exception e) { throw new IllegalStateException(e); } }
    private String base64Url(byte[] b) { return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    private String mask(String s) { return s == null || s.length() < 6 ? "••••" : s.substring(0, 3) + "••••" + s.substring(s.length() - 2); }
    private void audit(UserPrincipal p, Long target, String action, String details) { auditLogService.logAction(p.getId(), p.getUsername(), target, "IDENTITY_PROVIDER", action, details); }
    private void auditByUser(User u, Long target, String action, String details) { auditLogService.logAction(u.getId(), u.getEmail(), target, "EXTERNAL_IDENTITY", action, details); }
}
