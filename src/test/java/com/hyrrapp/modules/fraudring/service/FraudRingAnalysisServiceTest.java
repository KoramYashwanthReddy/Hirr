package com.hyrrapp.modules.fraudring.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.fraudring.dto.*;
import com.hyrrapp.modules.fraudring.engine.CoordinatedAbusePatternDetector;
import com.hyrrapp.modules.fraudring.engine.RelationshipGraphBuilder;
import com.hyrrapp.modules.fraudring.entity.*;
import com.hyrrapp.modules.fraudring.model.*;
import com.hyrrapp.modules.fraudring.repository.*;
import com.hyrrapp.modules.fraudring.service.impl.FraudRingAnalysisServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 25: Fraud Ring Analysis Service Tests")
class FraudRingAnalysisServiceTest {

    @Mock
    private FraudRingAnalysisRunRepository analysisRunRepository;
    @Mock
    private FraudRingClusterRepository clusterRepository;
    @Mock
    private FraudRingClusterMemberRepository clusterMemberRepository;
    @Mock
    private FraudRingRelationshipEvidenceRepository relationshipEvidenceRepository;
    @Mock
    private FraudRingDetectionRuleRepository detectionRuleRepository;
    @Mock
    private RelationshipGraphBuilder graphBuilder;
    @Mock
    private CoordinatedAbusePatternDetector patternDetector;
    @Mock
    private ReferralAuthorizationService authorizationService;
    @Mock
    private ReferralTenantIsolationService tenantIsolationService;
    @Mock
    private ReferralAuditService auditService;
    @Mock
    private Authentication authentication;

    private ObjectMapper objectMapper = new ObjectMapper();

    private FraudRingAnalysisServiceImpl analysisService;

    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        analysisService = new FraudRingAnalysisServiceImpl(
                analysisRunRepository,
                clusterRepository,
                clusterMemberRepository,
                relationshipEvidenceRepository,
                detectionRuleRepository,
                graphBuilder,
                patternDetector,
                authorizationService,
                tenantIsolationService,
                auditService,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@test.com")
                .role(Role.COMPANY_ADMIN)
                .build();
    }

