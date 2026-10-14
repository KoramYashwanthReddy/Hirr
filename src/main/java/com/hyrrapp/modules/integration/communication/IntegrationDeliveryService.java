package com.hyrrapp.modules.integration.communication;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.entity.*;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.repository.*;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor @Slf4j
public class IntegrationDeliveryService {
    private final IntegrationDeliveryRepository deliveryRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationActivityLogRepository activityLogRepository;
    private final IntegrationOwnershipService ownershipService;
    private final IntegrationCredentialVaultService vaultService;
    private final IntegrationAdapterRegistry adapterRegistry;

    @Transactional
    public DeliveryResponse queueTestEmail(UserPrincipal principal, Long instanceId, TestEmailRequest request) {
        IntegrationInstance instance = authorized(principal, instanceId, "smtp-relay");
        return response(save(instance, principal, "EMAIL", request.getRecipient().trim()));
    }

    @Transactional
    public DeliveryResponse queueTestMessage(UserPrincipal principal, Long instanceId, TestMessageRequest request) {
        IntegrationInstance instance = authorized(principal, instanceId, "slack");
        String destination = request.getChannel();
        if (destination == null || destination.isBlank()) {
            throw new IllegalArgumentException("A Slack channel is required for a test message");
        }
        return response(save(instance, principal, "COMMUNICATION", destination.trim()));
    }

    @Transactional(readOnly = true)
    public Page<DeliveryResponse> history(UserPrincipal principal, Long instanceId, Pageable pageable) {
        IntegrationInstance instance = get(instanceId);
        ownershipService.verifyAccess(principal, instance, IntegrationCapability.VIEW_LOGS);
        return deliveryRepository.findByIntegrationIdOrderByCreatedAtDesc(instanceId, pageable).map(this::response);
    }

    @Transactional(readOnly = true)
    public DeliveryResponse get(UserPrincipal principal, Long instanceId, Long deliveryId) {
        IntegrationInstance instance = get(instanceId);
        ownershipService.verifyAccess(principal, instance, IntegrationCapability.VIEW_LOGS);
        IntegrationDelivery delivery = deliveryRepository.findById(deliveryId).orElseThrow(() -> new ResourceNotFoundException("Delivery not found: " + deliveryId));
        if (!delivery.getIntegrationId().equals(instanceId)) throw new ResourceNotFoundException("Delivery not found: " + deliveryId);
        return response(delivery);
    }

    @Transactional
    public Optional<IntegrationDelivery> claim(Long id) {
        Optional<IntegrationDelivery> candidate = deliveryRepository.lockById(id);
        if (candidate.isEmpty()) return Optional.empty();
        IntegrationDelivery d = candidate.get();
        if (!EnumSet.of(DeliveryStatus.QUEUED, DeliveryStatus.RETRY_SCHEDULED).contains(d.getStatus()) || d.getAvailableAt().isAfter(LocalDateTime.now())) return Optional.empty();
        d.setStatus(DeliveryStatus.PROCESSING); d.setAttemptCount(d.getAttemptCount() + 1);
        return Optional.of(deliveryRepository.save(d));
    }

    public List<Long> dueIds() {
        return deliveryRepository.findTop20ByStatusInAndAvailableAtLessThanEqualOrderByAvailableAtAsc(
                List.of(DeliveryStatus.QUEUED, DeliveryStatus.RETRY_SCHEDULED), LocalDateTime.now()).stream().map(IntegrationDelivery::getId).toList();
    }

    public AdapterOperationResult deliver(IntegrationDelivery delivery) {
        IntegrationInstance instance = get(delivery.getIntegrationId());
        IntegrationAdapter adapter = adapterRegistry.getRequiredAdapter(instance.getProviderId());
        Map<String, Object> config = parse(instance.getConfigMetadata());
        Map<String, String> credentials = vaultService.getInternalDecryptedCredentials(instance.getId());
        AdapterExecutionContext context = AdapterExecutionContext.builder().instanceId(instance.getId()).providerId(instance.getProviderId())
                .instanceName(instance.getName()).scope(instance.getScope()).companyId(instance.getCompanyId()).userId(instance.getUserId())
                .configuration(config).credentials(credentials).performedBy(delivery.getRequestedBy()).build();
        Map<String,Object> params = "EMAIL".equals(delivery.getChannel())
                ? Map.of("recipient", delivery.getDestination(), "subject", "HirrApp SMTP integration test", "text", "This confirms that the HirrApp SMTP integration can submit outbound mail.")
                : Map.of("channel", delivery.getDestination(), "text", "HirrApp integration test: Slack communication delivery is configured.");
        return adapter.executeOperation("SEND_NOTIFICATION", context, params);
    }

