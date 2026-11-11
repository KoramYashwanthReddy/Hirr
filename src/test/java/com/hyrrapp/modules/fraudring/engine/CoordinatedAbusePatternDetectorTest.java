package com.hyrrapp.modules.fraudring.engine;

import com.hyrrapp.modules.fraudring.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 25: Coordinated Abuse Pattern Detector Tests")
class CoordinatedAbusePatternDetectorTest {

    private CoordinatedAbusePatternDetector detector;

    @BeforeEach
    void setUp() {
        detector = new CoordinatedAbusePatternDetector();
    }

    @Test
    @DisplayName("Empty or single-node graph produces no false-positive clusters (preserves uncertainty)")
    void testEmptyOrSingleNodeGraphProducesNoClusters() {
        RelationshipGraph graph = new RelationshipGraph(10L);
        graph.addNode(GraphNode.builder().id("ACCOUNT:1").entityType(EntityType.ACCOUNT).entityId("1").build());

        var results = detector.detectPatterns(graph, Collections.emptyList());
        assertTrue(results.isEmpty(), "Single-node graph must produce zero clusters");
    }

    @Test
    @DisplayName("Pattern A: Reciprocal referral loop detected between user A and user B")
    void testReciprocalReferralLoopDetected() {
        RelationshipGraph graph = new RelationshipGraph(10L);
        String userA = "ACCOUNT:101";
        String userB = "ACCOUNT:102";

        graph.addNode(GraphNode.builder().id(userA).entityType(EntityType.ACCOUNT).entityId("101").build());
        graph.addNode(GraphNode.builder().id(userB).entityType(EntityType.ACCOUNT).entityId("102").build());

        // A refers B, and B refers A
        graph.addEdge(GraphEdge.builder()
                .sourceId(userA).targetId(userB)
                .relationshipType(RelationshipType.RECIPROCAL_REFERRAL)
                .weight(0.80)
                .observationTime(LocalDateTime.now())
                .build());

        graph.addEdge(GraphEdge.builder()
                .sourceId(userB).targetId(userA)
                .relationshipType(RelationshipType.RECIPROCAL_REFERRAL)
                .weight(0.80)
                .observationTime(LocalDateTime.now())
                .build());

        var results = detector.detectPatterns(graph, Collections.emptyList());

        assertFalse(results.isEmpty(), "Reciprocal loop must be detected");
        var loopCluster = results.stream()
                .filter(c -> c.getPrimaryPattern() == FraudRingPatternCategory.RECIPROCAL_REFERRAL_LOOPS)
                .findFirst()
                .orElse(null);

        assertNotNull(loopCluster, "Cluster must have primary pattern RECIPROCAL_REFERRAL_LOOPS");
        assertEquals(ClusterSeverity.HIGH, loopCluster.getSeverity());
        assertTrue(loopCluster.getRiskScore() >= 70);
        assertTrue(loopCluster.getMemberNodeIds().contains(userA));
        assertTrue(loopCluster.getMemberNodeIds().contains(userB));
        assertFalse(loopCluster.getDetectionReasons().isEmpty());
    }

    @Test
    @DisplayName("Pattern B: Dense referral clique detected when graph density exceeds threshold")
    void testDenseReferralCliqueDetected() {
        RelationshipGraph graph = new RelationshipGraph(10L);
        String u1 = "ACCOUNT:201";
        String u2 = "ACCOUNT:202";
        String u3 = "ACCOUNT:203";

        graph.addNode(GraphNode.builder().id(u1).entityType(EntityType.ACCOUNT).entityId("201").build());
        graph.addNode(GraphNode.builder().id(u2).entityType(EntityType.ACCOUNT).entityId("202").build());
        graph.addNode(GraphNode.builder().id(u3).entityType(EntityType.ACCOUNT).entityId("203").build());

        // Fully connected triad: 3 nodes, 3 undirected edges = complete graph (density = 1.0)
        LocalDateTime t0 = LocalDateTime.now().minusDays(5);
        graph.addEdge(GraphEdge.builder().sourceId(u1).targetId(u2).relationshipType(RelationshipType.ACCOUNT_CREATED_REFERRAL).observationTime(t0).build());
        graph.addEdge(GraphEdge.builder().sourceId(u2).targetId(u3).relationshipType(RelationshipType.ACCOUNT_CREATED_REFERRAL).observationTime(t0.plusDays(1)).build());
        graph.addEdge(GraphEdge.builder().sourceId(u3).targetId(u1).relationshipType(RelationshipType.ACCOUNT_CREATED_REFERRAL).observationTime(t0.plusDays(2)).build());

        var results = detector.detectPatterns(graph, Collections.emptyList());
        assertFalse(results.isEmpty());

        var dense = results.stream()
                .filter(c -> c.getPrimaryPattern() == FraudRingPatternCategory.DENSE_REFERRAL_CLUSTERS)
                .findFirst()
                .orElse(null);

        assertNotNull(dense, "Dense clique should be identified");
        assertEquals(ClusterSeverity.MEDIUM, dense.getSeverity());
        assertTrue(dense.getMemberNodeIds().containsAll(List.of(u1, u2, u3)));
    }

