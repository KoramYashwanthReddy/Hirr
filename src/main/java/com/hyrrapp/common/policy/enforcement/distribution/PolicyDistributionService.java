package com.hyrrapp.common.policy.enforcement.distribution;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.cache.EnforcementCacheService;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.entity.PolicyConsumerAckEntity;
import com.hyrrapp.common.policy.enforcement.entity.PolicyConsumerEntity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CompatibilityStatus;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ConsumerStatus;
import com.hyrrapp.common.policy.enforcement.repository.PolicyConsumerAckRepository;
import com.hyrrapp.common.policy.enforcement.repository.PolicyConsumerRepository;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService.VerifiedReleaseSnapshot;
import com.hyrrapp.common.processing.entity.ProcessingOutboxEventEntity;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Distributed Policy Release Manager (Part I).
 * Verifies snapshot integrity, evaluator/adapter compatibility, monotonic policy sequences,
 * consumer acknowledgements, expiration, and restart recovery.
 */
@Service
@RequiredArgsConstructor
public class PolicyDistributionService {

    private static final Duration SNAPSHOT_MAX_AGE = Duration.ofMinutes(15);

    private final PersistentPolicyGovernanceService governanceService;
    private final PolicyConsumerRepository consumerRepository;
    private final PolicyConsumerAckRepository ackRepository;
    private final DomainAdapterRegistryService adapterRegistry;
    private final EnforcementCacheService cacheService;
    private final ProcessingOutboxEventRepository outboxEvents;
    private final ObjectMapper objectMapper;

    public record DistributionSummary(
            int totalConsumers,
            int acknowledgedConsumers,
            int pendingConsumers,
            int staleConsumers,
            int incompatibleConsumers,
            int failedConsumers,
            boolean completePropagation
    ) { }

    @PostConstruct
    @Transactional
    public void seedCoreConsumers() {
        List<DomainAdapterEntity> adapters = adapterRegistry.listAdapters();
        for (DomainAdapterEntity adapter : adapters) {
            if (consumerRepository.findByServiceNameAndDomainId(adapter.getOwningService(), adapter.getDomainId()).isEmpty()) {
                consumerRepository.save(PolicyConsumerEntity.builder()
                        .id("consumer:" + adapter.getOwningService() + ":" + adapter.getDomainId())
                        .serviceName(adapter.getOwningService())
                        .domainId(adapter.getDomainId())
                        .evaluatorVersion(PolicyEvaluationEngine.EVALUATOR_VERSION)
                        .adapterId(adapter.getId())
                        .adapterVersion(adapter.getAdapterVersion())
                        .status(ConsumerStatus.PENDING.name())
                        .build());
            }
        }
    }

    @Transactional(readOnly = true)
    public List<PolicyConsumerEntity> listConsumers() {
        return consumerRepository.findAllByOrderByDomainIdAscServiceNameAsc();
    }

    @Transactional(readOnly = true)
    public PolicyConsumerEntity getConsumer(String consumerId) {
        return consumerRepository.findById(consumerId)
                .orElseThrow(() -> PolicyEnforcementException.badRequest(ErrorCode.RESOURCE_NOT_FOUND, "Consumer not found"));
    }

    @Transactional(readOnly = true)
    public List<PolicyConsumerAckEntity> listAcknowledgements(String consumerId) {
        return consumerId == null || consumerId.isBlank()
                ? ackRepository.findTop50ByOrderByAcknowledgedAtDescIdDesc()
                : ackRepository.findByConsumerIdOrderByAcknowledgedAtDescIdDesc(consumerId);
    }

    @Transactional
    public PolicyConsumerEntity acknowledgeRelease(
            String consumerId,
            String releaseId,
            long sequenceNumber,
            String manifestDigest,
            String evaluatorVersion,
            Long tenantId) {
        PolicyConsumerEntity consumer = getConsumer(consumerId);

        if (!Objects.equals(PolicyEvaluationEngine.EVALUATOR_VERSION, evaluatorVersion)) {
            consumer.setStatus(ConsumerStatus.INCOMPATIBLE.name());
            consumer.setUpdatedAt(Instant.now());
            consumerRepository.save(consumer);
            recordAck(consumerId, releaseId, sequenceNumber, manifestDigest, evaluatorVersion, "FAILED", "EVALUATOR_INCOMPATIBLE");
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_RELEASE_INCOMPATIBLE,
                    "Consumer evaluator version " + evaluatorVersion + " is incompatible");
        }

