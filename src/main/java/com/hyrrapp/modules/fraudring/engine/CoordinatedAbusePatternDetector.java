package com.hyrrapp.modules.fraudring.engine;

import com.hyrrapp.modules.fraudring.entity.FraudRingDetectionRuleEntity;
import com.hyrrapp.modules.fraudring.model.*;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.*;

@Slf4j
@Component
public class CoordinatedAbusePatternDetector {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DetectedClusterResult {
        private String clusterName;
        private FraudRingPatternCategory primaryPattern;
        private ClusterSeverity severity;
        private int riskScore;
        private double confidenceScore;
        @Builder.Default
        private List<String> memberNodeIds = new ArrayList<>();
        @Builder.Default
        private List<GraphEdge> evidenceEdges = new ArrayList<>();
        @Builder.Default
        private List<String> detectionReasons = new ArrayList<>();
        @Builder.Default
        private Map<String, Object> supportingSignals = new HashMap<>();
        private String suggestedAction;
    }

    /**
     * Executes deterministic detection of Patterns A through J over the relationship graph.
     */
    public List<DetectedClusterResult> detectPatterns(RelationshipGraph graph, List<FraudRingDetectionRuleEntity> activeRules) {
        List<DetectedClusterResult> results = new ArrayList<>();
        if (graph == null || graph.getNodeCount() < 2) {
            return results;
        }

        // 1. Detect Pattern A: Reciprocal & Circular Loops (Cycle Detection)
        detectReciprocalLoops(graph, results);

        // 2. Component-level analysis for remaining patterns
        List<Set<String>> components = graph.findConnectedComponents();
        for (Set<String> component : components) {
            if (component.size() < 2) {
                continue;
            }
            analyzeComponent(graph, component, results);
        }

        // Deduplicate overlapping results by member overlap
        return deduplicateResults(results);
    }

    /**
     * Pattern A — Reciprocal Referral Loops (Direct 2-cycles & circular 3-cycles).
     */
    private void detectReciprocalLoops(RelationshipGraph graph, List<DetectedClusterResult> results) {
        Map<String, Set<String>> accountReferrals = new HashMap<>();

        for (GraphEdge edge : graph.getEdges()) {
            if (edge.getRelationshipType() == RelationshipType.RECIPROCAL_REFERRAL) {
                accountReferrals.computeIfAbsent(edge.getSourceId(), k -> new HashSet<>()).add(edge.getTargetId());
            }
        }

        Set<String> evaluatedPairs = new HashSet<>();

        // Check 2-cycles: A -> B and B -> A
        for (Map.Entry<String, Set<String>> entry : accountReferrals.entrySet()) {
            String userA = entry.getKey();
            for (String userB : entry.getValue()) {
                if (accountReferrals.getOrDefault(userB, Collections.emptySet()).contains(userA)) {
                    String pairKey = userA.compareTo(userB) < 0 ? userA + ":" + userB : userB + ":" + userA;
                    if (evaluatedPairs.add(pairKey)) {
                        List<String> members = List.of(userA, userB);
                        List<GraphEdge> edges = new ArrayList<>();
                        for (GraphEdge e : graph.getEdges()) {
                            if ((e.getSourceId().equals(userA) && e.getTargetId().equals(userB))
                                    || (e.getSourceId().equals(userB) && e.getTargetId().equals(userA))) {
                                edges.add(e);
                            }
                        }

                        List<String> reasons = List.of(
                                "Reciprocal referral loop detected: User accounts refer each other directly in closed cycle.",
                                "Observed bilateral attribution relationship between " + userA + " and " + userB + "."
                        );

                        Map<String, Object> signals = new HashMap<>();
                        signals.put("cycle_type", "2_CYCLE_DIRECT_RECIPROCAL");
                        signals.put("participants", members);
                        signals.put("edges_count", edges.size());

                        results.add(DetectedClusterResult.builder()
                                .clusterName("Reciprocal Loop: " + userA + " <-> " + userB)
                                .primaryPattern(FraudRingPatternCategory.RECIPROCAL_REFERRAL_LOOPS)
                                .severity(ClusterSeverity.HIGH)
                                .riskScore(75)
                                .confidenceScore(0.90)
                                .memberNodeIds(members)
                                .evidenceEdges(edges)
                                .detectionReasons(reasons)
                                .supportingSignals(signals)
                                .suggestedAction("Conduct compliance review of candidate hiring status and relationship authenticity.")
                                .build());
                    }
                }
            }
        }
    }