    @Transactional
    public void complete(Long id, AdapterOperationResult result) {
        IntegrationDelivery d = deliveryRepository.lockById(id).orElseThrow();
        if (result.isSuccessful()) {
            d.setStatus(DeliveryStatus.ACCEPTED); d.setAcceptedAt(LocalDateTime.now());
            if (result.getData() instanceof Map<?, ?> data && data.get("providerMessageId") != null) d.setProviderReference(String.valueOf(data.get("providerMessageId")));
            d.setFailureSummary(null);
        } else {
            d.setFailureSummary(safe(result.getMessage()));
            if (transientFailure(result.getErrorCode()) && d.getAttemptCount() < d.getMaxAttempts()) {
                d.setStatus(DeliveryStatus.RETRY_SCHEDULED);
                d.setAvailableAt(LocalDateTime.now().plusSeconds((long) Math.min(300, 10 * (1 << (d.getAttemptCount() - 1))) + new Random().nextInt(5)));
            } else d.setStatus(DeliveryStatus.FAILED);
        }
        deliveryRepository.save(d); audit(d, result.isSuccessful() ? "DELIVERY_ACCEPTED" : "DELIVERY_FAILED");
    }

    private IntegrationDelivery save(IntegrationInstance i, UserPrincipal p, String channel, String destination) {
        if (!i.isEnabled() || i.getStatus() != IntegrationLifecycleState.CONNECTED) throw new IllegalStateException("Integration must be enabled and CONNECTED before sending a test delivery");
        IntegrationDelivery d = deliveryRepository.save(IntegrationDelivery.builder().integrationId(i.getId()).providerId(i.getProviderId()).scope(i.getScope())
                .companyId(i.getCompanyId()).requestedBy(p.getUsername()).channel(channel).destination(destination).availableAt(LocalDateTime.now()).build());
        audit(d, "TEST_DELIVERY_QUEUED"); return d;
    }
    private IntegrationInstance authorized(UserPrincipal p, Long id, String provider) {
        IntegrationInstance i = get(id); ownershipService.verifyAccess(p, i, IntegrationCapability.TEST_CONNECTION);
        if (!provider.equals(i.getProviderId())) throw new IllegalArgumentException("This endpoint is not supported by provider " + i.getProviderId()); return i;
    }
    private IntegrationInstance get(Long id) { return instanceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + id)); }
    @SuppressWarnings("unchecked") private Map<String,Object> parse(String json) { try { return json == null || json.isBlank() ? Map.of() : new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, Map.class); } catch (Exception e) { return Map.of(); } }
    private boolean transientFailure(AdapterErrorCode c) { return c == AdapterErrorCode.CONNECTION_TIMEOUT || c == AdapterErrorCode.PROVIDER_UNAVAILABLE || c == AdapterErrorCode.RATE_LIMITED; }
    private String safe(String s) { if (s == null) return "Provider rejected delivery"; return s.replaceAll("(?i)(token|password|secret|key)=\\S+", "$1=***").substring(0, Math.min(500, s.length())); }
    private void audit(IntegrationDelivery d, String event) { activityLogRepository.save(IntegrationActivityLog.builder().instanceId(d.getIntegrationId()).providerId(d.getProviderId()).eventType(IntegrationActivityType.METADATA_UPDATED).performedBy(d.getRequestedBy()).userRole("SYSTEM").scope(d.getScope()).details("[COMMUNICATION] " + event + " deliveryId=" + d.getId() + " status=" + d.getStatus()).build()); }
    private DeliveryResponse response(IntegrationDelivery d) { return DeliveryResponse.builder().id(d.getId()).integrationId(d.getIntegrationId()).providerId(d.getProviderId()).channel(d.getChannel()).destination(mask(d.getDestination())).status(d.getStatus()).attemptCount(d.getAttemptCount()).failureSummary(d.getFailureSummary()).acceptedAt(d.getAcceptedAt()).createdAt(d.getCreatedAt()).build(); }
    private String mask(String value) { int at=value.indexOf('@'); return at > 1 ? value.charAt(0) + "***" + value.substring(at) : value; }
}
