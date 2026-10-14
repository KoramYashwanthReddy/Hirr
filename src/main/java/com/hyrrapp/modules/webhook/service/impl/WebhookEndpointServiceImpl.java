package com.hyrrapp.modules.webhook.service.impl;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.superadmin.entity.IntegrationLog;
import com.hyrrapp.modules.superadmin.repository.IntegrationLogRepository;
import com.hyrrapp.modules.webhook.dto.*;
import com.hyrrapp.modules.webhook.security.WebhookDestinationValidator;
import com.hyrrapp.modules.webhook.service.WebhookEndpointService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WebhookEndpointServiceImpl implements WebhookEndpointService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<EventType> SUPPORTED = Set.of(
            EventType.USER_REGISTERED, EventType.PASSWORD_RESET_REQUESTED,
            EventType.APPLICATION_CREATED, EventType.APPLICATION_SUBMITTED,
            EventType.APPLICATION_STATUS_CHANGED, EventType.STAGE_CHANGED,
            EventType.INTERVIEW_CREATED, EventType.INTERVIEW_RESCHEDULED,
            EventType.INTERVIEW_CANCELLED, EventType.INTERVIEW_COMPLETED,
            EventType.INTERVIEW_NO_SHOW);

    private final WebhookConfigRepository repository;
    private final IntegrationLogRepository integrationLogRepository;
    private final WebhookDestinationValidator destinationValidator;
    private final VaultEncryptionService vaultEncryptionService;

    @Override
    public WebhookEventCatalogResponse catalog() {
        return new WebhookEventCatalogResponse(SUPPORTED.stream()
                .sorted(Comparator.comparing(Enum::name))
                .map(e -> new WebhookEventResponse(e.name(), displayName(e), description(e), true))
                .toList());
    }

    @Override
    @Transactional
    public WebhookEndpointResponse create(UserPrincipal principal, CreateWebhookEndpointRequest request) {
        requirePrincipal(principal);
        validateEvents(request.events());
        destinationValidator.validate(request.url());
        WebhookConfig config = WebhookConfig.builder().ownerUserId(principal.getId())
                .name(request.name().trim()).description(trim(request.description())).url(request.url().trim())
                .events(joinEvents(request.events())).active(true).status("ACTIVE")
                .lastStatus("CONFIGURED").configVersion(0).build();
        WebhookConfig saved = repository.save(config);
        String secret = newSecret();
        saved.setSecretToken(encrypt(secret, saved.getId()));
        saved = repository.save(saved);
        audit(principal, "WEBHOOK_ENDPOINT_CREATED", saved);
        return toResponse(saved, secret);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WebhookEndpointResponse> list(UserPrincipal principal, int page, int size) {
        requirePrincipal(principal);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        return repository.findByOwnerUserIdAndStatusNotOrderByCreatedAtDesc(principal.getId(), "ARCHIVED",
                        PageRequest.of(Math.max(page, 0), boundedSize, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(c -> toResponse(c, null));
    }

    @Override
    @Transactional(readOnly = true)
    public WebhookEndpointResponse get(UserPrincipal principal, Long id) {
        return toResponse(findOwned(principal, id), null);
    }

    @Override
    @Transactional
    public WebhookEndpointResponse update(UserPrincipal principal, Long id, UpdateWebhookEndpointRequest request) {
        validateEvents(request.events());
        destinationValidator.validate(request.url());
        WebhookConfig config = findOwned(principal, id);
        checkVersion(config, request.configVersion());
        if ("ARCHIVED".equals(config.getStatus())) throw new BusinessException("Archived webhook endpoints cannot be updated");
        config.setName(request.name().trim()); config.setDescription(trim(request.description()));
        config.setUrl(request.url().trim()); config.setEvents(joinEvents(request.events()));
        config.setLastStatus("CONFIGURED");
        WebhookConfig saved = repository.save(config);
        audit(principal, "WEBHOOK_ENDPOINT_UPDATED", saved);
        return toResponse(saved, null);
    }

    @Override @Transactional
    public WebhookEndpointResponse activate(UserPrincipal principal, Long id) {
        WebhookConfig config = findOwned(principal, id);
        if ("ARCHIVED".equals(config.getStatus())) throw new BusinessException("Archived webhook endpoints cannot be activated");
        if ("ACTIVE".equals(config.getStatus())) return toResponse(config, null);
        config.setStatus("ACTIVE"); config.setActive(true); config.setLastStatus("CONFIGURED");
        WebhookConfig saved = repository.save(config); audit(principal, "WEBHOOK_ENDPOINT_ACTIVATED", saved);
        return toResponse(saved, null);
    }

    @Override @Transactional
    public WebhookEndpointResponse disable(UserPrincipal principal, Long id) {
        WebhookConfig config = findOwned(principal, id);
        if ("ARCHIVED".equals(config.getStatus())) throw new BusinessException("Archived webhook endpoints cannot be disabled");
        if ("DISABLED".equals(config.getStatus())) return toResponse(config, null);
        config.setStatus("DISABLED"); config.setActive(false); config.setLastStatus("CONFIGURED");
        WebhookConfig saved = repository.save(config); audit(principal, "WEBHOOK_ENDPOINT_DISABLED", saved);
        return toResponse(saved, null);
    }

    @Override @Transactional
    public WebhookEndpointResponse rotateSecret(UserPrincipal principal, Long id) {
        WebhookConfig config = findOwned(principal, id);
        if ("ARCHIVED".equals(config.getStatus())) throw new BusinessException("Archived webhook endpoints cannot rotate secrets");
        String secret = newSecret(); config.setSecretToken(encrypt(secret, config.getId()));
        WebhookConfig saved = repository.save(config); audit(principal, "WEBHOOK_SIGNING_SECRET_ROTATED", saved);
        return toResponse(saved, secret);
    }

    @Override @Transactional
    public void archive(UserPrincipal principal, Long id) {
        WebhookConfig config = findOwned(principal, id);
        if (!"ARCHIVED".equals(config.getStatus())) { config.setStatus("ARCHIVED"); config.setActive(false); repository.save(config); }
        audit(principal, "WEBHOOK_ENDPOINT_ARCHIVED", config);
    }

    private WebhookConfig findOwned(UserPrincipal principal, Long id) {
        requirePrincipal(principal);
        return repository.findByIdAndOwnerUserId(id, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Webhook endpoint not found"));
    }
    private void requirePrincipal(UserPrincipal principal) { if (principal == null || principal.getId() == null) throw new AccessDeniedException("Authentication is required"); }
    private void checkVersion(WebhookConfig config, Integer version) { if (!Objects.equals(config.getConfigVersion(), version)) throw new BusinessException("Webhook configuration changed; reload before updating"); }
    private void validateEvents(Set<String> events) { if (events == null || events.isEmpty() || events.stream().anyMatch(e -> { try { return !SUPPORTED.contains(EventType.valueOf(e)); } catch (Exception x) { return true; } })) throw new BusinessException("One or more webhook event types are unsupported"); }
    private String joinEvents(Set<String> events) { return events.stream().map(String::trim).sorted().collect(Collectors.joining(",")); }
    private String newSecret() { byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes); return "whsec_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); }
    private String encrypt(String value, Long id) { EncryptedPayload p = vaultEncryptionService.encrypt(value, "webhook:" + id); return String.join("|", p.cipherText(), p.nonce(), p.keyVersion(), p.algorithm()); }
    private String trim(String value) { return value == null ? null : value.trim(); }
    private WebhookEndpointResponse toResponse(WebhookConfig c, String secret) { return new WebhookEndpointResponse(c.getId(), c.getName(), c.getDescription(), c.getUrl(), Arrays.stream(c.getEvents().split(",")).filter(s -> !s.isBlank()).collect(Collectors.toCollection(LinkedHashSet::new)), c.getStatus(), c.getSecretToken() != null && !c.getSecretToken().isBlank(), c.getConfigVersion(), c.getCreatedAt(), c.getUpdatedAt(), secret); }
    private void audit(UserPrincipal p, String action, WebhookConfig c) { integrationLogRepository.save(IntegrationLog.builder().integrationKey("WEBHOOK").eventTitle(action).detail("endpointId=" + c.getId() + ", ownerUserId=" + p.getId()).status("INFO").dotColor("blue").timestampStr(LocalDateTime.now().toString()).build()); }
    private String displayName(EventType e) { return Arrays.stream(e.name().split("_")).map(s -> s.substring(0,1) + s.substring(1).toLowerCase(Locale.ROOT)).collect(Collectors.joining(" ")); }
    private String description(EventType e) { return "Verified HirrApp " + displayName(e).toLowerCase(Locale.ROOT) + " domain event."; }
}