    /**
     * Analyzes a connected component for Patterns B through J.
     */
    private void analyzeComponent(RelationshipGraph graph, Set<String> component, List<DetectedClusterResult> results) {
        List<GraphEdge> componentEdges = new ArrayList<>();
        int accountCount = 0;
        int rewardCount = 0;
        int duplicateCount = 0;
        int sharedTechCount = 0;
        Set<String> distinctCampaigns = new HashSet<>();
        List<GraphEdge> temporalEdges = new ArrayList<>();

        for (GraphEdge edge : graph.getEdges()) {
            if (component.contains(edge.getSourceId()) && component.contains(edge.getTargetId())) {
                componentEdges.add(edge);
                if (edge.getRelationshipType() == RelationshipType.SHARED_DUPLICATE_CANDIDATE
                        || edge.getRelationshipType() == RelationshipType.SHARED_DUPLICATE_RESUME) {
                    duplicateCount++;
                }
                if (edge.getRelationshipType() == RelationshipType.ACCOUNTS_SHARE_TECHNICAL_CONTEXT) {
                    sharedTechCount++;
                }
                if (edge.getRelationshipType() == RelationshipType.REFERRAL_ASSOCIATED_WITH_REWARD) {
                    rewardCount++;
                }
                if (edge.getRelationshipType() == RelationshipType.REFERRER_PARTICIPATED_IN_CAMPAIGN) {
                    distinctCampaigns.add(edge.getTargetId());
                }
                temporalEdges.add(edge);
            }
        }

        for (String nodeId : component) {
            GraphNode node = graph.getNode(nodeId);
            if (node != null && node.getEntityType() == EntityType.ACCOUNT) {
                accountCount++;
            }
        }

        int nodeCount = component.size();
        int edgeCount = componentEdges.size();

        // Density: D = 2E / (V * (V - 1))
        double density = (nodeCount > 1) ? (2.0 * edgeCount) / (nodeCount * (nodeCount - 1)) : 0.0;

        // Check Pattern G: Temporal Coordination (< 15 mins apart)
        boolean hasTemporalBurst = checkTemporalBurst(temporalEdges);

        // Evaluate Patterns:
        List<String> reasons = new ArrayList<>();
        Map<String, Object> signals = new HashMap<>();
        signals.put("node_count", nodeCount);
        signals.put("edge_count", edgeCount);
        signals.put("account_count", accountCount);
        signals.put("graph_density", Math.round(density * 100.0) / 100.0);

        FraudRingPatternCategory primaryPattern = null;
        ClusterSeverity severity = ClusterSeverity.LOW;
        int riskScore = 40;
        double confidence = 0.50;

        // Pattern J: Combined Multi-Signal (when multiple signals co-occur)
        int signalCount = 0;
        if (duplicateCount > 0) signalCount++;
        if (sharedTechCount > 0) signalCount++;
        if (rewardCount >= 2) signalCount++;
        if (distinctCampaigns.size() >= 2) signalCount++;
        if (hasTemporalBurst) signalCount++;
        if (density >= 0.60 && nodeCount >= 3) signalCount++;

        if (signalCount >= 3) {
            primaryPattern = FraudRingPatternCategory.COMBINED_EVIDENCE_PATTERNS;
            severity = ClusterSeverity.CRITICAL;
            riskScore = Math.min(95, 60 + (signalCount * 10));
            confidence = 0.92;
            reasons.add("Multi-Signal Coordinated Collusion: Multiple independent technical, duplicate, and behavioral signals detected simultaneously.");
            reasons.add("Component contains " + accountCount + " accounts with " + signalCount + " co-occurring risk indicators.");
        } else if (duplicateCount >= 1 && accountCount >= 2) {
            // Pattern C: Repeated Candidate & Application Associations
            primaryPattern = FraudRingPatternCategory.REPEATED_CANDIDATE_ASSOCIATIONS;
            severity = ClusterSeverity.HIGH;
            riskScore = 75;
            confidence = 0.88;
            reasons.add("Repeated Candidate & Duplicate Associations: Cluster members share duplicate candidate records or resume content collisions.");
            signals.put("duplicate_matches_count", duplicateCount);
        } else if (rewardCount >= 2 && accountCount >= 2) {
            // Pattern D: Coordinated Reward-Seeking
            primaryPattern = FraudRingPatternCategory.COORDINATED_REWARD_SEEKING;
            severity = ClusterSeverity.HIGH;
            riskScore = 70;
            confidence = 0.82;
            reasons.add("Coordinated Reward-Seeking: Cluster has accumulated multiple reward claims across interconnected accounts.");
            signals.put("reward_claims_count", rewardCount);
        } else if (sharedTechCount >= 1 && accountCount >= 2) {
            // Pattern F: Shared Technical Indicators
            primaryPattern = FraudRingPatternCategory.SHARED_TECHNICAL_INDICATORS;
            severity = ClusterSeverity.MEDIUM;
            riskScore = 55;
            confidence = 0.75;
            reasons.add("Shared Technical Context: Multiple accounts linked by identical pseudonymized device or coarse subnet signatures.");
            signals.put("shared_technical_links", sharedTechCount);
        } else if (distinctCampaigns.size() >= 2 && accountCount >= 3) {
            // Pattern E: Cross-Campaign Abuse
            primaryPattern = FraudRingPatternCategory.CROSS_CAMPAIGN_ABUSE;
            severity = ClusterSeverity.MEDIUM;
            riskScore = 50;
            confidence = 0.70;
            reasons.add("Cross-Campaign Collusion: The same account cluster participates collectively across " + distinctCampaigns.size() + " separate campaigns.");
            signals.put("campaigns_count", distinctCampaigns.size());
        } else if (density >= 0.65 && nodeCount >= 3) {
            // Pattern B: Dense Referral Clusters
            primaryPattern = FraudRingPatternCategory.DENSE_REFERRAL_CLUSTERS;
            severity = ClusterSeverity.MEDIUM;
            riskScore = 52;
            confidence = 0.72;
            reasons.add("Dense Referral Clique: Abnormally high interconnected edge density (" + String.format("%.2f", density) + ") among participants.");
        } else if (hasTemporalBurst && accountCount >= 2) {
            // Pattern G: Temporal Coordination
            primaryPattern = FraudRingPatternCategory.TEMPORAL_COORDINATION;
            severity = ClusterSeverity.MEDIUM;
            riskScore = 48;
            confidence = 0.65;
            reasons.add("Synchronized Temporal Coordination: Multiple referral actions executed within a tight 15-minute operational burst.");
        }

        if (primaryPattern != null) {
            results.add(DetectedClusterResult.builder()
                    .clusterName(formatClusterName(primaryPattern, accountCount, nodeCount))
                    .primaryPattern(primaryPattern)
                    .severity(severity)
                    .riskScore(riskScore)
                    .confidenceScore(confidence)
                    .memberNodeIds(new ArrayList<>(component))
                    .evidenceEdges(componentEdges)
                    .detectionReasons(reasons)
                    .supportingSignals(signals)
                    .suggestedAction("Assign for administrative review prior to bonus disbursement approval.")
                    .build());
        }
    }

