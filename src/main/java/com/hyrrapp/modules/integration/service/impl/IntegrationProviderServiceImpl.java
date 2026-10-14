package com.hyrrapp.modules.integration.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.CatalogPageResponse;
import com.hyrrapp.modules.integration.dto.CategoryCountDto;
import com.hyrrapp.modules.integration.dto.ChangeProviderStatusRequest;
import com.hyrrapp.modules.integration.dto.CreateProviderRequest;
import com.hyrrapp.modules.integration.dto.IntegrationProviderDto;
import com.hyrrapp.modules.integration.dto.UpdateProviderRequest;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.ProviderLifecycleStatus;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.service.IntegrationProviderService;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationProviderServiceImpl implements IntegrationProviderService {

    private final IntegrationProviderRepository providerRepository;
    private final IntegrationAuthorizationService authorizationService;
    private final SuperAdminAuditLogService auditLogService;
    private final IntegrationAdapterRegistry adapterRegistry;

    @Override
    @PostConstruct
    @Transactional
    public void initializeDefaultProviders() {
        if (providerRepository.count() > 0) {
            // Keep the built-in Slack catalog entry accurate when an older
            // database was initialized before the executable adapter existed.
            providerRepository.findByProviderId("slack").ifPresent(slack -> {
                slack.setAdapterImplemented(true);
                slack.setAuthType(IntegrationAuthType.OAUTH2);
                slack.setDescription("Secure Slack workspace integration for recruitment notifications and authorized workspace/channel inspection.");
                slack.setDetailedDescription("Uses Slack OAuth to verify the connected workspace, read authorized channels, and post recruitment notifications through the existing delivery workflow. No arbitrary Slack API proxy is exposed.");
                slack.setSupportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT,VIEW_DETAILS,CONFIGURE_INTEGRATION");
                providerRepository.save(slack);
            });
            providerRepository.findByProviderId("openai-screening").ifPresent(openai -> {
                openai.setAdapterImplemented(true);
                openai.setAuthType(IntegrationAuthType.API_KEY);
                openai.setDescription("OpenAI-powered screening analysis for explicitly supplied recruitment text.");
                openai.setDetailedDescription("Sends only an authorized, bounded screening prompt to OpenAI Chat Completions and returns untrusted analysis with usage metadata when supplied by the provider. HirrApp does not automatically send full profiles or resumes.");
                openai.setSupportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT,VIEW_DETAILS,CONFIGURE_INTEGRATION");
                providerRepository.save(openai);
            });
            return;
        }

        log.info("Seeding default Integration Providers into catalog...");
        List<IntegrationProvider> defaultProviders = List.of(
                IntegrationProvider.builder()
                        .providerId("slack")
                        .name("Slack Workspace Notifications")
                        .description("Secure Slack workspace integration for recruitment notifications and authorized workspace/channel inspection.")
                        .detailedDescription("Uses Slack OAuth to verify the connected workspace, read authorized channels, and post recruitment notifications through the existing delivery workflow. No arbitrary Slack API proxy is exposed.")
                        .category(IntegrationCategory.COMMUNICATIONS)
                        .authType(IntegrationAuthType.OAUTH2)
                        .providerType("EXTERNAL_SERVICE")
                        .supportedScopes("PLATFORM,COMPANY")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT,VIEW_DETAILS,CONFIGURE_INTEGRATION")
                        .docsUrl("https://api.slack.com")
                        .websiteUrl("https://slack.com")
                        .iconKey("slack")
                        .status("ACTIVE")
                        .adapterImplemented(true)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("google-calendar")
                        .name("Google Calendar Scheduling")
                        .description("Bi-directional recruiter & interviewer calendar sync, automated interview slots and RSVP updates.")
                        .detailedDescription("Integrates directly with Google Calendar via Google Workspace OAuth to synchronize interview invites, detect interviewer schedule conflicts, and update RSVPs dynamically.")
                        .category(IntegrationCategory.CALENDAR_CONFERENCING)
                        .authType(IntegrationAuthType.OAUTH2)
                        .providerType("EXTERNAL_SERVICE")
                        .supportedScopes("COMPANY,PERSONAL_USER")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT")
                        .docsUrl("https://developers.google.com/calendar")
                        .websiteUrl("https://calendar.google.com")
                        .iconKey("calendar")
                        .status("ACTIVE")
                        .adapterImplemented(false)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("microsoft-teams")
                        .name("Microsoft Teams Collaboration")
                        .description("Team notifications, automated interview scheduling, and candidate review meeting creation.")
                        .detailedDescription("Enables enterprise collaboration within Microsoft 365. Posts interview updates to Microsoft Teams channels and schedules video conferences for hiring loops.")
                        .category(IntegrationCategory.COMMUNICATIONS)
                        .authType(IntegrationAuthType.OAUTH2)
                        .providerType("EXTERNAL_SERVICE")
                        .supportedScopes("COMPANY")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT")
                        .docsUrl("https://learn.microsoft.com/en-us/microsoftteams/platform/")
                        .websiteUrl("https://www.microsoft.com/microsoft-teams")
                        .iconKey("teams")
                        .status("ACTIVE")
                        .adapterImplemented(false)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("zoom-meetings")
                        .name("Zoom Video Conferencing")
                        .description("Dynamic video interview room link generation with calendar synchronization.")
                        .detailedDescription("Automatically generates unique, secure Zoom meeting rooms upon interview confirmation and embeds join URLs in calendar invites sent to candidates.")
                        .category(IntegrationCategory.CALENDAR_CONFERENCING)
                        .authType(IntegrationAuthType.OAUTH2)
                        .providerType("EXTERNAL_SERVICE")
                        .supportedScopes("COMPANY,PERSONAL_USER")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT")
                        .docsUrl("https://developers.zoom.us/docs/")
                        .websiteUrl("https://zoom.us")
                        .iconKey("video")
                        .status("ACTIVE")
                        .adapterImplemented(false)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("greenhouse-ats")
                        .name("Greenhouse Recruiting ATS")
                        .description("Read-only access to Greenhouse Harvest v3 jobs, candidates, and applications.")
                        .detailedDescription("Uses Greenhouse Harvest v3 OAuth and exposes authorized record retrieval. HirrApp import, export, and bidirectional synchronization are not implemented.")
                        .category(IntegrationCategory.RECRUITMENT_ATS)
                        .authType(IntegrationAuthType.OAUTH2)
                        .providerType("EXTERNAL_SERVICE")
                        .supportedScopes("COMPANY")
                        .supportedCapabilities("VIEW_CATALOG,VIEW_DETAILS,INITIATE_AUTH,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT")
                        .docsUrl("https://harvestdocs.greenhouse.io/docs/authentication")
                        .websiteUrl("https://www.greenhouse.com")
                        .iconKey("briefcase")
                        .status("ACTIVE")
                        .adapterImplemented(true)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("lever-ats")
                        .name("Lever Candidate Sync")
                        .description("Seamless sync between HirrApp job postings, applicant pipelines, and Lever opportunities.")
                        .detailedDescription("Bi-directional pipeline synchronization with Lever recruiting system, mapping postings and candidates effortlessly.")
                        .category(IntegrationCategory.RECRUITMENT_ATS)
                        .authType(IntegrationAuthType.OAUTH2)
                        .providerType("EXTERNAL_SERVICE")
                        .supportedScopes("COMPANY")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT")
                        .docsUrl("https://hire.lever.co/developer/documentation")
                        .websiteUrl("https://www.lever.co")
                        .iconKey("users")
                        .status("ACTIVE")
                        .adapterImplemented(false)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("smtp-relay")
                        .name("Custom Enterprise SMTP Relay")
                        .description("Custom dedicated SMTP mail server configuration for candidate correspondence and invites.")
                        .detailedDescription("Configures outbound corporate SMTP credentials for sending branded email invitations and recruiter updates through customer email infrastructure.")
                        .category(IntegrationCategory.COMMUNICATIONS)
                        .authType(IntegrationAuthType.BASIC_AUTH)
                        .providerType("INTERNAL_SERVICE")
                        .supportedScopes("PLATFORM,COMPANY")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT")
                        .docsUrl("https://tools.ietf.org/html/rfc5321")
                        .websiteUrl("https://ietf.org")
                        .iconKey("mail")
                        .status("ACTIVE")
                        .adapterImplemented(false)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("stripe-billing")
                        .name("Stripe Invoicing & Billing")
                        .description("Subscription management, metered hiring platform usage billing, and payment processing.")
                        .detailedDescription("Handles corporate billing plans, enterprise seat licensing, and metered recruitment usage through Stripe.")
                        .category(IntegrationCategory.PAYMENTS_BILLING)
                        .authType(IntegrationAuthType.API_KEY)
                        .providerType("EXTERNAL_SERVICE")
                        .supportedScopes("PLATFORM,COMPANY")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT")
                        .docsUrl("https://stripe.com/docs/api")
                        .websiteUrl("https://stripe.com")
                        .iconKey("credit-card")
                        .status("ACTIVE")
                        .adapterImplemented(false)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("google-sso")
                        .name("Google Workspace Identity SSO")
                        .description("Enterprise single sign-on authentication and corporate directory user provisioning.")
                        .detailedDescription("Enterprise SAML and OpenID Connect single sign-on enabling seamless corporate directory authentication for all company members.")
                        .category(IntegrationCategory.AUTHENTICATION_SSO)
                        .authType(IntegrationAuthType.OAUTH2)
                        .providerType("IDENTITY_PROVIDER")
                        .supportedScopes("PLATFORM,COMPANY")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT")
                        .docsUrl("https://developers.google.com/identity")
                        .websiteUrl("https://workspace.google.com")
                        .iconKey("shield")
                        .status("ACTIVE")
                        .adapterImplemented(false)
                        .build(),
                IntegrationProvider.builder()
                        .providerId("openai-screening")
                        .name("OpenAI Candidate Evaluation")
                        .description("OpenAI-powered screening analysis for explicitly supplied recruitment text.")
                        .detailedDescription("Sends only an authorized, bounded screening prompt to OpenAI Chat Completions and returns untrusted analysis with usage metadata when supplied by the provider. HirrApp does not automatically send full profiles or resumes.")
                        .category(IntegrationCategory.AI_ANALYTICS)
                        .authType(IntegrationAuthType.API_KEY)
                        .providerType("EXTERNAL_SERVICE")
                        .supportedScopes("PLATFORM,COMPANY")
                        .supportedCapabilities("VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION,TOGGLE_STATUS,DISCONNECT,VIEW_DETAILS,CONFIGURE_INTEGRATION")
                        .docsUrl("https://platform.openai.com/docs")
                        .websiteUrl("https://openai.com")
                        .iconKey("cpu")
                        .status("ACTIVE")
                        .adapterImplemented(true)
                        .build()
        );

        providerRepository.saveAll(defaultProviders);
        log.info("Default Integration Providers successfully seeded: {} entries", defaultProviders.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntegrationProviderDto> listProviders(UserPrincipal principal, IntegrationCategory category, IntegrationScope scope) {
        Specification<IntegrationProvider> spec = buildCatalogSpecification(principal, null, category, null, null, null, null, scope);
        return providerRepository.findAll(spec).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogPageResponse<IntegrationProviderDto> getCatalog(
            UserPrincipal principal,
            String search,
            IntegrationCategory category,
            String providerType,
            ProviderLifecycleStatus status,
            IntegrationAuthType authType,
            String capability,
            IntegrationScope scope,
            Pageable pageable) {

        Specification<IntegrationProvider> spec = buildCatalogSpecification(
                principal, search, category, providerType, status, authType, capability, scope
        );

        Page<IntegrationProvider> page = providerRepository.findAll(spec, pageable);
        List<IntegrationProviderDto> dtos = page.getContent().stream()
                .map(this::toDto)
                .collect(Collectors.toList());

        return CatalogPageResponse.<IntegrationProviderDto>builder()
                .items(dtos)
                .currentPage(page.getNumber())
                .pageSize(page.getSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .isFirst(page.isFirst())
                .isLast(page.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public IntegrationProviderDto getProviderByProviderId(String providerId) {
        return providerRepository.findByProviderId(providerId)
                .map(this::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("Integration provider not found with id: " + providerId));
    }

    @Override
    @Transactional(readOnly = true)
    public IntegrationProviderDto getProviderDetails(UserPrincipal principal, String providerKey) {
        IntegrationProvider provider = providerRepository.findByProviderId(providerKey)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found in registry: " + providerKey));

        boolean canManageCatalog = authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CATALOG);
        if (!canManageCatalog) {
            // Ordinary users can only inspect ACTIVE and DEPRECATED providers
            if ("DRAFT".equalsIgnoreCase(provider.getStatus()) || "DISABLED".equalsIgnoreCase(provider.getStatus())) {
                throw new ResourceNotFoundException("Provider not found or currently unavailable: " + providerKey);
            }

            // Check if user has access to at least one supported scope
            List<IntegrationScope> supportedScopes = parseScopes(provider.getSupportedScopes());
            Long userCompanyId = principal != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
            boolean hasScopeAccess = supportedScopes.isEmpty() || supportedScopes.stream()
                    .anyMatch(s -> authorizationService.canAccessScope(principal, s, userCompanyId));

            if (!hasScopeAccess) {
                throw new AccessDeniedException("User is not authorized to view provider for this scope");
            }
        }

        return toDto(provider);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryCountDto> getCategoriesWithCounts(UserPrincipal principal) {
        boolean canManageCatalog = authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CATALOG);
        List<String> visibleStatuses = canManageCatalog
                ? List.of("DRAFT", "ACTIVE", "DEPRECATED", "DISABLED")
                : List.of("ACTIVE", "DEPRECATED");

        List<CategoryCountDto> result = new ArrayList<>();
        for (IntegrationCategory cat : IntegrationCategory.values()) {
            long count = providerRepository.countByCategoryAndStatusIn(cat, visibleStatuses);
            result.add(CategoryCountDto.builder()
                    .category(cat)
                    .displayName(cat.getDisplayName())
                    .providerCount(count)
                    .build());
        }
        return result;
    }

    @Override
    @Transactional
    public IntegrationProviderDto createProvider(UserPrincipal principal, CreateProviderRequest request) {
        if (!authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CATALOG)) {
            throw new AccessDeniedException("Access denied: only platform administrators can create integration providers");
        }

        String normalizedKey = request.getProviderKey().trim().toLowerCase();
        if (providerRepository.existsByProviderId(normalizedKey)) {
            throw new DuplicateResourceException("Provider with key '" + normalizedKey + "' already exists");
        }

        String scopesStr = request.getSupportedScopes().stream()
                .map(IntegrationScope::name)
                .collect(Collectors.joining(","));

        String capabilitiesStr = request.getSupportedCapabilities() != null
                ? String.join(",", request.getSupportedCapabilities())
                : "VIEW_CATALOG";

        String initialStatus = request.getLifecycleStatus() != null
                ? request.getLifecycleStatus().name()
                : ProviderLifecycleStatus.DRAFT.name();

        IntegrationProvider provider = IntegrationProvider.builder()
                .providerId(normalizedKey)
                .name(request.getName().trim())
                .description(request.getDescription().trim())
                .detailedDescription(request.getDetailedDescription() != null ? request.getDetailedDescription().trim() : null)
                .category(request.getCategory())
                .authType(request.getAuthType())
                .providerType(request.getProviderType() != null ? request.getProviderType().trim() : "EXTERNAL_SERVICE")
                .supportedScopes(scopesStr)
                .supportedCapabilities(capabilitiesStr)
                .docsUrl(request.getDocsUrl())
                .websiteUrl(request.getWebsiteUrl())
                .iconKey(request.getIconKey() != null ? request.getIconKey().trim() : "default-provider")
                .status(initialStatus)
                .adapterImplemented(Boolean.TRUE.equals(request.getAdapterImplemented()))
                .build();

        IntegrationProvider saved = providerRepository.save(provider);

        Long actorId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getEmail() : "system";
        auditLogService.logAction(
                actorId,
                actorEmail,
                saved.getId(),
                saved.getProviderId(),
                "CREATE_PROVIDER",
                "Created new provider registry definition: " + saved.getProviderId() + " (" + saved.getName() + ")"
        );

        log.info("Admin {} created provider registry definition: {}", principal != null ? principal.getEmail() : "system", saved.getProviderId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public IntegrationProviderDto updateProvider(UserPrincipal principal, String providerKey, UpdateProviderRequest request) {
        if (!authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CATALOG)) {
            throw new AccessDeniedException("Access denied: only platform administrators can update integration providers");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(providerKey)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found in registry: " + providerKey));

        provider.setName(request.getName().trim());
        provider.setDescription(request.getDescription().trim());
        if (request.getDetailedDescription() != null) {
            provider.setDetailedDescription(request.getDetailedDescription().trim());
        }
        provider.setCategory(request.getCategory());
        provider.setAuthType(request.getAuthType());
        if (request.getProviderType() != null) {
            provider.setProviderType(request.getProviderType().trim());
        }

        String scopesStr = request.getSupportedScopes().stream()
                .map(IntegrationScope::name)
                .collect(Collectors.joining(","));
        provider.setSupportedScopes(scopesStr);

        if (request.getSupportedCapabilities() != null) {
            provider.setSupportedCapabilities(String.join(",", request.getSupportedCapabilities()));
        }

        provider.setDocsUrl(request.getDocsUrl());
        provider.setWebsiteUrl(request.getWebsiteUrl());
        if (request.getIconKey() != null) {
            provider.setIconKey(request.getIconKey().trim());
        }
        if (request.getAdapterImplemented() != null) {
            provider.setAdapterImplemented(request.getAdapterImplemented());
        }

        IntegrationProvider saved = providerRepository.save(provider);

        Long actorId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getEmail() : "system";
        auditLogService.logAction(
                actorId,
                actorEmail,
                saved.getId(),
                saved.getProviderId(),
                "UPDATE_PROVIDER",
                "Updated provider registry metadata for: " + saved.getProviderId()
        );

        return toDto(saved);
    }

    @Override
    @Transactional
    public IntegrationProviderDto changeProviderStatus(UserPrincipal principal, String providerKey, ChangeProviderStatusRequest request) {
        if (!authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CATALOG)) {
            throw new AccessDeniedException("Access denied: only platform administrators can change provider lifecycle status");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(providerKey)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found in registry: " + providerKey));

        ProviderLifecycleStatus currentStatus;
        try {
            currentStatus = ProviderLifecycleStatus.valueOf(provider.getStatus().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            currentStatus = ProviderLifecycleStatus.DRAFT;
        }

        ProviderLifecycleStatus targetStatus = request.getTargetStatus();
        if (currentStatus == targetStatus) {
            return toDto(provider);
        }

        // Validate lifecycle transition rules:
        // DISABLED cannot transition directly back to ACTIVE without going through DRAFT or explicit re-verification
        if (currentStatus == ProviderLifecycleStatus.DISABLED && targetStatus == ProviderLifecycleStatus.ACTIVE) {
            throw new BadRequestException("Disabled provider cannot transition directly to ACTIVE. Transition to DRAFT first to review configuration.");
        }

        String oldStatus = provider.getStatus();
        provider.setStatus(targetStatus.name());
        IntegrationProvider saved = providerRepository.save(provider);

        Long actorId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getEmail() : "system";
        auditLogService.logAction(
                actorId,
                actorEmail,
                saved.getId(),
                saved.getProviderId(),
                "CHANGE_PROVIDER_LIFECYCLE",
                "Changed lifecycle status from " + oldStatus + " to " + targetStatus.name() + " for provider: " + saved.getProviderId() + ". Reason: " + (request.getReason() != null ? request.getReason() : "None")
        );

        log.info("Lifecycle status changed for provider {} from {} to {} by {}",
                saved.getProviderId(), oldStatus, targetStatus.name(),
                principal != null ? principal.getEmail() : "system");

        return toDto(saved);
    }

    private Specification<IntegrationProvider> buildCatalogSpecification(
            UserPrincipal principal,
            String search,
            IntegrationCategory category,
            String providerType,
            ProviderLifecycleStatus status,
            IntegrationAuthType authType,
            String capability,
            IntegrationScope scope) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            boolean canManageCatalog = authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CATALOG);

            // Lifecycle visibility predicate
            if (!canManageCatalog) {
                // Ordinary users only see ACTIVE and DEPRECATED providers
                predicates.add(root.get("status").in("ACTIVE", "DEPRECATED"));
            } else if (status != null) {
                // Platform admin filtered by specific status
                predicates.add(cb.equal(cb.upper(root.get("status")), status.name()));
            }

            // Category filter
            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }

            // Provider Type filter
            if (providerType != null && !providerType.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("providerType")), providerType.trim().toUpperCase()));
            }

            // Auth Type filter
            if (authType != null) {
                predicates.add(cb.equal(root.get("authType"), authType));
            }

            // Capability filter (substring in comma-separated field)
            if (capability != null && !capability.isBlank()) {
                predicates.add(cb.like(cb.upper(root.get("supportedCapabilities")), "%" + capability.trim().toUpperCase() + "%"));
            }

            // Scope filter (substring in comma-separated field)
            if (scope != null) {
                predicates.add(cb.like(cb.upper(root.get("supportedScopes")), "%" + scope.name() + "%"));
            }

            // Text search (name, providerId, description)
            if (search != null && !search.isBlank()) {
                String term = "%" + search.trim().toLowerCase() + "%";
                Predicate nameMatch = cb.like(cb.lower(root.get("name")), term);
                Predicate keyMatch = cb.like(cb.lower(root.get("providerId")), term);
                Predicate descMatch = cb.like(cb.lower(root.get("description")), term);
                predicates.add(cb.or(nameMatch, keyMatch, descMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private IntegrationProviderDto toDto(IntegrationProvider entity) {
        boolean isAdapterImplemented = adapterRegistry.hasAdapter(entity.getProviderId()) || Boolean.TRUE.equals(entity.getAdapterImplemented());
        boolean isActive = "ACTIVE".equalsIgnoreCase(entity.getStatus());
        // Honest connection readiness computation:
        boolean connectionSupported = isAdapterImplemented && isActive;

        return IntegrationProviderDto.builder()
                .id(entity.getId())
                .providerId(entity.getProviderId())
                .providerKey(entity.getProviderId())
                .name(entity.getName())
                .description(entity.getDescription())
                .detailedDescription(entity.getDetailedDescription())
                .category(entity.getCategory())
                .authType(entity.getAuthType())
                .providerType(entity.getProviderType() != null ? entity.getProviderType() : "EXTERNAL_SERVICE")
                .supportedScopes(parseScopes(entity.getSupportedScopes()))
                .supportedCapabilities(parseCapabilities(entity.getSupportedCapabilities()))
                .docsUrl(entity.getDocsUrl())
                .websiteUrl(entity.getWebsiteUrl())
                .iconKey(entity.getIconKey())
                .status(entity.getStatus())
                .adapterImplemented(isAdapterImplemented)
                .connectionSupported(connectionSupported)
                .build();
    }

    private List<IntegrationScope> parseScopes(String scopesStr) {
        if (scopesStr == null || scopesStr.isBlank()) {
            return List.of();
        }
        return Arrays.stream(scopesStr.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return IntegrationScope.valueOf(s);
                    } catch (IllegalArgumentException e) {
                        return null;
                    }
                })
                .filter(s -> s != null)
                .collect(Collectors.toList());
    }

    private List<String> parseCapabilities(String capabilitiesStr) {
        if (capabilitiesStr == null || capabilitiesStr.isBlank()) {
            return List.of();
        }
        return Arrays.stream(capabilitiesStr.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