        // Prevent delayed events from restoring superseded sequences (monotonicity).
        if (sequenceNumber < consumer.getAcknowledgedSequence()) {
            recordAck(consumerId, releaseId, sequenceNumber, manifestDigest, evaluatorVersion, "REJECTED", "STALE_SEQUENCE");
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_REVISION_STALE,
                    "Stale policy release sequence rejected (incoming=" + sequenceNumber
                            + ", current=" + consumer.getAcknowledgedSequence() + ")");
        }

        Optional<VerifiedReleaseSnapshot> active = governanceService.resolveActiveSnapshot(tenantId);
        if (active.isEmpty() || !Objects.equals(active.get().releaseId(), releaseId)
                || !Objects.equals(active.get().manifestDigest(), manifestDigest)) {
            consumer.setStatus(ConsumerStatus.FAILED.name());
            consumer.setUpdatedAt(Instant.now());
            consumerRepository.save(consumer);
            recordAck(consumerId, releaseId, sequenceNumber, manifestDigest, evaluatorVersion, "FAILED", "SNAPSHOT_INTEGRITY_MISMATCH");
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_SNAPSHOT_INVALID,
                    "Policy release snapshot does not match authoritative active manifest");
        }

        if (consumer.getAdapterId() != null) {
            DomainAdapterEntity adapter = adapterRegistry.getAdapter(consumer.getAdapterId());
            if (!CompatibilityStatus.COMPATIBLE.name().equals(adapter.getCompatibilityStatus())) {
                consumer.setStatus(ConsumerStatus.INCOMPATIBLE.name());
                consumerRepository.save(consumer);
                recordAck(consumerId, releaseId, sequenceNumber, manifestDigest, evaluatorVersion, "FAILED", "ADAPTER_INCOMPATIBLE");
                throw PolicyEnforcementException.conflict(ErrorCode.DOMAIN_ADAPTER_INCOMPATIBLE,
                        "Adapter is incompatible with release obligations");
            }
            Set<String> adapterObligations = adapterRegistry.getSupportedObligations(adapter);
            boolean obligationsSupported = active.get().definitions().stream()
                    .flatMap(d -> d.obligations() == null ? java.util.stream.Stream.<String>empty() : d.obligations().stream())
                    .allMatch(ob -> adapterObligations.contains(ob.trim().toUpperCase()));
            if (!obligationsSupported) {
                consumer.setStatus(ConsumerStatus.INCOMPATIBLE.name());
                consumerRepository.save(consumer);
                recordAck(consumerId, releaseId, sequenceNumber, manifestDigest, evaluatorVersion, "FAILED", "UNSUPPORTED_OBLIGATION");
                throw PolicyEnforcementException.conflict(ErrorCode.MANDATORY_OBLIGATION_UNSUPPORTED,
                        "Adapter does not support all mandatory obligations in active release");
            }
        }

        Instant now = Instant.now();
        consumer.setExpectedReleaseId(releaseId);
        consumer.setAcknowledgedReleaseId(releaseId);
        consumer.setAcknowledgedSequence(sequenceNumber);
        consumer.setAcknowledgedDigest(manifestDigest);
        consumer.setPolicyRevision(sequenceNumber);
        consumer.setStatus(ConsumerStatus.ACKNOWLEDGED.name());
        consumer.setLastAcknowledgedAt(now);
        consumer.setUpdatedAt(now);
        PolicyConsumerEntity saved = consumerRepository.save(consumer);

        cacheService.cachePolicySnapshot(tenantId, releaseId, manifestDigest, active.get());
        recordAck(consumerId, releaseId, sequenceNumber, manifestDigest, evaluatorVersion, "ACKNOWLEDGED", null);
        emitDistributionOutbox("CONSUMER_RELEASE_ACKNOWLEDGED", consumerId, releaseId, sequenceNumber);
        return saved;
    }

    @Transactional
    public PolicyConsumerEntity reconcileConsumer(String consumerId, Long tenantId) {
        PolicyConsumerEntity consumer = getConsumer(consumerId);
        Optional<VerifiedReleaseSnapshot> active = governanceService.resolveActiveSnapshot(tenantId);
        Instant now = Instant.now();
        consumer.setLastReconciledAt(now);
        if (active.isEmpty()) {
            consumer.setStatus(ConsumerStatus.PENDING.name());
            return consumerRepository.save(consumer);
        }
        VerifiedReleaseSnapshot snap = active.get();
        consumer.setExpectedReleaseId(snap.releaseId());
        if (consumer.getAcknowledgedSequence() < snap.sequenceNumber()
                || !Objects.equals(consumer.getAcknowledgedDigest(), snap.manifestDigest())
                || (consumer.getLastAcknowledgedAt() != null
                && Duration.between(consumer.getLastAcknowledgedAt(), now).compareTo(SNAPSHOT_MAX_AGE) > 0)) {
            consumer.setStatus(ConsumerStatus.STALE.name());
            emitDistributionOutbox("CONSUMER_REVISION_STALE", consumerId, snap.releaseId(), snap.sequenceNumber());
        } else {
            consumer.setStatus(ConsumerStatus.ACKNOWLEDGED.name());
        }
        consumer.setUpdatedAt(now);
        return consumerRepository.save(consumer);
    }

    @Transactional(readOnly = true)
    public DistributionSummary summary() {
        List<PolicyConsumerEntity> all = consumerRepository.findAll();
        int ack = 0, pending = 0, stale = 0, incompatible = 0, failed = 0;
        for (PolicyConsumerEntity c : all) {
            switch (c.getStatus()) {
                case "ACKNOWLEDGED" -> ack++;
                case "STALE" -> stale++;
                case "INCOMPATIBLE" -> incompatible++;
                case "FAILED", "SUSPENDED" -> failed++;
                default -> pending++;
            }
        }
        boolean complete = !all.isEmpty() && ack == all.size() && stale == 0 && incompatible == 0 && failed == 0;
        return new DistributionSummary(all.size(), ack, pending, stale, incompatible, failed, complete);
    }

    public VerifiedReleaseSnapshot requireVerifiedSnapshotForEnforcement(Long tenantId) {
        VerifiedReleaseSnapshot snap = governanceService.resolveActiveSnapshot(tenantId)
                .orElseThrow(() -> PolicyEnforcementException.serviceUnavailable(
                        ErrorCode.POLICY_RELEASE_INCOMPATIBLE,
                        "No active verified policy release available for enforcement"));
        if (!Objects.equals(PolicyEvaluationEngine.EVALUATOR_VERSION, snap.evaluatorVersion())) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_RELEASE_INCOMPATIBLE,
                    "Active policy release evaluator version mismatch");
        }
        if (Duration.between(snap.verifiedAt(), Instant.now()).compareTo(SNAPSHOT_MAX_AGE) > 0) {
            throw PolicyEnforcementException.conflict(ErrorCode.POLICY_REVISION_STALE,
                    "Policy snapshot expired; reload required");
        }
        return snap;
    }

    private void recordAck(String consumerId, String releaseId, long seq, String digest, String evalVer, String status, String reason) {
        ackRepository.save(PolicyConsumerAckEntity.builder()
                .consumerId(consumerId)
                .releaseId(releaseId)
                .sequenceNumber(seq)
                .manifestDigest(digest)
                .evaluatorVersion(evalVer)
                .status(status)
                .failureReason(reason)
                .acknowledgedAt(Instant.now())
                .build());
    }

    private void emitDistributionOutbox(String eventType, String consumerId, String releaseId, long sequence) {
        try {
            outboxEvents.save(ProcessingOutboxEventEntity.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(eventType)
                    .aggregateType("POLICY_CONSUMER")
                    .aggregateId(consumerId)
                    .payloadJson(objectMapper.writeValueAsString(Map.of(
                            "consumerId", consumerId, "releaseId", releaseId, "sequence", sequence)))
                    .status("PENDING")
                    .createdAt(Instant.now())
                    .build());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Distribution outbox serialization error", ex);
        }
    }
}
