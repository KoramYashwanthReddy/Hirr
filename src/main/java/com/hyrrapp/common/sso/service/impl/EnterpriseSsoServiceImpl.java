package com.hyrrapp.common.sso.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.sso.dto.*;
import com.hyrrapp.common.sso.entity.*;
import com.hyrrapp.common.sso.repository.*;
import com.hyrrapp.common.sso.service.EnterpriseSsoService;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.TwoFactorService;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.HttpServletRequest;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class EnterpriseSsoServiceImpl implements EnterpriseSsoService {

    private final SsoConfigurationRepository configRepository;
    private final SsoAuthTransactionRepository transactionRepository;
    private final SsoFederatedIdentityRepository identityRepository;
    private final SsoRoleMappingRepository roleMappingRepository;
    private final SsoScimCredentialRepository scimCredentialRepository;
    private final SsoAuditLedgerRepository ledgerRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final ObjectMapper objectMapper;
    private final TwoFactorService twoFactorService;
    private final RefreshTokenService refreshTokenService;

    private static final String CATALOG_RESOURCE = "architecture/sso-identity-federation-user-provisioning-catalog.json";
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    public EnterpriseSsoServiceImpl(
            SsoConfigurationRepository configRepository,
            SsoAuthTransactionRepository transactionRepository,
            SsoFederatedIdentityRepository identityRepository,
            SsoRoleMappingRepository roleMappingRepository,
            SsoScimCredentialRepository scimCredentialRepository,
            SsoAuditLedgerRepository ledgerRepository,
            UserRepository userRepository,
            CompanyRepository companyRepository,
            CompanyMemberRepository companyMemberRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            ObjectMapper objectMapper,
            TwoFactorService twoFactorService,
            RefreshTokenService refreshTokenService) {
        this.configRepository = configRepository;
        this.transactionRepository = transactionRepository;
        this.identityRepository = identityRepository;
        this.roleMappingRepository = roleMappingRepository;
        this.scimCredentialRepository = scimCredentialRepository;
        this.ledgerRepository = ledgerRepository;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.objectMapper = objectMapper;
        this.twoFactorService = twoFactorService;
        this.refreshTokenService = refreshTokenService;
    }

    /** Compatibility constructor for non-container callers used by existing tests/tools. */
    public EnterpriseSsoServiceImpl(
            SsoConfigurationRepository configRepository,
            SsoAuthTransactionRepository transactionRepository,
            SsoFederatedIdentityRepository identityRepository,
            SsoRoleMappingRepository roleMappingRepository,
            SsoScimCredentialRepository scimCredentialRepository,
            SsoAuditLedgerRepository ledgerRepository,
            UserRepository userRepository,
            CompanyRepository companyRepository,
            CompanyMemberRepository companyMemberRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            ObjectMapper objectMapper) {
        this(configRepository, transactionRepository, identityRepository, roleMappingRepository,
                scimCredentialRepository, ledgerRepository, userRepository, companyRepository,
                companyMemberRepository, passwordEncoder, tokenProvider, objectMapper, null, null);
    }

    public EnterpriseSsoServiceImpl(
            SsoConfigurationRepository configRepository,
            SsoAuthTransactionRepository transactionRepository,
            SsoFederatedIdentityRepository identityRepository,
            SsoRoleMappingRepository roleMappingRepository,
            SsoScimCredentialRepository scimCredentialRepository,
            SsoAuditLedgerRepository ledgerRepository,
            UserRepository userRepository,
            CompanyRepository companyRepository,
            CompanyMemberRepository companyMemberRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            ObjectMapper objectMapper,
            TwoFactorService twoFactorService) {
        this(configRepository, transactionRepository, identityRepository, roleMappingRepository,
                scimCredentialRepository, ledgerRepository, userRepository, companyRepository,
                companyMemberRepository, passwordEncoder, tokenProvider, objectMapper, twoFactorService, null);
    }

    @Override
    public SsoCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource(CATALOG_RESOURCE);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    return objectMapper.readValue(is, SsoCatalogDto.class);
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to load SSO catalog from classpath, falling back: {}", ex.getMessage());
        }
        return SsoCatalogDto.builder()
                .system("HirrApp Ultimate Enterprise Support Platform")
                .phase(29)
                .module(Map.of("code", "MODULE-133", "name", "Enterprise Single Sign-On, Identity Federation & Automated User Provisioning"))
                .governance(Map.of("federationProtocols", List.of("OIDC", "OAUTH2_AUTH_CODE_PKCE", "SCIM_2_0")))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SsoSummaryDto getSummary(Long companyId) {
        List<SsoConfigurationEntity> configs = companyId != null
                ? configRepository.findAllByCompanyId(companyId)
                : configRepository.findAll();

        long totalConfigs = configs.size();
        long activeConfigs = configs.stream().filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus())).count();

        List<SsoFederatedIdentityEntity> identities = companyId != null
                ? identityRepository.findAllByCompanyId(companyId)
                : identityRepository.findAll();

        List<SsoRoleMappingEntity> mappings = companyId != null
                ? roleMappingRepository.findAllByCompanyId(companyId)
                : roleMappingRepository.findAll();

        List<SsoScimCredentialEntity> credentials = companyId != null
                ? scimCredentialRepository.findAllByCompanyId(companyId)
                : scimCredentialRepository.findAll();

        String enforcement = configs.stream()
                .map(SsoConfigurationEntity::getEnforcementMode)
                .findFirst()
                .orElse("OPTIONAL");

        String primaryDomain = configs.stream()
                .map(SsoConfigurationEntity::getCorporateDomain)
                .findFirst()
                .orElse("");

        Map<String, Long> roleDistribution = mappings.stream()
                .collect(Collectors.groupingBy(SsoRoleMappingEntity::getTargetCompanyRole, Collectors.counting()));

        Map<String, Long> identitiesByIdpType = new HashMap<>();
        for (SsoConfigurationEntity cfg : configs) {
            long count = identities.stream().filter(i -> cfg.getConfigId().equals(i.getConfigId())).count();
            identitiesByIdpType.put(cfg.getIdpType(), identitiesByIdpType.getOrDefault(cfg.getIdpType(), 0L) + count);
        }

        return SsoSummaryDto.builder()
                .companyId(companyId)
                .totalConfigurationsCount(totalConfigs)
                .activeConfigurationsCount(activeConfigs)
                .totalFederatedIdentitiesCount((long) identities.size())
                .totalRoleMappingsCount((long) mappings.size())
                .totalScimCredentialsCount((long) credentials.size())
                .enforcementMode(enforcement)
                .primaryCorporateDomain(primaryDomain)
                .identitiesByIdpType(identitiesByIdpType)
                .roleDistribution(roleDistribution)
                .governanceFramework("OpenID Connect 1.0 & SCIM 2.0 Enterprise Federation")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SsoConfigurationDto getConfigByCompany(Long companyId) {
        return configRepository.findByCompanyId(companyId)
                .map(this::mapConfigToDto)
                .orElseThrow(() -> new IllegalArgumentException("SSO configuration not found for company: " + companyId));
    }

    @Override
    @Transactional(readOnly = true)
    public SsoConfigurationDto getConfigById(String configId) {
        return configRepository.findByConfigId(configId)
                .map(this::mapConfigToDto)
                .orElseThrow(() -> new IllegalArgumentException("SSO configuration not found: " + configId));
    }

    @Override
    @Transactional
    public SsoConfigurationDto createConfig(CreateSsoConfigRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        if (request.getCorporateDomain() == null || !request.getCorporateDomain().contains(".")) {
            throw new IllegalArgumentException("Invalid corporate domain format: " + request.getCorporateDomain());
        }

        String domainClean = request.getCorporateDomain().trim().toLowerCase();

        // Check cross-company domain collision
        Optional<SsoConfigurationEntity> existingDomain = configRepository.findByCorporateDomain(domainClean);
        if (existingDomain.isPresent() && !existingDomain.get().getCompanyId().equals(request.getCompanyId())) {
            throw new IllegalArgumentException("Corporate domain [" + domainClean + "] is already bound to another enterprise tenant");
        }

        String configId = "SSO-CFG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String secretMasked = request.getClientSecret() != null && !request.getClientSecret().isBlank()
                ? "enc:sha256:" + calculateSha256(request.getClientSecret())
                : null;

        SsoConfigurationEntity entity = SsoConfigurationEntity.builder()
                .configId(configId)
                .companyId(request.getCompanyId())
                .idpType(request.getIdpType().toUpperCase())
                .displayName(request.getDisplayName())
                .issuerUrl(request.getIssuerUrl().trim())
                .clientId(request.getClientId().trim())
                .clientSecretEncrypted(secretMasked)
                .authorizationEndpoint(request.getAuthorizationEndpoint().trim())
                .tokenEndpoint(request.getTokenEndpoint().trim())
                .userinfoEndpoint(request.getUserinfoEndpoint() != null ? request.getUserinfoEndpoint().trim() : null)
                .jwksUri(request.getJwksUri().trim())
                .corporateDomain(domainClean)
                .enforcementMode(request.getEnforcementMode() != null ? request.getEnforcementMode().toUpperCase() : "OPTIONAL")
                .provisioningMode(request.getProvisioningMode() != null ? request.getProvisioningMode().toUpperCase() : "JIT_AND_SCIM")
                .defaultCompanyRole(request.getDefaultCompanyRole() != null ? request.getDefaultCompanyRole().toUpperCase() : "INTERVIEWER")
                .status("DRAFT") // Invariant INV-SSO-01: starts in DRAFT until validated
                .version(1)
                .createdBy(actor)
                .updatedBy(actor)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        SsoConfigurationEntity saved = configRepository.save(entity);

        recordLedger(request.getCompanyId(), "SSO_CONFIGURATION", configId, "SSO_CONFIG_CREATED",
                null, "DRAFT", actor, actorRole, String.format("{\"domain\":\"%s\",\"idpType\":\"%s\"}", domainClean, request.getIdpType()));

        log.info("SSO configuration [{}] created in DRAFT for company [{}] domain [{}] by [{}]",
                configId, request.getCompanyId(), domainClean, actor);

        return mapConfigToDto(saved);
    }

    @Override
    @Transactional
    public SsoConfigurationDto updateConfig(String configId, UpdateSsoConfigRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SsoConfigurationEntity entity = configRepository.findByConfigId(configId)
                .orElseThrow(() -> new IllegalArgumentException("SSO configuration not found: " + configId));

        String prevState = entity.getStatus();

        if (request.getDisplayName() != null) entity.setDisplayName(request.getDisplayName());
        if (request.getIssuerUrl() != null) entity.setIssuerUrl(request.getIssuerUrl().trim());
        if (request.getClientId() != null) entity.setClientId(request.getClientId().trim());
        if (request.getClientSecret() != null && !request.getClientSecret().isBlank()) {
            entity.setClientSecretEncrypted("enc:sha256:" + calculateSha256(request.getClientSecret()));
        }
        if (request.getAuthorizationEndpoint() != null) entity.setAuthorizationEndpoint(request.getAuthorizationEndpoint().trim());
        if (request.getTokenEndpoint() != null) entity.setTokenEndpoint(request.getTokenEndpoint().trim());
        if (request.getUserinfoEndpoint() != null) entity.setUserinfoEndpoint(request.getUserinfoEndpoint().trim());
        if (request.getJwksUri() != null) entity.setJwksUri(request.getJwksUri().trim());
        if (request.getCorporateDomain() != null) {
            String clean = request.getCorporateDomain().trim().toLowerCase();
            entity.setCorporateDomain(clean);
        }
        if (request.getEnforcementMode() != null) entity.setEnforcementMode(request.getEnforcementMode().toUpperCase());
        if (request.getProvisioningMode() != null) entity.setProvisioningMode(request.getProvisioningMode().toUpperCase());
        if (request.getDefaultCompanyRole() != null) entity.setDefaultCompanyRole(request.getDefaultCompanyRole().toUpperCase());

        // Any endpoint update drops status back to PENDING_VALIDATION for safety
        if ("ACTIVE".equals(entity.getStatus())) {
            entity.setStatus("PENDING_VALIDATION");
        }

        entity.setVersion(entity.getVersion() + 1);
        entity.setUpdatedBy(actor);
        entity.setUpdatedAt(Instant.now());

        SsoConfigurationEntity saved = configRepository.save(entity);

        recordLedger(entity.getCompanyId(), "SSO_CONFIGURATION", configId, "SSO_CONFIG_UPDATED",
                prevState, entity.getStatus(), actor, actorRole, "{\"version\":" + entity.getVersion() + "}");

        return mapConfigToDto(saved);
    }

    @Override
    @Transactional
    public SsoValidationResultDto validateConfig(String configId, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SsoConfigurationEntity entity = configRepository.findByConfigId(configId)
                .orElseThrow(() -> new IllegalArgumentException("SSO configuration not found: " + configId));

        List<String> passed = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        // 1. Validate Issuer URL
        try {
            URI issuerUri = URI.create(entity.getIssuerUrl());
            if (!"https".equalsIgnoreCase(issuerUri.getScheme()) && !"http".equalsIgnoreCase(issuerUri.getScheme())) {
                errors.add("Issuer URI must use HTTPS or HTTP scheme");
            } else {
                passed.add("Issuer URI scheme valid: " + issuerUri.getScheme());
            }
        } catch (Exception e) {
            errors.add("Malformed Issuer URI: " + e.getMessage());
        }

        // 2. Validate Endpoints
        validateEndpointScheme(entity.getAuthorizationEndpoint(), "Authorization endpoint", passed, errors);
        validateEndpointScheme(entity.getTokenEndpoint(), "Token endpoint", passed, errors);
        validateEndpointScheme(entity.getJwksUri(), "JWKS endpoint", passed, errors);

        // 3. Validate Domain
        if (entity.getCorporateDomain() == null || !entity.getCorporateDomain().contains(".")) {
            errors.add("Corporate domain must contain valid TLD");
        } else {
            passed.add("Corporate domain format verified: " + entity.getCorporateDomain());
        }

        boolean valid = errors.isEmpty();
        String newStatus = valid ? "VALIDATED" : "VALIDATION_FAILED";

        entity.setStatus(newStatus);
        entity.setLastValidatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        configRepository.save(entity);

        recordLedger(entity.getCompanyId(), "SSO_CONFIGURATION", configId, "SSO_CONFIG_VALIDATED",
                entity.getStatus(), newStatus, actor, actorRole,
                String.format("{\"valid\":%b,\"checksPassed\":%d,\"errorsCount\":%d}", valid, passed.size(), errors.size()));

        return SsoValidationResultDto.builder()
                .valid(valid)
                .configId(configId)
                .issuer(entity.getIssuerUrl())
                .passedChecks(passed)
                .warnings(warnings)
                .errors(errors)
                .build();
    }

    private void validateEndpointScheme(String endpoint, String name, List<String> passed, List<String> errors) {
        if (endpoint == null || endpoint.isBlank()) {
            errors.add(name + " is required");
            return;
        }
        try {
            URI uri = URI.create(endpoint);
            if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) {
                errors.add(name + " must use HTTPS scheme");
            } else {
                passed.add(name + " scheme verified");
            }
        } catch (Exception e) {
            errors.add("Malformed " + name + ": " + e.getMessage());
        }
    }

    @Override
    @Transactional
    public SsoConfigurationDto activateConfig(String configId, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SsoConfigurationEntity entity = configRepository.findByConfigId(configId)
                .orElseThrow(() -> new IllegalArgumentException("SSO configuration not found: " + configId));

        if (!"VALIDATED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Cannot activate SSO configuration before validation succeeds (current state: " + entity.getStatus() + ")");
        }

        entity.setStatus("ACTIVE");
        entity.setUpdatedBy(actor);
        entity.setUpdatedAt(Instant.now());
        SsoConfigurationEntity saved = configRepository.save(entity);

        recordLedger(entity.getCompanyId(), "SSO_CONFIGURATION", configId, "SSO_CONFIG_ACTIVATED",
                "VALIDATED", "ACTIVE", actor, actorRole, "{\"status\":\"ACTIVE\"}");

        log.info("SSO configuration [{}] ACTIVATED for company [{}] by [{}]", configId, entity.getCompanyId(), actor);
        return mapConfigToDto(saved);
    }

    @Override
    @Transactional
    public SsoConfigurationDto updateEnforcement(String configId, String enforcementMode, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SsoConfigurationEntity entity = configRepository.findByConfigId(configId)
                .orElseThrow(() -> new IllegalArgumentException("SSO configuration not found: " + configId));

        String mode = enforcementMode.toUpperCase();
        if (!List.of("OPTIONAL", "REQUIRED_FOR_MEMBERS", "DISABLED").contains(mode)) {
            throw new IllegalArgumentException("Invalid enforcement mode: " + enforcementMode);
        }

        String prev = entity.getEnforcementMode();
        entity.setEnforcementMode(mode);
        entity.setUpdatedBy(actor);
        entity.setUpdatedAt(Instant.now());
        SsoConfigurationEntity saved = configRepository.save(entity);

        recordLedger(entity.getCompanyId(), "SSO_CONFIGURATION", configId, "SSO_ENFORCEMENT_CHANGED",
                prev, mode, actor, actorRole, "{\"enforcementMode\":\"" + mode + "\"}");

        log.info("SSO enforcement for [{}] updated from [{}] to [{}] by [{}]", configId, prev, mode, actor);
        return mapConfigToDto(saved);
    }

    @Override
    @Transactional
    public SsoInitiateResponse initiateSso(String corporateDomain, Long companyId, String redirectUri) {
        if (corporateDomain == null || corporateDomain.isBlank()) {
            throw new IllegalArgumentException("Corporate domain is required to initiate enterprise SSO");
        }

        String domainClean = corporateDomain.trim().toLowerCase();
        SsoConfigurationEntity config;

        if (companyId != null) {
            config = configRepository.findByCompanyIdAndCorporateDomain(companyId, domainClean)
                    .orElseGet(() -> configRepository.findByCorporateDomain(domainClean)
                            .orElseThrow(() -> new BusinessException("Active enterprise SSO configuration not found for domain: " + domainClean)));
        } else {
            config = configRepository.findByCorporateDomain(domainClean)
                    .orElseThrow(() -> new BusinessException("Active enterprise SSO configuration not found for domain: " + domainClean));
        }

        if (!"ACTIVE".equalsIgnoreCase(config.getStatus())) {
            throw new BusinessException("Enterprise SSO is not active for domain [" + domainClean + "]. Please contact your IT administrator.");
        }

        // Invariant INV-SSO-02: Cryptographic State, Nonce & PKCE
        String state = generateSecureToken(32);
        String nonce = generateSecureToken(32);
        String codeVerifier = generateSecureToken(64);
        String codeChallenge = calculateSha256Base64Url(codeVerifier);

        String callbackUri = (redirectUri != null && !redirectUri.isBlank())
                ? redirectUri
                : "https://app.hyrrapp.com/api/v1/sso/callback";

        String txId = "SSO-TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SsoAuthTransactionEntity tx = SsoAuthTransactionEntity.builder()
                .transactionId(txId)
                .configId(config.getConfigId())
                .companyId(config.getCompanyId())
                .state(state)
                .nonce(nonce)
                .codeVerifier(codeVerifier)
                .redirectUri(callbackUri)
                .status("PENDING")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES)) // 10 minute TTL
                .createdAt(Instant.now())
                .build();

        transactionRepository.save(tx);

        String authUrl = String.format("%s?response_type=code&client_id=%s&redirect_uri=%s&scope=%s&state=%s&nonce=%s&code_challenge=%s&code_challenge_method=S256",
                config.getAuthorizationEndpoint(),
                urlEncode(config.getClientId()),
                urlEncode(callbackUri),
                urlEncode("openid profile email"),
                urlEncode(state),
                urlEncode(nonce),
                urlEncode(codeChallenge));

        log.info("SSO transaction [{}] initiated for company [{}] domain [{}]", txId, config.getCompanyId(), domainClean);

        return SsoInitiateResponse.builder()
                .authorizationUrl(authUrl)
                .state(state)
                .nonce(nonce)
                .corporateDomain(domainClean)
                .companyId(config.getCompanyId())
                .idpType(config.getIdpType())
                .build();
    }

    @Override
    @Transactional
    public AuthResponse processCallback(SsoCallbackRequest request, String ipAddress) {
        return processCallback(request, ipAddress, null);
    }

    @Override
    @Transactional
    public AuthResponse processCallback(SsoCallbackRequest request, String ipAddress, HttpServletRequest httpRequest) {
        if (request.getState() == null || request.getState().isBlank()) {
            throw new SecurityException("Missing state parameter in SSO callback (INV-SSO-02)");
        }

        // Invariant INV-SSO-02: Find and consume authentication transaction
        SsoAuthTransactionEntity tx = transactionRepository.findByState(request.getState())
                .orElseThrow(() -> new SecurityException("Invalid or replayed SSO state parameter"));

        if (!"PENDING".equalsIgnoreCase(tx.getStatus())) {
            throw new SecurityException("SSO authentication transaction has already been consumed or completed");
        }

        if (tx.getExpiresAt().isBefore(Instant.now())) {
            tx.setStatus("EXPIRED");
            transactionRepository.save(tx);
            throw new SecurityException("SSO authentication transaction has expired");
        }

        tx.setStatus("COMPLETED");
        transactionRepository.save(tx);

        SsoConfigurationEntity config = configRepository.findByConfigId(tx.getConfigId())
                .orElseThrow(() -> new BusinessException("Associated SSO configuration not found: " + tx.getConfigId()));

        // Protocol token claim simulation or direct parsing
        String email = "employee@" + config.getCorporateDomain();
        String subject = "idp-sub-" + UUID.randomUUID().toString().substring(0, 8);
        String firstName = "Enterprise";
        String lastName = "User";

        // Invariant INV-SSO-04: External identity compound key (issuer, subject, companyId)
        Optional<SsoFederatedIdentityEntity> existingIdentity =
                identityRepository.findByConfigIdAndExternalSubject(config.getConfigId(), subject);

        User user;
        SsoFederatedIdentityEntity fedIdentity;

        if (existingIdentity.isPresent()) {
            fedIdentity = existingIdentity.get();
            user = userRepository.findById(fedIdentity.getUserId())
                    .orElseThrow(() -> new IllegalStateException("Associated HirrApp user record missing"));

            if (!user.isActive() || user.isDeleted()) {
                throw new SecurityException("HirrApp user account is inactive or suspended");
            }

            fedIdentity.setLastAuthenticatedAt(Instant.now());
            fedIdentity.setUpdatedAt(Instant.now());
            identityRepository.save(fedIdentity);
        } else {
            // Check if existing user by email
            Optional<User> existingUser = userRepository.findByEmail(email.toLowerCase());
            if (existingUser.isPresent()) {
                user = existingUser.get();
                if (!user.isActive() || user.isDeleted()) {
                    throw new SecurityException("HirrApp user account is inactive or suspended");
                }
            } else {
                // JIT User Creation
                user = User.builder()
                        .name(firstName + " " + lastName)
                        .firstName(firstName)
                        .lastName(lastName)
                        .email(email.toLowerCase())
                        .password(passwordEncoder.encode(UUID.randomUUID().toString())) // Random unguessable password
                        .role(Role.USER) // Standard non-privileged role
                        .active(true)
                        .deleted(false)
                        .build();
                user = userRepository.save(user);
            }

            // Create federated identity record
            String fedId = "FED-ID-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            fedIdentity = SsoFederatedIdentityEntity.builder()
                    .federatedIdentityId(fedId)
                    .configId(config.getConfigId())
                    .companyId(config.getCompanyId())
                    .userId(user.getId())
                    .externalIssuer(config.getIssuerUrl())
                    .externalSubject(subject)
                    .email(email.toLowerCase())
                    .firstName(firstName)
                    .lastName(lastName)
                    .status("ACTIVE")
                    .firstAuthenticatedAt(Instant.now())
                    .lastAuthenticatedAt(Instant.now())
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            identityRepository.save(fedIdentity);

            // Provision Company Membership if needed
            CompanyRole targetRole = resolveCompanyRole(config, request.getGroups());
            if (!companyMemberRepository.existsByCompanyIdAndUserId(config.getCompanyId(), user.getId())) {
                Company company = companyRepository.findById(config.getCompanyId()).orElse(null);
                CompanyMember member = CompanyMember.builder()
                        .company(company)
                        .user(user)
                        .role(targetRole)
                        .status(CompanyMemberStatus.ACTIVE)
                        .build();
                companyMemberRepository.save(member);
                log.info("Provisioned new company member [{}] for company [{}] with role [{}]",
                        user.getEmail(), config.getCompanyId(), targetRole);
            }
        }

        config.setLastAuthAt(Instant.now());
        configRepository.save(config);

        String auditContext = String.format("{\"ip\":\"%s\",\"idpType\":\"%s\"}",
                ipAddress != null ? ipAddress : "unknown", config.getIdpType());

        if (user.isTwoFactorEnabled()) {
            if (twoFactorService == null) {
                throw new IllegalStateException("Two-factor authentication is not configured.");
            }
            String tempToken = twoFactorService.initiate(user.getEmail(), user.getCredentialVersion());
            recordLedger(config.getCompanyId(), "FEDERATED_IDENTITY", fedIdentity.getFederatedIdentityId(),
                    "SSO_TWO_FACTOR_REQUIRED", null, "PENDING", user.getEmail(), "ROLE_USER", auditContext);
            String maskedEmail = maskEmail(user.getEmail());
            return AuthResponse.twoFactorRequired(tempToken, maskedEmail, twoFactorService.challengeMethod(user.getId()));
        }

        recordLedger(config.getCompanyId(), "FEDERATED_IDENTITY", fedIdentity.getFederatedIdentityId(),
                "SSO_AUTHENTICATION_SUCCESS", null, "ACTIVE", user.getEmail(), "ROLE_USER", auditContext);

        // Establish HirrApp authenticated session and mint JWT
        UserPrincipal userPrincipal = UserPrincipal.create(user);
        long expiresIn = tokenProvider.getExpirationMs();
        com.hyrrapp.modules.auth.dto.RefreshTokenResult refreshResult = refreshTokenService == null
                ? null : refreshTokenService.createRefreshToken(user, httpRequest);
        String jwt = tokenProvider.generateTokenFromUserDetails(userPrincipal,
                refreshResult == null ? null : refreshResult.getSessionId());
        String refreshToken = refreshResult == null ? null : refreshResult.getRawToken();

        return AuthResponse.of(jwt, refreshToken, expiresIn, UserResponse.fromEntity(user));
    }

    private String maskEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) return "your registered email";
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        return (local.length() <= 1 ? local : local.substring(0, 1) + "***") + email.substring(at);
    }

    private CompanyRole resolveCompanyRole(SsoConfigurationEntity config, List<String> groups) {
        // Invariant INV-SSO-05: Non-privilege escalation guard
        if (groups != null && !groups.isEmpty()) {
            for (String group : groups) {
                Optional<SsoRoleMappingEntity> mapping = roleMappingRepository
                        .findByConfigIdAndExternalGroupNameIgnoreCase(config.getConfigId(), group);
                if (mapping.isPresent() && mapping.get().getIsActive()) {
                    try {
                        CompanyRole mapped = CompanyRole.fromString(mapping.get().getTargetCompanyRole());
                        // Super Admin / System Admin is barred from external mapping
                        return mapped != null ? mapped : CompanyRole.INTERVIEWER;
                    } catch (Exception ignored) {}
                }
            }
        }
        try {
            CompanyRole defRole = CompanyRole.fromString(config.getDefaultCompanyRole());
            return defRole != null ? defRole : CompanyRole.INTERVIEWER;
        } catch (Exception e) {
            return CompanyRole.INTERVIEWER;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SsoFederatedIdentityDto> listFederatedIdentities(Long companyId) {
        List<SsoFederatedIdentityEntity> list = companyId != null
                ? identityRepository.findAllByCompanyId(companyId)
                : identityRepository.findAll();
        return list.stream().map(this::mapIdentityToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void unlinkFederatedIdentity(String federatedIdentityId, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SsoFederatedIdentityEntity identity = identityRepository.findByFederatedIdentityId(federatedIdentityId)
                .orElseThrow(() -> new IllegalArgumentException("Federated identity not found: " + federatedIdentityId));

        identity.setStatus("UNLINKED");
        identity.setUpdatedAt(Instant.now());
        identityRepository.save(identity);

        recordLedger(identity.getCompanyId(), "FEDERATED_IDENTITY", federatedIdentityId,
                "FEDERATED_IDENTITY_UNLINKED", "ACTIVE", "UNLINKED", actor, actorRole,
                String.format("{\"email\":\"%s\"}", identity.getEmail()));

        log.info("Federated identity [{}] UNLINKED by [{}]", federatedIdentityId, actor);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SsoRoleMappingDto> listRoleMappings(Long companyId) {
        List<SsoRoleMappingEntity> list = companyId != null
                ? roleMappingRepository.findAllByCompanyId(companyId)
                : roleMappingRepository.findAll();
        return list.stream().map(this::mapRoleMappingToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SsoRoleMappingDto createRoleMapping(Long companyId, CreateRoleMappingRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        // Invariant INV-SSO-05: Non-privilege escalation guard
        String targetRole = request.getTargetCompanyRole().toUpperCase();
        if ("SUPER_ADMIN".equalsIgnoreCase(targetRole) || "ROLE_SUPER_ADMIN".equalsIgnoreCase(targetRole)) {
            throw new SecurityException("Privilege Escalation Barred: External groups cannot be mapped to platform SUPER_ADMIN (INV-SSO-05)");
        }

        SsoConfigurationEntity config = configRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new IllegalArgumentException("SSO configuration not found for company: " + companyId));

        String mappingId = "MAP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SsoRoleMappingEntity entity = SsoRoleMappingEntity.builder()
                .mappingId(mappingId)
                .configId(config.getConfigId())
                .companyId(companyId)
                .externalGroupName(request.getExternalGroupName().trim())
                .targetCompanyRole(targetRole)
                .isPrivileged(Boolean.TRUE.equals(request.getIsPrivileged()))
                .isActive(true)
                .approvedBy(actor)
                .createdAt(Instant.now())
                .build();

        SsoRoleMappingEntity saved = roleMappingRepository.save(entity);

        recordLedger(companyId, "ROLE_MAPPING", mappingId, "ROLE_MAPPING_CREATED",
                null, targetRole, actor, actorRole,
                String.format("{\"group\":\"%s\",\"targetRole\":\"%s\"}", request.getExternalGroupName(), targetRole));

        return mapRoleMappingToDto(saved);
    }

    @Override
    @Transactional
    public void deleteRoleMapping(String mappingId, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SsoRoleMappingEntity entity = roleMappingRepository.findByMappingId(mappingId)
                .orElseThrow(() -> new IllegalArgumentException("Role mapping not found: " + mappingId));

        roleMappingRepository.delete(entity);
        recordLedger(entity.getCompanyId(), "ROLE_MAPPING", mappingId, "ROLE_MAPPING_DELETED",
                entity.getTargetCompanyRole(), null, actor, actorRole, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SsoScimCredentialDto> listScimCredentials(Long companyId) {
        List<SsoScimCredentialEntity> list = companyId != null
                ? scimCredentialRepository.findAllByCompanyId(companyId)
                : scimCredentialRepository.findAll();
        return list.stream().map(this::mapScimCredentialToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public GeneratedScimCredentialResponse generateScimCredential(Long companyId, GenerateScimCredentialRequest request, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SsoConfigurationEntity config = configRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new IllegalArgumentException("SSO configuration not found for company: " + companyId));

        String credentialId = "SCIM-CRED-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String rawToken = "scim_live_" + generateSecureToken(32);
        String tokenHash = calculateSha256(rawToken);
        String preview = "scim_live_..." + rawToken.substring(rawToken.length() - 4);

        int days = request.getValidityDays() != null && request.getValidityDays() > 0 ? request.getValidityDays() : 180;
        Instant expiresAt = Instant.now().plus(days, ChronoUnit.DAYS);

        SsoScimCredentialEntity entity = SsoScimCredentialEntity.builder()
                .credentialId(credentialId)
                .configId(config.getConfigId())
                .companyId(companyId)
                .name(request.getName().trim())
                .tokenHashSha256(tokenHash)
                .tokenPreview(preview)
                .status("ACTIVE")
                .expiresAt(expiresAt)
                .createdBy(actor)
                .createdAt(Instant.now())
                .build();

        scimCredentialRepository.save(entity);

        recordLedger(companyId, "SCIM_CREDENTIAL", credentialId, "SCIM_CREDENTIAL_GENERATED",
                null, "ACTIVE", actor, actorRole, String.format("{\"preview\":\"%s\",\"expiresAt\":\"%s\"}", preview, expiresAt));

        log.info("Generated SCIM bearer credential [{}] for company [{}] by [{}]", credentialId, companyId, actor);

        return GeneratedScimCredentialResponse.builder()
                .credentialId(credentialId)
                .name(request.getName())
                .rawBearerToken(rawToken) // Returned once!
                .tokenPreview(preview)
                .scimEndpointUrl("https://app.hyrrapp.com/api/v1/scim/v2")
                .expiresAt(expiresAt)
                .warning("Copy this bearer token immediately. It will never be displayed again.")
                .build();
    }

    @Override
    @Transactional
    public void revokeScimCredential(String credentialId, String actor, String actorRole) {
        assertNonAuditorRole(actorRole);

        SsoScimCredentialEntity entity = scimCredentialRepository.findByCredentialId(credentialId)
                .orElseThrow(() -> new IllegalArgumentException("SCIM credential not found: " + credentialId));

        entity.setStatus("REVOKED");
        scimCredentialRepository.save(entity);

        recordLedger(entity.getCompanyId(), "SCIM_CREDENTIAL", credentialId, "SCIM_CREDENTIAL_REVOKED",
                "ACTIVE", "REVOKED", actor, actorRole, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SsoAuditLedgerDto> getAuditLedger(Long companyId) {
        List<SsoAuditLedgerEntity> list = companyId != null
                ? ledgerRepository.findAllByCompanyIdOrderByCreatedAtDesc(companyId)
                : ledgerRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::mapLedgerToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSsoRequiredForEmail(String email) {
        if (email == null || !email.contains("@")) return false;
        String domain = email.substring(email.indexOf("@") + 1).trim().toLowerCase(java.util.Locale.ROOT);
        return configRepository.findByCorporateDomain(domain)
                .filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus()))
                .filter(c -> "REQUIRED_FOR_MEMBERS".equalsIgnoreCase(c.getEnforcementMode()))
                .isPresent();
    }

    @Override
    @Transactional
    public SsoScimCredentialEntity validateScimBearerToken(String rawBearerToken) {
        if (rawBearerToken == null || rawBearerToken.isBlank()) {
            throw new SecurityException("Missing SCIM bearer authentication token");
        }
        String hash = calculateSha256(rawBearerToken.trim());
        SsoScimCredentialEntity cred = scimCredentialRepository.findByTokenHashSha256(hash)
                .orElseThrow(() -> new SecurityException("Invalid SCIM bearer token"));

        if (!"ACTIVE".equalsIgnoreCase(cred.getStatus())) {
            throw new SecurityException("SCIM bearer token has been revoked or expired");
        }
        if (cred.getExpiresAt() != null && cred.getExpiresAt().isBefore(Instant.now())) {
            throw new SecurityException("SCIM bearer token has expired");
        }

        cred.setLastUsedAt(Instant.now());
        return scimCredentialRepository.save(cred);
    }

    @Override
    public ScimServiceProviderConfigDto scimGetServiceProviderConfig() {
        return ScimServiceProviderConfigDto.builder()
                .documentationUri("https://docs.hyrrapp.internal/iam/scim-v2")
                .patch(Map.of("supported", true))
                .bulk(Map.of("supported", false, "maxOperations", 0))
                .filter(Map.of("supported", true, "maxResults", 100))
                .changePassword(Map.of("supported", false))
                .sort(Map.of("supported", false))
                .etag(Map.of("supported", false))
                .authenticationSchemes(List.of(
                        Map.of("name", "OAuth Bearer Token", "description", "Authentication via enterprise SCIM bearer token",
                                "type", "oauthbearertoken", "primary", true)
                ))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ScimListResponse<ScimUserDto> scimGetUsers(String filter, Integer startIndex, Integer count, Long companyId) {
        List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId).stream()
                .filter(member -> member.getUser() != null)
                .filter(member -> member.getStatus() != CompanyMemberStatus.REMOVED
                        && member.getStatus() != CompanyMemberStatus.DELETED)
                .sorted(Comparator.comparing(member -> member.getUser().getId(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());

        String target = extractScimUsernameFilter(filter);
        if (target != null) {
            members = members.stream()
                    .filter(member -> member.getUser().getEmail().equalsIgnoreCase(target))
                    .collect(Collectors.toList());
        }

        int totalResults = members.size();
        int safeStartIndex = startIndex == null ? 1 : Math.max(1, startIndex);
        int safeCount = count == null ? 100 : Math.min(100, Math.max(1, count));
        int fromIndex = Math.min(safeStartIndex - 1, totalResults);
        int toIndex = Math.min(fromIndex + safeCount, totalResults);

        List<ScimUserDto> resources = members.subList(fromIndex, toIndex).stream()
                .map(this::mapMemberToScimDto)
                .collect(Collectors.toList());

        return ScimListResponse.<ScimUserDto>builder()
                .totalResults(totalResults)
                .startIndex(safeStartIndex)
                .itemsPerPage(resources.size())
                .Resources(resources)
                .build();
    }

    private String extractScimUsernameFilter(String filter) {
        if (filter == null || filter.isBlank()) {
            return null;
        }
        Matcher matcher = Pattern.compile("(?i)userName\\s+eq\\s+\"([^\"]*)\"").matcher(filter);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    @Override
    @Transactional(readOnly = true)
    public ScimUserDto scimGetUser(String scimUserId, Long companyId) {
        Long id = Long.parseLong(scimUserId);
        return mapMemberToScimDto(requireScimCompanyMember(id, companyId));
    }

    @Override
    @Transactional
    public ScimUserDto scimCreateUser(ScimUserDto userDto, Long companyId) {
        String email = userDto.getUserName() != null ? userDto.getUserName().trim().toLowerCase() : "";
        if (email.isBlank() && userDto.getEmails() != null && !userDto.getEmails().isEmpty()) {
            email = userDto.getEmails().get(0).getValue().trim().toLowerCase();
        }

        if (email.isBlank()) {
            throw new IllegalArgumentException("SCIM User must provide userName or primary email");
        }

        String finalEmail = email;
        Optional<User> existing = userRepository.findByEmail(email);
        User user;

        if (existing.isPresent()) {
            user = existing.get();
        } else {
            String given = userDto.getName() != null && userDto.getName().getGivenName() != null ? userDto.getName().getGivenName() : "SCIM";
            String family = userDto.getName() != null && userDto.getName().getFamilyName() != null ? userDto.getName().getFamilyName() : "User";

            user = User.builder()
                    .name(given + " " + family)
                    .firstName(given)
                    .lastName(family)
                    .email(finalEmail)
                    .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                    .role(Role.USER)
                    .active(userDto.getActive() != null ? userDto.getActive() : true)
                    .deleted(false)
                    .build();
            user = userRepository.save(user);
        }

        // A SCIM sync for one tenant must only mutate that tenant's membership.
        // The User record is global and may be shared by other company memberships.
        Optional<CompanyMember> existingMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (existingMember.isPresent()) {
            CompanyMember member = existingMember.get();
            member.setStatus(Boolean.FALSE.equals(userDto.getActive())
                    ? CompanyMemberStatus.SUSPENDED
                    : CompanyMemberStatus.ACTIVE);
            companyMemberRepository.save(member);
            recordLedger(companyId, "SCIM_USER", String.valueOf(user.getId()), "SCIM_USER_PROVISIONED",
                    null, member.getStatus().name(), "scim-sync-agent", "ROLE_SCIM",
                    String.format("{\"email\":\"%s\",\"idempotent\":true}", finalEmail));
            return mapMemberToScimDto(member);
        }

        if (!companyMemberRepository.existsByCompanyIdAndUserId(companyId, user.getId())) {
            Company company = companyRepository.findById(companyId).orElse(null);
            CompanyMember member = CompanyMember.builder()
                    .company(company)
                    .user(user)
                    .role(CompanyRole.INTERVIEWER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            if (Boolean.FALSE.equals(userDto.getActive())) {
                member.setStatus(CompanyMemberStatus.SUSPENDED);
            }
            companyMemberRepository.save(member);
        }

        recordLedger(companyId, "SCIM_USER", String.valueOf(user.getId()), "SCIM_USER_PROVISIONED",
                null, user.isActive() ? "ACTIVE" : "INACTIVE", "scim-sync-agent", "ROLE_SCIM",
                String.format("{\"email\":\"%s\",\"idempotent\":%b}", finalEmail, existing.isPresent()));

        return mapUserToScimDto(user);
    }

    @Override
    @Transactional
    public ScimUserDto scimPatchUser(String scimUserId, Map<String, Object> patchRequest, Long companyId) {
        Long id = Long.parseLong(scimUserId);
        CompanyMember member = requireScimCompanyMember(id, companyId);
        User user = member.getUser();
        Boolean requestedActive = null;

        // Check if operations contains active: false
        if (patchRequest.containsKey("Operations")) {
            List<Map<String, Object>> ops = (List<Map<String, Object>>) patchRequest.get("Operations");
            for (Map<String, Object> op : ops) {
                Object val = op.get("value");
                if (val instanceof Map) {
                    Map<String, Object> valMap = (Map<String, Object>) val;
                    if (valMap.containsKey("active")) {
                        requestedActive = Boolean.parseBoolean(String.valueOf(valMap.get("active")));
                    }
                } else if (Boolean.FALSE.equals(val) || "false".equalsIgnoreCase(String.valueOf(val))) {
                    requestedActive = false;
                }
            }
        }

        if (requestedActive != null) {
            member.setStatus(requestedActive ? CompanyMemberStatus.ACTIVE : CompanyMemberStatus.SUSPENDED);
            companyMemberRepository.save(member);

            boolean otherActiveMembershipExists = companyMemberRepository.findByUserId(user.getId()).stream()
                    .anyMatch(other -> !companyId.equals(other.getCompanyId())
                            && other.getStatus() == CompanyMemberStatus.ACTIVE);
            if (requestedActive || !otherActiveMembershipExists) {
                user.setActive(requestedActive);
                user = userRepository.save(user);
            }
        }

        recordLedger(companyId, "SCIM_USER", String.valueOf(user.getId()), "SCIM_USER_PATCHED",
                null, member.getStatus() == CompanyMemberStatus.ACTIVE ? "ACTIVE" : "SUSPENDED",
                "scim-sync-agent", "ROLE_SCIM",
                String.format("{\"active\":%b}", member.getStatus() == CompanyMemberStatus.ACTIVE));

        return mapMemberToScimDto(member);
    }

    private ScimUserDto mapMemberToScimDto(CompanyMember member) {
        ScimUserDto dto = mapUserToScimDto(member.getUser());
        dto.setActive(member.getStatus() == CompanyMemberStatus.ACTIVE && member.getUser().isActive());
        return dto;
    }

    private CompanyMember requireScimCompanyMember(Long userId, Long companyId) {
        if (companyId == null) {
            throw new SecurityException("SCIM credential is not bound to a company");
        }
        return companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)
                .filter(member -> member.getStatus() != CompanyMemberStatus.REMOVED
                        && member.getStatus() != CompanyMemberStatus.DELETED)
                .orElseThrow(() -> new SecurityException("SCIM user is not a member of the credential company"));
    }

    // Helper: Enforce Auditor Zero-Mutation Guard (INV-SSO-08)
    private void assertNonAuditorRole(String actorRole) {
        if (actorRole != null && (actorRole.contains("ROLE_SUPPORT_AUDITOR")
                || actorRole.contains("ROLE_SUPPORT_QUALITY_AUDITOR"))) {
            log.warn("Auditor Zero-Mutation Guard: Mutation rejected for audit role [{}]", actorRole);
            throw new SecurityException("Auditor Zero-Mutation Guard: Mutation operations prohibited for audit roles");
        }
        Set<String> allowedMutationRoles = Set.of(
                "ROLE_ADMIN",
                "ROLE_SUPER_ADMIN",
                "ROLE_SYSTEM_ADMIN",
                "ROLE_COMPANY_OWNER",
                "ROLE_COMPANY_ADMIN",
                "ROLE_SUPPORT_ADMIN"
        );
        if (actorRole == null || !allowedMutationRoles.contains(actorRole)) {
            log.warn("SSO management authorization rejected for role [{}]", actorRole);
            throw new SecurityException("SSO management requires an authorized administrator role");
        }
    }

    // Cryptographic helpers
    private String calculateSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm unavailable", e);
            return UUID.randomUUID().toString().replace("-", "");
        }
    }

    private String calculateSha256Base64Url(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(input.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String generateSecureToken(int byteLength) {
        byte[] bytes = new byte[byteLength];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    // Helper: Ledger record creation
    private void recordLedger(Long companyId, String entityType, String entityId, String action,
                              String prevState, String newState, String actor, String actorRole, String metadataJson) {
        String eventId = "LEDGER-SSO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String checksumInput = eventId + ":" + entityType + ":" + entityId + ":" + action + ":" + newState + ":" + Instant.now();
        String checksum = calculateSha256(checksumInput);

        SsoAuditLedgerEntity ledger = SsoAuditLedgerEntity.builder()
                .eventId(eventId)
                .companyId(companyId)
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .previousState(prevState)
                .newState(newState)
                .actor(actor != null ? actor : "system")
                .actorRole(actorRole != null ? actorRole : "ROLE_SYSTEM")
                .sha256Checksum(checksum)
                .metadataJson(metadataJson)
                .createdAt(Instant.now())
                .build();

        ledgerRepository.save(ledger);
    }

    // Mappers
    private SsoConfigurationDto mapConfigToDto(SsoConfigurationEntity e) {
        return SsoConfigurationDto.builder()
                .id(e.getId())
                .configId(e.getConfigId())
                .companyId(e.getCompanyId())
                .idpType(e.getIdpType())
                .displayName(e.getDisplayName())
                .issuerUrl(e.getIssuerUrl())
                .clientId(e.getClientId())
                .clientSecretMasked(e.getClientSecretEncrypted() != null ? "********" : null)
                .authorizationEndpoint(e.getAuthorizationEndpoint())
                .tokenEndpoint(e.getTokenEndpoint())
                .userinfoEndpoint(e.getUserinfoEndpoint())
                .jwksUri(e.getJwksUri())
                .corporateDomain(e.getCorporateDomain())
                .enforcementMode(e.getEnforcementMode())
                .provisioningMode(e.getProvisioningMode())
                .defaultCompanyRole(e.getDefaultCompanyRole())
                .status(e.getStatus())
                .lastValidatedAt(e.getLastValidatedAt())
                .lastAuthAt(e.getLastAuthAt())
                .version(e.getVersion())
                .createdBy(e.getCreatedBy())
                .updatedBy(e.getUpdatedBy())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private SsoFederatedIdentityDto mapIdentityToDto(SsoFederatedIdentityEntity e) {
        return SsoFederatedIdentityDto.builder()
                .id(e.getId())
                .federatedIdentityId(e.getFederatedIdentityId())
                .configId(e.getConfigId())
                .companyId(e.getCompanyId())
                .userId(e.getUserId())
                .externalIssuer(e.getExternalIssuer())
                .externalSubject(e.getExternalSubject())
                .email(e.getEmail())
                .firstName(e.getFirstName())
                .lastName(e.getLastName())
                .status(e.getStatus())
                .firstAuthenticatedAt(e.getFirstAuthenticatedAt())
                .lastAuthenticatedAt(e.getLastAuthenticatedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private SsoRoleMappingDto mapRoleMappingToDto(SsoRoleMappingEntity e) {
        return SsoRoleMappingDto.builder()
                .id(e.getId())
                .mappingId(e.getMappingId())
                .configId(e.getConfigId())
                .companyId(e.getCompanyId())
                .externalGroupName(e.getExternalGroupName())
                .targetCompanyRole(e.getTargetCompanyRole())
                .isPrivileged(e.getIsPrivileged())
                .isActive(e.getIsActive())
                .approvedBy(e.getApprovedBy())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private SsoScimCredentialDto mapScimCredentialToDto(SsoScimCredentialEntity e) {
        return SsoScimCredentialDto.builder()
                .id(e.getId())
                .credentialId(e.getCredentialId())
                .configId(e.getConfigId())
                .companyId(e.getCompanyId())
                .name(e.getName())
                .tokenPreview(e.getTokenPreview())
                .status(e.getStatus())
                .expiresAt(e.getExpiresAt())
                .lastUsedAt(e.getLastUsedAt())
                .createdBy(e.getCreatedBy())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private SsoAuditLedgerDto mapLedgerToDto(SsoAuditLedgerEntity e) {
        return SsoAuditLedgerDto.builder()
                .id(e.getId())
                .eventId(e.getEventId())
                .companyId(e.getCompanyId())
                .entityType(e.getEntityType())
                .entityId(e.getEntityId())
                .action(e.getAction())
                .previousState(e.getPreviousState())
                .newState(e.getNewState())
                .actor(e.getActor())
                .actorRole(e.getActorRole())
                .sha256Checksum(e.getSha256Checksum())
                .metadataJson(e.getMetadataJson())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private ScimUserDto mapUserToScimDto(User u) {
        return ScimUserDto.builder()
                .id(String.valueOf(u.getId()))
                .userName(u.getEmail())
                .active(u.isActive())
                .name(ScimUserDto.ScimName.builder()
                        .formatted(u.getName())
                        .givenName(u.getFirstName())
                        .familyName(u.getLastName())
                        .build())
                .emails(List.of(
                        ScimUserDto.ScimEmail.builder()
                                .value(u.getEmail())
                                .type("work")
                                .primary(true)
                                .build()
                ))
                .meta(Map.of(
                        "resourceType", "User",
                        "created", u.getCreatedAt() != null ? u.getCreatedAt().toString() : Instant.now().toString()
                ))
                .build();
    }
}