    @Test
    @DisplayName("Trigger analysis executes graph builder, runs detectors, and persists run & clusters")
    void testTriggerAnalysisSuccessful() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(10L)))
                .thenReturn(true);

        when(analysisRunRepository.save(any(FraudRingAnalysisRunEntity.class))).thenAnswer(i -> {
            FraudRingAnalysisRunEntity e = i.getArgument(0);
            e.setId(100L);
            return e;
        });

        RelationshipGraph graph = new RelationshipGraph(10L);
        graph.addNode(GraphNode.builder().id("ACCOUNT:1").entityType(EntityType.ACCOUNT).entityId("1").displayLabel("User 1").build());
        graph.addNode(GraphNode.builder().id("ACCOUNT:2").entityType(EntityType.ACCOUNT).entityId("2").displayLabel("User 2").build());
        when(graphBuilder.buildGraph(eq(10L), isNull(), eq(30), eq(3))).thenReturn(graph);

        when(detectionRuleRepository.findByEnabledTrueOrderByWeightDesc()).thenReturn(Collections.emptyList());

        var detected = CoordinatedAbusePatternDetector.DetectedClusterResult.builder()
                .clusterName("Test Reciprocal Ring")
                .primaryPattern(FraudRingPatternCategory.RECIPROCAL_REFERRAL_LOOPS)
                .severity(ClusterSeverity.HIGH)
                .riskScore(75)
                .confidenceScore(0.90)
                .memberNodeIds(List.of("ACCOUNT:1", "ACCOUNT:2"))
                .evidenceEdges(Collections.emptyList())
                .detectionReasons(List.of("Direct reciprocal link"))
                .suggestedAction("Review referrals")
                .build();

        when(patternDetector.detectPatterns(eq(graph), anyList())).thenReturn(List.of(detected));

        when(clusterRepository.save(any(FraudRingClusterEntity.class))).thenAnswer(i -> {
            FraudRingClusterEntity c = i.getArgument(0);
            c.setId(500L);
            return c;
        });

        TriggerAnalysisRequest req = TriggerAnalysisRequest.builder().lookbackDays(30).maxTraversalDepth(3).build();
        FraudRingAnalysisRunDto result = analysisService.triggerAnalysis(authentication, 10L, req);

        assertNotNull(result);
        assertEquals(AnalysisRunStatus.COMPLETED, result.getStatus());
        assertEquals(1, result.getClustersFound());
        assertEquals(2, result.getNodesEvaluated());
        verify(clusterRepository, times(1)).save(any(FraudRingClusterEntity.class));
        verify(clusterMemberRepository, times(2)).save(any(FraudRingClusterMemberEntity.class));
    }

    @Test
    @DisplayName("Query clusters returns page of filtered cluster summaries")
    void testGetClustersWithFilters() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_ADMINISTRATION_READ), eq(10L)))
                .thenReturn(true);

        FraudRingClusterEntity entity = FraudRingClusterEntity.builder()
                .id(1L)
                .clusterReference("FRC-TEST1234")
                .companyId(10L)
                .clusterName("Reciprocal Loop Cluster")
                .primaryPattern(FraudRingPatternCategory.RECIPROCAL_REFERRAL_LOOPS)
                .severity(ClusterSeverity.HIGH)
                .riskScore(75)
                .confidenceScore(0.90)
                .status(ClusterStatus.DETECTED)
                .memberCount(2)
                .evidenceCount(1)
                .detectedAt(LocalDateTime.now())
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        when(clusterRepository.findWithFilters(eq(10L), eq(ClusterSeverity.HIGH), eq(ClusterStatus.DETECTED), isNull(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity), pageable, 1));

        Page<FraudRingClusterDto> page = analysisService.getClusters(
                authentication, 10L, ClusterSeverity.HIGH, ClusterStatus.DETECTED, null, pageable);

        assertNotNull(page);
        assertEquals(1, page.getTotalElements());
        assertEquals("FRC-TEST1234", page.getContent().get(0).getClusterReference());
        assertEquals(FraudRingPatternCategory.RECIPROCAL_REFERRAL_LOOPS, page.getContent().get(0).getPrimaryPattern());
    }

    @Test
    @DisplayName("Get cluster detail constructs full members, evidence, and visual graph payload")
    void testGetClusterDetail() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_ADMINISTRATION_READ), eq(10L)))
                .thenReturn(true);

        FraudRingClusterEntity cluster = FraudRingClusterEntity.builder()
                .id(55L)
                .clusterReference("FRC-DETAIL-1")
                .companyId(10L)
                .clusterName("Colluding Duplicate Network")
                .primaryPattern(FraudRingPatternCategory.REPEATED_CANDIDATE_ASSOCIATIONS)
                .severity(ClusterSeverity.HIGH)
                .riskScore(80)
                .confidenceScore(0.85)
                .status(ClusterStatus.DETECTED)
                .memberCount(2)
                .evidenceCount(1)
                .detectedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(clusterRepository.findById(55L)).thenReturn(Optional.of(cluster));

        FraudRingClusterMemberEntity member1 = FraudRingClusterMemberEntity.builder()
                .id(1L)
                .cluster(cluster)
                .companyId(10L)
                .entityType(EntityType.ACCOUNT)
                .entityId("usr-1")
                .displayLabel("User 1")
                .roleInCluster("RING_LEADER")
                .build();

        FraudRingRelationshipEvidenceEntity evidence1 = FraudRingRelationshipEvidenceEntity.builder()
                .id(1L)
                .cluster(cluster)
                .companyId(10L)
                .sourceEntityId("ACCOUNT:usr-1")
                .targetEntityId("ACCOUNT:usr-2")
                .relationshipType(RelationshipType.SHARED_DUPLICATE_RESUME)
                .evidenceStrength(0.95)
                .build();

        when(clusterMemberRepository.findByClusterId(55L)).thenReturn(List.of(member1));
        when(relationshipEvidenceRepository.findByClusterId(55L)).thenReturn(List.of(evidence1));

        FraudRingClusterDetailDto detail = analysisService.getClusterDetail(authentication, 10L, 55L);

        assertNotNull(detail);
        assertEquals("FRC-DETAIL-1", detail.getClusterReference());
        assertEquals(1, detail.getMembers().size());
        assertEquals(1, detail.getEvidence().size());
        assertEquals(1, detail.getGraphNodes().size());
        assertEquals(1, detail.getGraphEdges().size());
    }

    @Test
    @DisplayName("Update cluster status transitions review lifecycle and records audit event")
    void testUpdateClusterStatus() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE), eq(10L)))
                .thenReturn(true);

        FraudRingClusterEntity cluster = FraudRingClusterEntity.builder()
                .id(77L)
                .clusterReference("FRC-STATUS-1")
                .companyId(10L)
                .clusterName("Review Cluster")
                .primaryPattern(FraudRingPatternCategory.RECIPROCAL_REFERRAL_LOOPS)
                .severity(ClusterSeverity.MEDIUM)
                .riskScore(60)
                .confidenceScore(0.70)
                .status(ClusterStatus.DETECTED)
                .clusterVersion(1)
                .detectedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(clusterRepository.findById(77L)).thenReturn(Optional.of(cluster));
        when(clusterRepository.save(any(FraudRingClusterEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdateClusterStatusRequest req = UpdateClusterStatusRequest.builder()
                .status(ClusterStatus.UNDER_INVESTIGATION)
                .reviewNotes("Investigating bilateral payments")
                .build();

        FraudRingClusterDto updated = analysisService.updateClusterStatus(authentication, 10L, 77L, req);

        assertNotNull(updated);
        assertEquals(ClusterStatus.UNDER_INVESTIGATION, updated.getStatus());
        assertEquals(2, updated.getClusterVersion());
        verify(auditService, times(1)).recordEvent(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Tenant isolation: User lacking company permission is denied access")
    void testTenantIsolationDenied() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), any(), eq(999L)))
                .thenReturn(false);

        assertThrows(ReferralAccessDeniedException.class, () ->
                analysisService.getClusters(authentication, 999L, null, null, null, PageRequest.of(0, 10)));
    }
}
