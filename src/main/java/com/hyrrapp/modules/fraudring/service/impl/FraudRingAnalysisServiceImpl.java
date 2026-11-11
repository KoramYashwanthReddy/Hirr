package com.hyrrapp.modules.fraudring.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.fraudring.dto.*;
import com.hyrrapp.modules.fraudring.engine.CoordinatedAbusePatternDetector;
import com.hyrrapp.modules.fraudring.engine.RelationshipGraphBuilder;
import com.hyrrapp.modules.fraudring.entity.*;
import com.hyrrapp.modules.fraudring.model.*;
import com.hyrrapp.modules.fraudring.repository.*;
import com.hyrrapp.modules.fraudring.service.FraudRingAnalysisService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FraudRingAnalysisServiceImpl implements FraudRingAnalysisService {

    private final FraudRingAnalysisRunRepository analysisRunRepository;
    private final FraudRingClusterRepository clusterRepository;
    private final FraudRingClusterMemberRepository clusterMemberRepository;
    private final FraudRingRelationshipEvidenceRepository relationshipEvidenceRepository;
    private final FraudRingDetectionRuleRepository detectionRuleRepository;
    private final RelationshipGraphBuilder graphBuilder;
    private final CoordinatedAbusePatternDetector patternDetector;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuditService auditService;
    private final ObjectMapper objectMapper;

    // =========================================================================
    // 1. TRIGGER ANALYSIS
    // =========================================================================

    @Override
    @Transactional
    public FraudRingAnalysisRunDto triggerAnalysis(
            Authentication authentication, Long companyId, TriggerAnalysisRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        long startTime = System.currentTimeMillis();
        int lookbackDays = (request != null && request.getLookbackDays() != null) ? request.getLookbackDays() : 30;
        int maxDepth = (request != null && request.getMaxTraversalDepth() != null) ? request.getMaxTraversalDepth() : 3;
        Long campaignId = (request != null) ? request.getCampaignId() : null;

        String runRef = "FRR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        FraudRingAnalysisRunEntity run = FraudRingAnalysisRunEntity.builder()
                .runReference(runRef)
                .companyId(effectiveCompanyId)
                .triggerType(AnalysisRunTrigger.MANUAL)
                .status(AnalysisRunStatus.STARTED)
                .triggeredByUserId(principal.getId())
                .startedAt(LocalDateTime.now())
                .build();
        run = analysisRunRepository.save(run);

        try {
            // Build Graph
            RelationshipGraph graph = graphBuilder.buildGraph(effectiveCompanyId, campaignId, lookbackDays, maxDepth);

            // Fetch active rules
            List<FraudRingDetectionRuleEntity> activeRules = detectionRuleRepository.findByEnabledTrueOrderByWeightDesc();

            // Run Pattern Detectors
            List<CoordinatedAbusePatternDetector.DetectedClusterResult> detectedClusters =
                    patternDetector.detectPatterns(graph, activeRules);

            // Persist Clusters
            for (CoordinatedAbusePatternDetector.DetectedClusterResult res : detectedClusters) {
                String clusterRef = "FRC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

                String reasonsJson = safeSerialize(res.getDetectionReasons());
                String signalsJson = safeSerialize(res.getSupportingSignals());

                FraudRingClusterEntity cluster = FraudRingClusterEntity.builder()
                        .clusterReference(clusterRef)
                        .companyId(effectiveCompanyId)
                        .analysisRun(run)
                        .clusterName(res.getClusterName())
                        .primaryPattern(res.getPrimaryPattern())
                        .severity(res.getSeverity())
                        .riskScore(res.getRiskScore())
                        .confidenceScore(res.getConfidenceScore())
                        .status(ClusterStatus.DETECTED)
                        .memberCount(res.getMemberNodeIds().size())
                        .evidenceCount(res.getEvidenceEdges().size())
                        .detectionReasonsJson(reasonsJson)
                        .supportingSignalsJson(signalsJson)
                        .suggestedAction(res.getSuggestedAction())
                        .clusterVersion(1)
                        .detectedAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build();

                cluster = clusterRepository.save(cluster);

                // Members
                for (String nodeId : res.getMemberNodeIds()) {
                    GraphNode node = graph.getNode(nodeId);
                    String role = (node != null && node.getEntityType() == EntityType.ACCOUNT) ? "RING_LEADER" : "ASSOCIATE";
                    FraudRingClusterMemberEntity member = FraudRingClusterMemberEntity.builder()
                            .cluster(cluster)
                            .companyId(effectiveCompanyId)
                            .entityType(node != null ? node.getEntityType() : EntityType.ACCOUNT)
                            .entityId(node != null ? node.getEntityId() : nodeId)
                            .displayLabel(node != null ? node.getDisplayLabel() : nodeId)
                            .roleInCluster(role)
                            .addedAt(LocalDateTime.now())
                            .build();
                    clusterMemberRepository.save(member);
                }

                // Evidence
                for (GraphEdge edge : res.getEvidenceEdges()) {
                    FraudRingRelationshipEvidenceEntity evidence = FraudRingRelationshipEvidenceEntity.builder()
                            .cluster(cluster)
                            .companyId(effectiveCompanyId)
                            .sourceEntityId(edge.getSourceId())
                            .targetEntityId(edge.getTargetId())
                            .relationshipType(edge.getRelationshipType())
                            .evidenceStrength(edge.getWeight())
                            .provenanceType("RELATIONSHIP_GRAPH")
                            .provenanceReference(edge.getProvenance())
                            .evidenceMetadataJson(safeSerialize(edge.getMetadata()))
                            .observedAt(edge.getObservationTime())
                            .build();
                    relationshipEvidenceRepository.save(evidence);
                }
            }

            long duration = System.currentTimeMillis() - startTime;
            run.setNodesEvaluated(graph.getNodeCount());
            run.setEdgesEvaluated(graph.getEdgeCount());
            run.setClustersFound(detectedClusters.size());
            run.setDurationMs(duration);
            run.setStatus(AnalysisRunStatus.COMPLETED);
            run.setCompletedAt(LocalDateTime.now());
            run = analysisRunRepository.save(run);

            // Audit
            if (auditService != null) {
                auditService.recordEvent(
                        authentication,
                        ReferralAuditEventType.REFERRAL_RISK_ASSESSED,
                        "FRAUD_RING_ANALYSIS",
                        run.getId(),
                        null,
                        campaignId,
                        effectiveCompanyId,
                        ReferralAuditOutcome.SUCCESS,
                        "Coordinated fraud ring analysis completed. Clusters found: " + detectedClusters.size(),
                        null,
                        Map.of("runReference", runRef, "clustersFound", detectedClusters.size()),
                        "Coordinated abuse analysis triggered by admin",
                        null,
                        "PORTAL",
                        Map.of("durationMs", duration)
                );
            }

            return toRunDto(run);

        } catch (Exception ex) {
            log.error("Failed to execute coordinated fraud ring analysis for company #{}: {}",
                    effectiveCompanyId, ex.getMessage(), ex);
            run.setStatus(AnalysisRunStatus.FAILED);
            run.setErrorMessage(ex.getMessage());
            run.setDurationMs(System.currentTimeMillis() - startTime);
            run.setCompletedAt(LocalDateTime.now());
            analysisRunRepository.save(run);
            throw new RuntimeException("Fraud ring analysis failed: " + ex.getMessage(), ex);
        }
    }

    // =========================================================================
    // 2. QUERY CLUSTERS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<FraudRingClusterDto> getClusters(
            Authentication authentication,
            Long companyId,
            ClusterSeverity severity,
            ClusterStatus status,
            FraudRingPatternCategory pattern,
            Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        return clusterRepository.findWithFilters(effectiveCompanyId, severity, status, pattern, pageable)
                .map(this::toClusterDto);
    }

    @Override
    @Transactional(readOnly = true)
    public FraudRingClusterDetailDto getClusterDetail(
            Authentication authentication, Long companyId, Long clusterId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        FraudRingClusterEntity cluster = clusterRepository.findById(clusterId)
                .filter(c -> Objects.equals(c.getCompanyId(), effectiveCompanyId))
                .orElseThrow(() -> new ResourceNotFoundException("Fraud ring cluster #" + clusterId + " not found for company #" + effectiveCompanyId));

        List<FraudRingMemberDto> memberDtos = clusterMemberRepository.findByClusterId(clusterId).stream()
                .map(this::toMemberDto)
                .collect(Collectors.toList());

        List<FraudRingEvidenceDto> evidenceDtos = relationshipEvidenceRepository.findByClusterId(clusterId).stream()
                .map(this::toEvidenceDto)
                .collect(Collectors.toList());

        // Construct graph nodes and edges for visual rendering
        List<GraphNodeDto> graphNodes = new ArrayList<>();
        for (FraudRingMemberDto m : memberDtos) {
            graphNodes.add(GraphNodeDto.builder()
                    .id(m.getEntityType().name() + ":" + m.getEntityId())
                    .entityType(m.getEntityType())
                    .entityId(m.getEntityId())
                    .displayLabel(m.getDisplayLabel())
                    .metadata(Map.of("role", m.getRoleInCluster()))
                    .build());
        }

        List<GraphEdgeDto> graphEdges = new ArrayList<>();
        for (FraudRingEvidenceDto e : evidenceDtos) {
            graphEdges.add(GraphEdgeDto.builder()
                    .sourceId(e.getSourceEntityId())
                    .targetId(e.getTargetEntityId())
                    .relationshipType(e.getRelationshipType())
                    .weight(e.getEvidenceStrength())
                    .observationTime(e.getObservedAt())
                    .provenance(e.getProvenanceReference())
                    .build());
        }

        return FraudRingClusterDetailDto.builder()
                .id(cluster.getId())
                .clusterReference(cluster.getClusterReference())
                .companyId(cluster.getCompanyId())
                .analysisRunId(cluster.getAnalysisRun() != null ? cluster.getAnalysisRun().getId() : null)
                .clusterName(cluster.getClusterName())
                .primaryPattern(cluster.getPrimaryPattern())
                .severity(cluster.getSeverity())
                .riskScore(cluster.getRiskScore())
                .confidenceScore(cluster.getConfidenceScore())
                .status(cluster.getStatus())
                .memberCount(cluster.getMemberCount())
                .evidenceCount(cluster.getEvidenceCount())
                .detectionReasonsJson(cluster.getDetectionReasonsJson())
                .supportingSignalsJson(cluster.getSupportingSignalsJson())
                .suggestedAction(cluster.getSuggestedAction())
                .clusterVersion(cluster.getClusterVersion())
                .detectedAt(cluster.getDetectedAt())
                .updatedAt(cluster.getUpdatedAt())
                .members(memberDtos)
                .evidence(evidenceDtos)
                .graphNodes(graphNodes)
                .graphEdges(graphEdges)
                .build();
    }

    // =========================================================================
    // 3. UPDATE CLUSTER STATUS
    // =========================================================================

    @Override
    @Transactional
    public FraudRingClusterDto updateClusterStatus(
            Authentication authentication, Long companyId, Long clusterId, UpdateClusterStatusRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        FraudRingClusterEntity cluster = clusterRepository.findById(clusterId)
                .filter(c -> Objects.equals(c.getCompanyId(), effectiveCompanyId))
                .orElseThrow(() -> new ResourceNotFoundException("Fraud ring cluster #" + clusterId + " not found for company #" + effectiveCompanyId));

        ClusterStatus previousStatus = cluster.getStatus();
        cluster.setStatus(request.getStatus());
        cluster.setUpdatedAt(LocalDateTime.now());
        cluster.setClusterVersion(cluster.getClusterVersion() + 1);
        cluster = clusterRepository.save(cluster);

        if (auditService != null) {
            auditService.recordEvent(
                    authentication,
                    ReferralAuditEventType.REFERRAL_RISK_ASSESSED,
                    "FRAUD_RING_CLUSTER",
                    cluster.getId(),
                    null,
                    null,
                    effectiveCompanyId,
                    ReferralAuditOutcome.SUCCESS,
                    "Cluster " + cluster.getClusterReference() + " status transitioned from " + previousStatus + " to " + request.getStatus(),
                    Map.of("status", previousStatus.name()),
                    Map.of("status", request.getStatus().name()),
                    request.getReviewNotes() != null ? request.getReviewNotes() : "Status updated by reviewer",
                    null,
                    "PORTAL",
                    Map.of("clusterReference", cluster.getClusterReference())
            );
        }

        return toClusterDto(cluster);
    }

    // =========================================================================
    // 4. RUNS & METRICS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<FraudRingAnalysisRunDto> getAnalysisRuns(
            Authentication authentication, Long companyId, Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        return analysisRunRepository.findByCompanyIdOrderByStartedAtDesc(effectiveCompanyId, pageable)
                .map(this::toRunDto);
    }

    @Override
    @Transactional(readOnly = true)
    public FraudRingAnalysisRunDto getAnalysisRun(
            Authentication authentication, Long companyId, String runReference) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        FraudRingAnalysisRunEntity run = analysisRunRepository.findByRunReferenceAndCompanyId(runReference, effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Analysis run '" + runReference + "' not found for company #" + effectiveCompanyId));

        return toRunDto(run);
    }

    @Override
    @Transactional(readOnly = true)
    public FraudRingMetricsDto getMetrics(Authentication authentication, Long companyId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_ADMINISTRATION_READ);

        long totalClusters = clusterRepository.countByCompanyId(effectiveCompanyId);
        long highSeverity = clusterRepository.countByCompanyIdAndSeverityIn(effectiveCompanyId, List.of(ClusterSeverity.HIGH));
        long criticalSeverity = clusterRepository.countByCompanyIdAndSeverityIn(effectiveCompanyId, List.of(ClusterSeverity.CRITICAL));
        long underInvestigation = clusterRepository.countByCompanyIdAndStatus(effectiveCompanyId, ClusterStatus.UNDER_INVESTIGATION);
        long confirmedViolations = clusterRepository.countByCompanyIdAndStatus(effectiveCompanyId, ClusterStatus.CONFIRMED_VIOLATION);
        long dismissed = clusterRepository.countByCompanyIdAndStatus(effectiveCompanyId, ClusterStatus.DISMISSED);
        long totalRuns = analysisRunRepository.countByCompanyId(effectiveCompanyId);

        Map<String, Long> patternDist = new HashMap<>();
        Map<String, Long> severityDist = new HashMap<>();

        for (FraudRingClusterEntity c : clusterRepository.findByCompanyIdAndStatus(effectiveCompanyId, ClusterStatus.DETECTED)) {
            patternDist.merge(c.getPrimaryPattern().name(), 1L, Long::sum);
            severityDist.merge(c.getSeverity().name(), 1L, Long::sum);
        }

        return FraudRingMetricsDto.builder()
                .totalClusters(totalClusters)
                .highSeverityClusters(highSeverity)
                .criticalSeverityClusters(criticalSeverity)
                .underInvestigationCount(underInvestigation)
                .confirmedViolationsCount(confirmedViolations)
                .dismissedCount(dismissed)
                .totalAnalysisRuns(totalRuns)
                .patternDistribution(patternDist)
                .severityDistribution(severityDist)
                .build();
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private Long resolveAuthorizedCompanyId(
            Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null && !isPlatformAdmin) {
            TenantContextDescriptor tenantContext = tenantIsolationService.resolveTrustedTenantContext(authentication, null);
            if (tenantContext != null) {
                effectiveCompanyId = tenantContext.getTenantId();
            }
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException("Target companyId is required for platform administrators.");
            }
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001", ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(), "No active company tenant context found");
        }

        if (!isPlatformAdmin) {
            if (tenantIsolationService != null) {
                tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            }
            if (permission != null && authorizationService != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001", ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId);
            }
        }

        return effectiveCompanyId;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated user principal required");
        }
        return principal;
    }

    private String safeSerialize(Object obj) {
        if (obj == null) return "{}";
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private FraudRingClusterDto toClusterDto(FraudRingClusterEntity entity) {
        return FraudRingClusterDto.builder()
                .id(entity.getId())
                .clusterReference(entity.getClusterReference())
                .companyId(entity.getCompanyId())
                .analysisRunId(entity.getAnalysisRun() != null ? entity.getAnalysisRun().getId() : null)
                .clusterName(entity.getClusterName())
                .primaryPattern(entity.getPrimaryPattern())
                .severity(entity.getSeverity())
                .riskScore(entity.getRiskScore())
                .confidenceScore(entity.getConfidenceScore())
                .status(entity.getStatus())
                .memberCount(entity.getMemberCount())
                .evidenceCount(entity.getEvidenceCount())
                .detectionReasonsJson(entity.getDetectionReasonsJson())
                .supportingSignalsJson(entity.getSupportingSignalsJson())
                .suggestedAction(entity.getSuggestedAction())
                .clusterVersion(entity.getClusterVersion())
                .detectedAt(entity.getDetectedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private FraudRingMemberDto toMemberDto(FraudRingClusterMemberEntity entity) {
        return FraudRingMemberDto.builder()
                .id(entity.getId())
                .clusterId(entity.getCluster() != null ? entity.getCluster().getId() : null)
                .entityType(entity.getEntityType())
                .entityId(entity.getEntityId())
                .displayLabel(entity.getDisplayLabel())
                .roleInCluster(entity.getRoleInCluster())
                .metadataJson(entity.getMetadataJson())
                .addedAt(entity.getAddedAt())
                .build();
    }

    private FraudRingEvidenceDto toEvidenceDto(FraudRingRelationshipEvidenceEntity entity) {
        return FraudRingEvidenceDto.builder()
                .id(entity.getId())
                .clusterId(entity.getCluster() != null ? entity.getCluster().getId() : null)
                .sourceEntityId(entity.getSourceEntityId())
                .targetEntityId(entity.getTargetEntityId())
                .relationshipType(entity.getRelationshipType())
                .evidenceStrength(entity.getEvidenceStrength())
                .provenanceType(entity.getProvenanceType())
                .provenanceReference(entity.getProvenanceReference())
                .evidenceMetadataJson(entity.getEvidenceMetadataJson())
                .observedAt(entity.getObservedAt())
                .build();
    }

    private FraudRingAnalysisRunDto toRunDto(FraudRingAnalysisRunEntity entity) {
        return FraudRingAnalysisRunDto.builder()
                .id(entity.getId())
                .runReference(entity.getRunReference())
                .companyId(entity.getCompanyId())
                .triggerType(entity.getTriggerType())
                .status(entity.getStatus())
                .nodesEvaluated(entity.getNodesEvaluated())
                .edgesEvaluated(entity.getEdgesEvaluated())
                .clustersFound(entity.getClustersFound())
                .durationMs(entity.getDurationMs())
                .errorMessage(entity.getErrorMessage())
                .triggeredByUserId(entity.getTriggeredByUserId())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }
}