    @Test
    @DisplayName("Pattern C: Repeated candidate & resume duplicates flagged as colluding duplicate network")
    void testRepeatedCandidateDuplicateAssociations() {
        RelationshipGraph graph = new RelationshipGraph(10L);
        String u1 = "ACCOUNT:301";
        String u2 = "ACCOUNT:302";

        graph.addNode(GraphNode.builder().id(u1).entityType(EntityType.ACCOUNT).entityId("301").build());
        graph.addNode(GraphNode.builder().id(u2).entityType(EntityType.ACCOUNT).entityId("302").build());

        graph.addEdge(GraphEdge.builder()
                .sourceId(u1).targetId(u2)
                .relationshipType(RelationshipType.SHARED_DUPLICATE_RESUME)
                .weight(0.95)
                .build());

        var results = detector.detectPatterns(graph, Collections.emptyList());
        assertFalse(results.isEmpty());

        var dupCluster = results.stream()
                .filter(c -> c.getPrimaryPattern() == FraudRingPatternCategory.REPEATED_CANDIDATE_ASSOCIATIONS)
                .findFirst()
                .orElse(null);

        assertNotNull(dupCluster);
        assertEquals(ClusterSeverity.HIGH, dupCluster.getSeverity());
        assertTrue(dupCluster.getRiskScore() >= 75);
    }

    @Test
    @DisplayName("Pattern D: Coordinated reward-seeking behavior detected across accounts with reward claims")
    void testCoordinatedRewardSeekingDetected() {
        RelationshipGraph graph = new RelationshipGraph(10L);
        String u1 = "ACCOUNT:401";
        String u2 = "ACCOUNT:402";
        String rew1 = "REWARD_CLAIM:1";
        String rew2 = "REWARD_CLAIM:2";

        graph.addNode(GraphNode.builder().id(u1).entityType(EntityType.ACCOUNT).entityId("401").build());
        graph.addNode(GraphNode.builder().id(u2).entityType(EntityType.ACCOUNT).entityId("402").build());
        graph.addNode(GraphNode.builder().id(rew1).entityType(EntityType.REWARD_CLAIM).entityId("1").build());
        graph.addNode(GraphNode.builder().id(rew2).entityType(EntityType.REWARD_CLAIM).entityId("2").build());

        graph.addEdge(GraphEdge.builder().sourceId(u1).targetId(u2).relationshipType(RelationshipType.ACCOUNT_CREATED_REFERRAL).build());
        graph.addEdge(GraphEdge.builder().sourceId(u1).targetId(rew1).relationshipType(RelationshipType.REFERRAL_ASSOCIATED_WITH_REWARD).build());
        graph.addEdge(GraphEdge.builder().sourceId(u2).targetId(rew2).relationshipType(RelationshipType.REFERRAL_ASSOCIATED_WITH_REWARD).build());

        var results = detector.detectPatterns(graph, Collections.emptyList());
        assertFalse(results.isEmpty());

        var rewCluster = results.stream()
                .filter(c -> c.getPrimaryPattern() == FraudRingPatternCategory.COORDINATED_REWARD_SEEKING)
                .findFirst()
                .orElse(null);

        assertNotNull(rewCluster);
        assertEquals(ClusterSeverity.HIGH, rewCluster.getSeverity());
    }