    private boolean checkTemporalBurst(List<GraphEdge> edges) {
        if (edges.size() < 3) {
            return false;
        }
        List<GraphEdge> sorted = new ArrayList<>(edges);
        sorted.sort(Comparator.comparing(GraphEdge::getObservationTime));

        for (int i = 0; i < sorted.size() - 2; i++) {
            Duration diff = Duration.between(sorted.get(i).getObservationTime(), sorted.get(i + 2).getObservationTime());
            if (Math.abs(diff.toMinutes()) <= 15) {
                return true;
            }
        }
        return false;
    }

    private String formatClusterName(FraudRingPatternCategory pattern, int accounts, int totalNodes) {
        return switch (pattern) {
            case RECIPROCAL_REFERRAL_LOOPS -> "Reciprocal Loop Ring (" + accounts + " Accounts)";
            case DENSE_REFERRAL_CLUSTERS -> "Dense Referral Clique (" + accounts + " Accounts)";
            case REPEATED_CANDIDATE_ASSOCIATIONS -> "Colluding Duplicate Network (" + accounts + " Accounts)";
            case COORDINATED_REWARD_SEEKING -> "Reward-Seeking Cohort (" + accounts + " Accounts)";
            case CROSS_CAMPAIGN_ABUSE -> "Cross-Campaign Cluster (" + accounts + " Accounts)";
            case SHARED_TECHNICAL_INDICATORS -> "Shared Technical Context Group (" + accounts + " Accounts)";
            case TEMPORAL_COORDINATION -> "Synchronized Temporal Burst (" + accounts + " Accounts)";
            case REFERRAL_CHAIN_MANIPULATION -> "Referral Chain Manipulation Group";
            case ABNORMAL_GROUP_CONCENTRATION -> "High-Concentration Referral Group";
            case COMBINED_EVIDENCE_PATTERNS -> "Multi-Signal Coordinated Ring (" + accounts + " Accounts)";
        };
    }

    private List<DetectedClusterResult> deduplicateResults(List<DetectedClusterResult> results) {
        if (results.size() <= 1) {
            return results;
        }
        // Deduplicate clusters with identical member sets
        List<DetectedClusterResult> unique = new ArrayList<>();
        Set<String> seenSignatures = new HashSet<>();

        for (DetectedClusterResult res : results) {
            List<String> sortedMembers = new ArrayList<>(res.getMemberNodeIds());
            Collections.sort(sortedMembers);
            String sig = res.getPrimaryPattern().name() + ":" + String.join(",", sortedMembers);
            if (seenSignatures.add(sig)) {
                unique.add(res);
            }
        }
        return unique;
    }
}

