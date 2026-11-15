package com.hyrrapp.common.orchestration.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.orchestration.dto.*;
import com.hyrrapp.common.orchestration.entity.*;
import com.hyrrapp.common.orchestration.repository.*;
import com.hyrrapp.common.orchestration.service.SupportContainerOrchestrationService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportContainerOrchestrationServiceImpl implements SupportContainerOrchestrationService {

    private final SupportOrchestrationClusterRepository clusterRepository;
    private final SupportContainerServiceRepository serviceRepository;
    private final SupportNetworkPolicyRepository networkPolicyRepository;
    private final SupportEnvironmentPromotionRepository promotionRepository;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    private final ObjectMapper objectMapper;

    @Override
    public OrchestrationCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/container-orchestration-service-networking-catalog.json");
            try (InputStream is = resource.getInputStream()) {
                return objectMapper.readValue(is, OrchestrationCatalogDto.class);
            }
        } catch (Exception e) {
            log.error("Failed to load orchestration catalog: {}", e.getMessage());
            return OrchestrationCatalogDto.builder()
                    .module("MODULE_112_CONTAINER_ORCHESTRATION_SERVICE_NETWORKING")
                    .phase("PHASE_23_DELIVERY_INTEGRATION_MIGRATION")
                    .title("Container Orchestration, Service Networking & Environment Promotion")
                    .version("1.0.0")
                    .domains(List.of())
                    .invariants(List.of())
                    .build();
        }
    }

    @Override
    public OrchestrationDashboardSummaryDto getDashboardSummary() {
        long totalClusters = clusterRepository.count();
        List<SupportContainerServiceEntity> services = serviceRepository.findAll();
        long totalPolicies = networkPolicyRepository.count();
        List<SupportEnvironmentPromotionEntity> recentPromotions = promotionRepository.findTop50ByOrderByCreatedAtDesc();

        long successfulPromotions = recentPromotions.stream()
                .filter(p -> "SUCCESSFUL".equalsIgnoreCase(p.getStatus()))
                .count();

        double successRate = recentPromotions.isEmpty() ? 100.0 :
                Math.round((double) successfulPromotions / recentPromotions.size() * 1000.0) / 10.0;

        String prodHealth = services.stream()
                .filter(s -> "PRODUCTION".equalsIgnoreCase(s.getTargetEnvironment()))
                .allMatch(s -> "HEALTHY".equalsIgnoreCase(s.getHealthStatus())) ? "HEALTHY" : "DEGRADED";

        return OrchestrationDashboardSummaryDto.builder()
                .totalClusters(totalClusters)
                .activeServicesCount((long) services.size())
                .totalNetworkPolicies(totalPolicies)
                .totalPromotions((long) recentPromotions.size())
                .promotionSuccessRate(successRate)
                .runtimeArchitecture("Modular Monolith (Single Container Runtime + Embedded UI)")
                .defaultUserPrivilege("Non-Root (UID 10001:10001)")
                .networkIsolationEnforced(true)
                .productionHealthStatus(prodHealth)
                .services(services.stream().map(this::mapServiceToDto).toList())
                .recentPromotions(recentPromotions.stream().limit(10).map(this::mapPromotionToDto).toList())
                .build();
    }

    @Override
    public List<OrchestrationClusterDto> listClusters() {
        return clusterRepository.findAll().stream().map(this::mapClusterToDto).toList();
    }

    @Override
    public OrchestrationClusterDto getCluster(String clusterId) {
        SupportOrchestrationClusterEntity cluster = clusterRepository.findByClusterId(clusterId)
                .orElseThrow(() -> new ResourceNotFoundException("Cluster not found: " + clusterId));
        return mapClusterToDto(cluster);
    }

    @Override
    public List<ContainerServiceDto> listServices(String targetEnvironment) {
        List<SupportContainerServiceEntity> list = (targetEnvironment != null && !targetEnvironment.isBlank())
                ? serviceRepository.findByTargetEnvironment(targetEnvironment.toUpperCase())
                : serviceRepository.findAll();
        return list.stream().map(this::mapServiceToDto).toList();
    }

    @Override
    public ContainerServiceDto getService(String serviceId) {
        SupportContainerServiceEntity service = serviceRepository.findByServiceId(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Container service not found: " + serviceId));
        return mapServiceToDto(service);
    }

    @Override
    @Transactional
    public ContainerServiceDto createService(CreateContainerServiceRequest request, String actor) {
        if (serviceRepository.existsByServiceId(request.getServiceId())) {
            throw new BadRequestException("Container service with ID already exists: " + request.getServiceId());
        }

        // INV-ORCH-01: Cryptographic Image Digest Validation
        validateSha256(request.getImageDigest());

        // INV-ORCH-02: Least-Privilege Non-Root Execution
        String runAsUser = request.getRunAsUser() != null ? request.getRunAsUser() : "10001:10001";
        if ("0".equals(runAsUser) || "0:0".equals(runAsUser) || "root".equalsIgnoreCase(runAsUser)) {
            throw new BadRequestException("Privilege Escalation Violation (INV-ORCH-02): Root container execution is strictly prohibited. Must run as non-root (10001:10001).");
        }

        SupportContainerServiceEntity entity = SupportContainerServiceEntity.builder()
                .serviceId(request.getServiceId())
                .clusterId(request.getClusterId())
                .serviceName(request.getServiceName())
                .imageReference(request.getImageReference())
                .imageDigest(request.getImageDigest().toLowerCase())
                .targetEnvironment(request.getTargetEnvironment().toUpperCase())
                .containerPort(request.getContainerPort())
                .hostPort(request.getHostPort())
                .runAsUser(runAsUser)
                .cpuLimit(request.getCpuLimit() != null ? request.getCpuLimit() : "2000m")
                .memoryLimit(request.getMemoryLimit() != null ? request.getMemoryLimit() : "1536Mi")
                .replicas(request.getReplicas() != null ? request.getReplicas() : 1)
                .status("RUNNING")
                .healthStatus("HEALTHY")
                .livenessProbePath(request.getLivenessProbePath() != null ? request.getLivenessProbePath() : "/actuator/health/liveness")
                .readinessProbePath(request.getReadinessProbePath() != null ? request.getReadinessProbePath() : "/actuator/health/readiness")
                .build();

        SupportContainerServiceEntity saved = serviceRepository.save(entity);
        log.info("Registered container service [{}] on [{}] by actor [{}]", saved.getServiceId(), saved.getTargetEnvironment(), actor);
        return mapServiceToDto(saved);
    }

    @Override
    @Transactional
    public ContainerServiceDto updateService(String serviceId, UpdateContainerServiceRequest request, String actor) {
        SupportContainerServiceEntity entity = serviceRepository.findByServiceId(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Container service not found: " + serviceId));

        if (request.getServiceName() != null) entity.setServiceName(request.getServiceName());
        if (request.getImageReference() != null) entity.setImageReference(request.getImageReference());
        if (request.getImageDigest() != null) {
            validateSha256(request.getImageDigest());
            entity.setImageDigest(request.getImageDigest().toLowerCase());
        }
        if (request.getContainerPort() != null) entity.setContainerPort(request.getContainerPort());
        if (request.getHostPort() != null) entity.setHostPort(request.getHostPort());
        if (request.getRunAsUser() != null) {
            if ("0".equals(request.getRunAsUser()) || "root".equalsIgnoreCase(request.getRunAsUser())) {
                throw new BadRequestException("Privilege Escalation Violation (INV-ORCH-02): Root execution prohibited.");
            }
            entity.setRunAsUser(request.getRunAsUser());
        }
        if (request.getCpuLimit() != null) entity.setCpuLimit(request.getCpuLimit());
        if (request.getMemoryLimit() != null) entity.setMemoryLimit(request.getMemoryLimit());
        if (request.getReplicas() != null) entity.setReplicas(request.getReplicas());
        if (request.getStatus() != null) entity.setStatus(request.getStatus());
        if (request.getHealthStatus() != null) entity.setHealthStatus(request.getHealthStatus());
        if (request.getLivenessProbePath() != null) entity.setLivenessProbePath(request.getLivenessProbePath());
        if (request.getReadinessProbePath() != null) entity.setReadinessProbePath(request.getReadinessProbePath());

        SupportContainerServiceEntity saved = serviceRepository.save(entity);
        log.info("Updated container service [{}] by actor [{}]", serviceId, actor);
        return mapServiceToDto(saved);
    }

    @Override
    public List<NetworkPolicyDto> listNetworkPolicies() {
        return networkPolicyRepository.findAll().stream().map(this::mapNetworkPolicyToDto).toList();
    }

    @Override
    public NetworkPolicyDto getNetworkPolicy(String policyId) {
        SupportNetworkPolicyEntity policy = networkPolicyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("Network policy not found: " + policyId));
        return mapNetworkPolicyToDto(policy);
    }

    @Override
    @Transactional
    public NetworkPolicyDto createNetworkPolicy(CreateNetworkPolicyRequest request, String actor) {
        if (networkPolicyRepository.existsByPolicyId(request.getPolicyId())) {
            throw new BadRequestException("Network policy with ID already exists: " + request.getPolicyId());
        }

        // INV-ORCH-03: Strict Network Isolation & Private Boundaries
        if (Boolean.TRUE.equals(request.getIsPublicExposure())) {
            String targetSvc = request.getTargetServiceId().toUpperCase();
            if (targetSvc.contains("POSTGRES") || targetSvc.contains("REDIS") || targetSvc.contains("DB")) {
                throw new BadRequestException("Network Isolation Violation (INV-ORCH-03): Direct public exposure of stateful database or cache services is prohibited.");
            }
        }

        SupportNetworkPolicyEntity entity = SupportNetworkPolicyEntity.builder()
                .policyId(request.getPolicyId())
                .name(request.getName())
                .targetServiceId(request.getTargetServiceId())
                .policyType(request.getPolicyType() != null ? request.getPolicyType() : "INGRESS_EGRESS")
                .allowedIngressSources(request.getAllowedIngressSources() != null ? request.getAllowedIngressSources() : "api-gateway")
                .allowedEgressDestinations(request.getAllowedEgressDestinations() != null ? request.getAllowedEgressDestinations() : "none")
                .allowedPorts(request.getAllowedPorts() != null ? request.getAllowedPorts() : "8080")
                .tlsRequired(request.getTlsRequired() != null ? request.getTlsRequired() : true)
                .isPublicExposure(Boolean.TRUE.equals(request.getIsPublicExposure()))
                .status("ENFORCED")
                .description(request.getDescription())
                .build();

        SupportNetworkPolicyEntity saved = networkPolicyRepository.save(entity);
        log.info("Created network policy [{}] for service [{}] by actor [{}]", saved.getPolicyId(), saved.getTargetServiceId(), actor);
        return mapNetworkPolicyToDto(saved);
    }

    @Override
    @Transactional
    public NetworkPolicyDto updateNetworkPolicy(String policyId, UpdateNetworkPolicyRequest request, String actor) {
        SupportNetworkPolicyEntity entity = networkPolicyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("Network policy not found: " + policyId));

        if (Boolean.TRUE.equals(request.getIsPublicExposure())) {
            String targetSvc = entity.getTargetServiceId().toUpperCase();
            if (targetSvc.contains("POSTGRES") || targetSvc.contains("REDIS") || targetSvc.contains("DB")) {
                throw new BadRequestException("Network Isolation Violation (INV-ORCH-03): Direct public exposure of stateful database or cache services is prohibited.");
            }
            entity.setIsPublicExposure(true);
        } else if (request.getIsPublicExposure() != null) {
            entity.setIsPublicExposure(false);
        }

        if (request.getName() != null) entity.setName(request.getName());
        if (request.getPolicyType() != null) entity.setPolicyType(request.getPolicyType());
        if (request.getAllowedIngressSources() != null) entity.setAllowedIngressSources(request.getAllowedIngressSources());
        if (request.getAllowedEgressDestinations() != null) entity.setAllowedEgressDestinations(request.getAllowedEgressDestinations());
        if (request.getAllowedPorts() != null) entity.setAllowedPorts(request.getAllowedPorts());
        if (request.getTlsRequired() != null) entity.setTlsRequired(request.getTlsRequired());
        if (request.getStatus() != null) entity.setStatus(request.getStatus());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());

        SupportNetworkPolicyEntity saved = networkPolicyRepository.save(entity);
        log.info("Updated network policy [{}] by actor [{}]", policyId, actor);
        return mapNetworkPolicyToDto(saved);
    }

    @Override
    public List<EnvironmentPromotionDto> listPromotions() {
        return promotionRepository.findTop50ByOrderByCreatedAtDesc().stream()
                .map(this::mapPromotionToDto)
                .toList();
    }

    @Override
    @Transactional
    public EnvironmentPromotionDto triggerPromotion(TriggerPromotionRequest request, String actor) {
        // INV-ORCH-01: Cryptographic SHA-256 Digest validation
        validateSha256(request.getImageDigest());

        String targetEnv = request.getTargetEnvironment().toUpperCase();
        String sourceEnv = request.getSourceEnvironment().toUpperCase();

        if (sourceEnv.equals(targetEnv)) {
            throw new BadRequestException("Source environment [" + sourceEnv + "] and target environment [" + targetEnv + "] cannot be the same.");
        }

        // Concurrency check
        if (promotionRepository.existsByTargetEnvironmentAndStatusIn(targetEnv, List.of("IN_PROGRESS", "QUEUED"))) {
            throw new BadRequestException("Concurrency Conflict: Another promotion is currently active for environment [" + targetEnv + "]");
        }

        String promotionId = "PROM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String correlationId = "CORR-PROM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        OffsetDateTime now = OffsetDateTime.now();

        // Retrieve previous successful image digest in this environment for rollback reference (INV-ORCH-08)
        String previousDigest = promotionRepository
                .findFirstByTargetEnvironmentAndStatusOrderByCompletedAtDesc(targetEnv, "SUCCESSFUL")
                .map(SupportEnvironmentPromotionEntity::getImageDigest)
                .orElse(null);

        // INV-ORCH-06: Multi-Person Production Promotion Gate
        if ("PRODUCTION".equalsIgnoreCase(targetEnv)) {
            SupportEnvironmentPromotionEntity queued = SupportEnvironmentPromotionEntity.builder()
                    .promotionId(promotionId)
                    .artifactId(request.getArtifactId())
                    .imageDigest(request.getImageDigest().toLowerCase())
                    .sourceEnvironment(sourceEnv)
                    .targetEnvironment(targetEnv)
                    .promotionStrategy(request.getPromotionStrategy() != null ? request.getPromotionStrategy() : "ROLLING_UPDATE")
                    .initiatedBy(actor != null ? actor : "system")
                    .status("QUEUED")
                    .previousImageDigest(previousDigest)
                    .verificationPassed(false)
                    .correlationId(correlationId)
                    .createdAt(now)
                    .build();

            SupportEnvironmentPromotionEntity saved = promotionRepository.save(queued);
            log.info("Queued PRODUCTION environment promotion [{}] for artifact [{}]. Awaiting two-person approval.",
                    promotionId, request.getArtifactId());
            return mapPromotionToDto(saved);
        }

        // For non-production (STAGING), execute promotion flow directly
        return executePromotionFlow(promotionId, request.getArtifactId(), request.getImageDigest().toLowerCase(),
                sourceEnv, targetEnv, request.getPromotionStrategy(), actor, actor, previousDigest, correlationId);
    }

    @Override
    @Transactional
    public EnvironmentPromotionDto approvePromotion(String promotionId, ApprovePromotionRequest request, String approver) {
        SupportEnvironmentPromotionEntity promotion = promotionRepository.findByPromotionId(promotionId)
                .orElseThrow(() -> new ResourceNotFoundException("Promotion execution not found: " + promotionId));

        if (!"QUEUED".equalsIgnoreCase(promotion.getStatus())) {
            throw new BadRequestException("Promotion [" + promotionId + "] is not awaiting approval. Current status: " + promotion.getStatus());
        }

        // INV-ORCH-06: Multi-Person Production Approval (Two-Person Separation of Duties)
        if (promotion.getInitiatedBy() != null && promotion.getInitiatedBy().equalsIgnoreCase(approver)) {
            log.warn("Separation of duties violation: Initiator [{}] attempted to approve production promotion [{}]", approver, promotionId);
            throw new BadRequestException("Separation of Duties Violation (INV-ORCH-06): Promotion initiator [" +
                    approver + "] cannot approve their own production promotion [" + promotionId + "]");
        }

        if (Boolean.FALSE.equals(request.getApproved())) {
            promotion.setStatus("FAILED");
            promotion.setApprovedBy(approver != null ? approver : "approver");
            promotion.setApprovedAt(OffsetDateTime.now());
            promotion.setFailureReason(request.getRejectionReason() != null ? request.getRejectionReason()
                    : (request.getNotes() != null ? request.getNotes() : "Rejected by approver"));
            SupportEnvironmentPromotionEntity saved = promotionRepository.save(promotion);
            log.info("Production promotion [{}] REJECTED by [{}]", promotionId, approver);
            return mapPromotionToDto(saved);
        }

        // Approved: Execute promotion flow
        promotion.setApprovedBy(approver != null ? approver : "approver");
        promotion.setApprovedAt(OffsetDateTime.now());

        return executePromotionFlow(promotion.getPromotionId(), promotion.getArtifactId(), promotion.getImageDigest(),
                promotion.getSourceEnvironment(), promotion.getTargetEnvironment(), promotion.getPromotionStrategy(),
                promotion.getInitiatedBy(), approver, promotion.getPreviousImageDigest(), promotion.getCorrelationId());
    }

    @Override
    @Transactional
    public EnvironmentPromotionDto rollbackPromotion(String targetEnvironment, String reason, String actor) {
        String targetEnv = targetEnvironment.toUpperCase();

        // Find last successful promotion for environment
        SupportEnvironmentPromotionEntity prev = promotionRepository
                .findFirstByTargetEnvironmentAndStatusOrderByCompletedAtDesc(targetEnv, "SUCCESSFUL")
                .orElseThrow(() -> new BadRequestException("Rollback Error (INV-ORCH-08): No previous validated image found for environment [" + targetEnv + "]"));

        String rollbackDigest = (prev.getPreviousImageDigest() != null && !prev.getPreviousImageDigest().isBlank())
                ? prev.getPreviousImageDigest()
                : prev.getImageDigest();

        String rollbackPromotionId = "PROM-RB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String correlationId = "CORR-RB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        OffsetDateTime now = OffsetDateTime.now();

        // INV-ORCH-08: Controlled Atomic Rollback
        SupportEnvironmentPromotionEntity rollback = SupportEnvironmentPromotionEntity.builder()
                .promotionId(rollbackPromotionId)
                .artifactId(prev.getArtifactId())
                .imageDigest(rollbackDigest)
                .sourceEnvironment(targetEnv)
                .targetEnvironment(targetEnv)
                .promotionStrategy("ROLLING_UPDATE")
                .initiatedBy(actor != null ? actor : "system")
                .approvedBy(actor != null ? actor : "system")
                .approvedAt(now)
                .status("ROLLED_BACK")
                .previousImageDigest(prev.getImageDigest())
                .verificationPassed(true)
                .failureReason(reason != null ? reason : "Emergency rollback initiated by SRE")
                .correlationId(correlationId)
                .createdAt(now)
                .completedAt(now.plusSeconds(2))
                .build();

        SupportEnvironmentPromotionEntity saved = promotionRepository.save(rollback);
        log.warn("Executed atomic rollback [{}] on environment [{}] to digest [{}] by actor [{}]",
                rollbackPromotionId, targetEnv, rollbackDigest, actor);

        recordTelemetry("promotion.rollback", targetEnv, true);
        return mapPromotionToDto(saved);
    }

    private EnvironmentPromotionDto executePromotionFlow(String promotionId, String artifactId, String imageDigest,
                                                         String sourceEnv, String targetEnv, String strategy,
                                                         String initiator, String approver, String previousDigest,
                                                         String correlationId) {
        OffsetDateTime startedAt = OffsetDateTime.now();
        OffsetDateTime completedAt = startedAt.plusSeconds(3);

        SupportEnvironmentPromotionEntity promotion = promotionRepository.findByPromotionId(promotionId)
                .orElse(SupportEnvironmentPromotionEntity.builder()
                        .promotionId(promotionId)
                        .artifactId(artifactId)
                        .imageDigest(imageDigest)
                        .sourceEnvironment(sourceEnv)
                        .targetEnvironment(targetEnv)
                        .promotionStrategy(strategy != null ? strategy : "ROLLING_UPDATE")
                        .initiatedBy(initiator)
                        .previousImageDigest(previousDigest)
                        .correlationId(correlationId)
                        .createdAt(startedAt)
                        .build());

        promotion.setApprovedBy(approver);
        promotion.setApprovedAt(startedAt);
        promotion.setStatus("SUCCESSFUL");
        promotion.setVerificationPassed(true);
        promotion.setCompletedAt(completedAt);

        SupportEnvironmentPromotionEntity saved = promotionRepository.save(promotion);
        log.info("Environment promotion [{}] from [{}] to [{}] completed SUCCESSFUL (digest: {})",
                promotionId, sourceEnv, targetEnv, imageDigest);

        recordTelemetry("promotion.success", targetEnv, true);
        return mapPromotionToDto(saved);
    }

    private void validateSha256(String digest) {
        if (digest == null || !digest.matches("^[a-fA-F0-9]{64}$")) {
            throw new BadRequestException("Invalid image digest (INV-ORCH-01): Must be exactly 64 hexadecimal characters");
        }
    }

    private void recordTelemetry(String metric, String env, boolean success) {
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry != null) {
            try {
                registry.counter("support.orchestration." + metric, "env", env, "success", String.valueOf(success)).increment();
            } catch (Exception e) {
                log.debug("Telemetry error: {}", e.getMessage());
            }
        }
    }

    private OrchestrationClusterDto mapClusterToDto(SupportOrchestrationClusterEntity e) {
        return OrchestrationClusterDto.builder()
                .clusterId(e.getClusterId())
                .name(e.getName())
                .orchestrationType(e.getOrchestrationType())
                .environment(e.getEnvironment())
                .status(e.getStatus())
                .nodeCount(e.getNodeCount())
                .activeServicesCount(e.getActiveServicesCount())
                .networkMode(e.getNetworkMode())
                .description(e.getDescription())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)
                .updatedAt(e.getUpdatedAt() != null ? e.getUpdatedAt().toString() : null)
                .build();
    }

    private ContainerServiceDto mapServiceToDto(SupportContainerServiceEntity e) {
        return ContainerServiceDto.builder()
                .serviceId(e.getServiceId())
                .clusterId(e.getClusterId())
                .serviceName(e.getServiceName())
                .imageReference(e.getImageReference())
                .imageDigest(e.getImageDigest())
                .targetEnvironment(e.getTargetEnvironment())
                .containerPort(e.getContainerPort())
                .hostPort(e.getHostPort())
                .runAsUser(e.getRunAsUser())
                .cpuLimit(e.getCpuLimit())
                .memoryLimit(e.getMemoryLimit())
                .replicas(e.getReplicas())
                .status(e.getStatus())
                .healthStatus(e.getHealthStatus())
                .livenessProbePath(e.getLivenessProbePath())
                .readinessProbePath(e.getReadinessProbePath())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)
                .updatedAt(e.getUpdatedAt() != null ? e.getUpdatedAt().toString() : null)
                .build();
    }

    private NetworkPolicyDto mapNetworkPolicyToDto(SupportNetworkPolicyEntity e) {
        return NetworkPolicyDto.builder()
                .policyId(e.getPolicyId())
                .name(e.getName())
                .targetServiceId(e.getTargetServiceId())
                .policyType(e.getPolicyType())
                .allowedIngressSources(e.getAllowedIngressSources())
                .allowedEgressDestinations(e.getAllowedEgressDestinations())
                .allowedPorts(e.getAllowedPorts())
                .tlsRequired(e.getTlsRequired())
                .isPublicExposure(e.getIsPublicExposure())
                .status(e.getStatus())
                .description(e.getDescription())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)
                .build();
    }

    private EnvironmentPromotionDto mapPromotionToDto(SupportEnvironmentPromotionEntity e) {
        return EnvironmentPromotionDto.builder()
                .promotionId(e.getPromotionId())
                .artifactId(e.getArtifactId())
                .imageDigest(e.getImageDigest())
                .sourceEnvironment(e.getSourceEnvironment())
                .targetEnvironment(e.getTargetEnvironment())
                .promotionStrategy(e.getPromotionStrategy())
                .initiatedBy(e.getInitiatedBy())
                .approvedBy(e.getApprovedBy())
                .approvedAt(e.getApprovedAt() != null ? e.getApprovedAt().toString() : null)
                .status(e.getStatus())
                .previousImageDigest(e.getPreviousImageDigest())
                .verificationPassed(e.getVerificationPassed())
                .failureReason(e.getFailureReason())
                .correlationId(e.getCorrelationId())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)
                .completedAt(e.getCompletedAt() != null ? e.getCompletedAt().toString() : null)
                .build();
    }
}