    @Test
    @DisplayName("Pattern F: Shared technical indicators cluster detected")
    void testSharedTechnicalIndicatorsDetected() {
        RelationshipGraph graph = new RelationshipGraph(10L);
        String u1 = "ACCOUNT:501";
        String u2 = "ACCOUNT:502";

        graph.addNode(GraphNode.builder().id(u1).entityType(EntityType.ACCOUNT).entityId("501").build());
        graph.addNode(GraphNode.builder().id(u2).entityType(EntityType.ACCOUNT).entityId("502").build());

        graph.addEdge(GraphEdge.builder()
                .sourceId(u1).targetId(u2)
                .relationshipType(RelationshipType.ACCOUNTS_SHARE_TECHNICAL_CONTEXT)
                .weight(0.85)
                .build());

        var results = detector.detectPatterns(graph, Collections.emptyList());
        assertFalse(results.isEmpty());

        var techCluster = results.stream()
                .filter(c -> c.getPrimaryPattern() == FraudRingPatternCategory.SHARED_TECHNICAL_INDICATORS)
                .findFirst()
                .orElse(null);

        assertNotNull(techCluster);
        assertEquals(ClusterSeverity.MEDIUM, techCluster.getSeverity());
    }

    @Test
    @DisplayName("Pattern J: Combined multi-signal collusion triggers CRITICAL compound cluster")
    void testCombinedMultiSignalCollusion() {
        RelationshipGraph graph = new RelationshipGraph(10L);
        String u1 = "ACCOUNT:601";
        String u2 = "ACCOUNT:602";
        String u3 = "ACCOUNT:603";
        String c1 = "CAMPAIGN:1";
        String c2 = "CAMPAIGN:2";
        String rew = "REWARD_CLAIM:99";

        graph.addNode(GraphNode.builder().id(u1).entityType(EntityType.ACCOUNT).entityId("601").build());
        graph.addNode(GraphNode.builder().id(u2).entityType(EntityType.ACCOUNT).entityId("602").build());
        graph.addNode(GraphNode.builder().id(u3).entityType(EntityType.ACCOUNT).entityId("603").build());
        graph.addNode(GraphNode.builder().id(c1).entityType(EntityType.CAMPAIGN).entityId("1").build());
        graph.addNode(GraphNode.builder().id(c2).entityType(EntityType.CAMPAIGN).entityId("2").build());
        graph.addNode(GraphNode.builder().id(rew).entityType(EntityType.REWARD_CLAIM).entityId("99").build());

        // Connect across multi-campaigns, duplicates, shared tech, and rewards
        LocalDateTime now = LocalDateTime.now();
        graph.addEdge(GraphEdge.builder().sourceId(u1).targetId(u2).relationshipType(RelationshipType.SHARED_DUPLICATE_RESUME).observationTime(now).build());
        graph.addEdge(GraphEdge.builder().sourceId(u2).targetId(u3).relationshipType(RelationshipType.ACCOUNTS_SHARE_TECHNICAL_CONTEXT).observationTime(now).build());
        graph.addEdge(GraphEdge.builder().sourceId(u1).targetId(c1).relationshipType(RelationshipType.REFERRER_PARTICIPATED_IN_CAMPAIGN).observationTime(now).build());
        graph.addEdge(GraphEdge.builder().sourceId(u2).targetId(c2).relationshipType(RelationshipType.REFERRER_PARTICIPATED_IN_CAMPAIGN).observationTime(now).build());
        graph.addEdge(GraphEdge.builder().sourceId(u3).targetId(rew).relationshipType(RelationshipType.REFERRAL_ASSOCIATED_WITH_REWARD).observationTime(now).build());

        var results = detector.detectPatterns(graph, Collections.emptyList());
        assertFalse(results.isEmpty());

        var compound = results.stream()
                .filter(c -> c.getPrimaryPattern() == FraudRingPatternCategory.COMBINED_EVIDENCE_PATTERNS)
                .findFirst()
                .orElse(null);

        assertNotNull(compound, "Multi-signal compound pattern must be identified");
        assertEquals(ClusterSeverity.CRITICAL, compound.getSeverity());
        assertTrue(compound.getRiskScore() >= 80);
        assertTrue(compound.getConfidenceScore() >= 0.90);
    }
}

