package com.hyrrapp.modules.fraudring.engine;

import com.hyrrapp.modules.anomaly.repository.ReferralAnomalyFindingRepository;
import com.hyrrapp.modules.anomaly.repository.ReferralContextObservationRepository;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.duplicate.repository.DuplicateMatchRepository;
import com.hyrrapp.modules.fraudring.model.*;
import com.hyrrapp.modules.referral.entity.ReferralRewardEligibilityEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.repository.ReferralRewardEligibilityRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class RelationshipGraphBuilder {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralRewardEligibilityRepository rewardEligibilityRepository;
    private final ObjectProvider<DuplicateMatchRepository> duplicateMatchRepoProvider;
    private final ObjectProvider<ReferralAnomalyFindingRepository> anomalyFindingRepoProvider;
    private final ObjectProvider<ReferralContextObservationRepository> observationRepoProvider;

    public static final int MAX_NODES = 250;
    public static final int MAX_EDGES = 600;

    /**
     * Builds a bounded relationship graph for a specific company tenant.
     */
    public RelationshipGraph buildGraph(Long companyId, Long campaignId, int lookbackDays, int maxTraversalDepth) {
        log.info("Building relationship graph for company #{} (campaign={}, lookbackDays={}, maxDepth={})",
                companyId, campaignId, lookbackDays, maxTraversalDepth);

        RelationshipGraph graph = new RelationshipGraph(companyId);
        LocalDateTime since = LocalDateTime.now().minusDays(lookbackDays);

        // 1. Ingest referral submissions
        List<ReferralSubmissionEntity> submissions = (campaignId != null)
                ? referralSubmissionRepository.findByCompanyIdAndCampaignId(companyId, campaignId)
                : referralSubmissionRepository.findByCompanyId(companyId);

        for (ReferralSubmissionEntity sub : submissions) {
            if (sub.getCreatedAt() != null && sub.getCreatedAt().isBefore(since)) {
                continue;
            }
            if (graph.getNodeCount() >= MAX_NODES || graph.getEdgeCount() >= MAX_EDGES) {
                break;
            }

            // Referrer Node
            String referrerNodeId = GraphNode.buildId(EntityType.ACCOUNT, sub.getReferrerUserId());
            graph.addNode(GraphNode.builder()
                    .id(referrerNodeId)
                    .entityType(EntityType.ACCOUNT)
                    .entityId(String.valueOf(sub.getReferrerUserId()))
                    .displayLabel("Referrer #" + sub.getReferrerUserId())
                    .build());

            // Candidate Node
            String candidateIdStr = (sub.getCandidateUserId() != null)
                    ? String.valueOf(sub.getCandidateUserId())
                    : (sub.getCandidateEmail() != null ? sub.getCandidateEmail().toLowerCase().trim() : "sub-" + sub.getId());
            EntityType candidateType = (sub.getCandidateUserId() != null) ? EntityType.ACCOUNT : EntityType.CANDIDATE;
            String candidateNodeId = GraphNode.buildId(candidateType, candidateIdStr);

            graph.addNode(GraphNode.builder()
                    .id(candidateNodeId)
                    .entityType(candidateType)
                    .entityId(candidateIdStr)
                    .displayLabel((sub.getCandidateFirstName() != null ? sub.getCandidateFirstName() + " " : "") +
                            (sub.getCandidateLastName() != null ? sub.getCandidateLastName() : "Candidate"))
                    .build());

            // Referral Node
            String referralNodeId = GraphNode.buildId(EntityType.REFERRAL, sub.getId());
            graph.addNode(GraphNode.builder()
                    .id(referralNodeId)
                    .entityType(EntityType.REFERRAL)
                    .entityId(String.valueOf(sub.getId()))
                    .displayLabel("Referral #" + sub.getId())
                    .build());

            // Edges: Referrer -> Referral, Referral -> Candidate
            graph.addEdge(GraphEdge.builder()
                    .sourceId(referrerNodeId)
                    .targetId(referralNodeId)
                    .relationshipType(RelationshipType.ACCOUNT_CREATED_REFERRAL)
                    .weight(0.90)
                    .observationTime(sub.getCreatedAt() != null ? sub.getCreatedAt() : LocalDateTime.now())
                    .provenance("ReferralSubmission#" + sub.getId())
                    .build());

            graph.addEdge(GraphEdge.builder()
                    .sourceId(referralNodeId)
                    .targetId(candidateNodeId)
                    .relationshipType(RelationshipType.REFERRAL_ATTRIBUTED_TO_CANDIDATE)
                    .weight(0.90)
                    .observationTime(sub.getCreatedAt() != null ? sub.getCreatedAt() : LocalDateTime.now())
                    .provenance("ReferralSubmission#" + sub.getId())
                    .build());

            // Logical edge between Referrer and Candidate
            graph.addEdge(GraphEdge.builder()
                    .sourceId(referrerNodeId)
                    .targetId(candidateNodeId)
                    .relationshipType(RelationshipType.RECIPROCAL_REFERRAL)
                    .weight(0.80)
                    .observationTime(sub.getCreatedAt() != null ? sub.getCreatedAt() : LocalDateTime.now())
                    .provenance("ReferralSubmission#" + sub.getId())
                    .build());

            // Campaign node & edge
            if (sub.getCampaignId() != null) {
                String campaignNodeId = GraphNode.buildId(EntityType.CAMPAIGN, sub.getCampaignId());
                graph.addNode(GraphNode.builder()
                        .id(campaignNodeId)
                        .entityType(EntityType.CAMPAIGN)
                        .entityId(String.valueOf(sub.getCampaignId()))
                        .displayLabel("Campaign #" + sub.getCampaignId())
                        .build());

                graph.addEdge(GraphEdge.builder()
                        .sourceId(referrerNodeId)
                        .targetId(campaignNodeId)
                        .relationshipType(RelationshipType.REFERRER_PARTICIPATED_IN_CAMPAIGN)
                        .weight(0.70)
                        .observationTime(sub.getCreatedAt() != null ? sub.getCreatedAt() : LocalDateTime.now())
                        .provenance("ReferralSubmission#" + sub.getId())
                        .build());
            }
        }

        // 2. Ingest reward claims
        List<ReferralRewardEligibilityEntity> rewards = rewardEligibilityRepository.findByCompanyId(companyId);
        for (ReferralRewardEligibilityEntity r : rewards) {
            if (graph.getNodeCount() >= MAX_NODES || graph.getEdgeCount() >= MAX_EDGES) {
                break;
            }
            String rewardNodeId = GraphNode.buildId(EntityType.REWARD_CLAIM, r.getId());
            graph.addNode(GraphNode.builder()
                    .id(rewardNodeId)
                    .entityType(EntityType.REWARD_CLAIM)
                    .entityId(String.valueOf(r.getId()))
                    .displayLabel("Reward #" + r.getId() + " (" + r.getCurrency() + " " + r.getBountyAmount() + ")")
                    .build());

            String referralNodeId = GraphNode.buildId(EntityType.REFERRAL, r.getReferralSubmissionId());
            if (graph.getNode(referralNodeId) != null) {
                graph.addEdge(GraphEdge.builder()
                        .sourceId(referralNodeId)
                        .targetId(rewardNodeId)
                        .relationshipType(RelationshipType.REFERRAL_ASSOCIATED_WITH_REWARD)
                        .weight(0.95)
                        .observationTime(r.getCreatedAt() != null ? r.getCreatedAt() : LocalDateTime.now())
                        .provenance("RewardEligibility#" + r.getId())
                        .build());
            }
        }

        // 3. Ingest Module 21 Duplicate Signals
        ingestDuplicateMatches(graph);

        // 4. Ingest Module 24 Shared Context Signals
        ingestTechnicalContext(graph, companyId);

        log.info("Completed relationship graph build: nodes={}, edges={}",
                graph.getNodeCount(), graph.getEdgeCount());
        return graph;
    }

    private void ingestDuplicateMatches(RelationshipGraph graph) {
        if (duplicateMatchRepoProvider == null) {
            return;
        }
        var matchRepo = duplicateMatchRepoProvider.getIfAvailable();
        if (matchRepo == null) {
            return;
        }

        // Connect candidate nodes with duplicate matches
        for (GraphNode node : new ArrayList<>(graph.getNodes().values())) {
            if (node.getEntityType() == EntityType.ACCOUNT) {
                try {
                    Long userId = Long.parseLong(node.getEntityId());
                    var matches = matchRepo.findBySourceRecordTypeAndSourceRecordId(DuplicateSubjectType.CANDIDATE, userId);
                    for (var m : matches) {
                        String targetNodeId = GraphNode.buildId(EntityType.ACCOUNT, m.getMatchedRecordId());
                        if (graph.getNode(targetNodeId) != null && !node.getId().equals(targetNodeId)) {
                            RelationshipType relType = (m.getMatchCategory() == DuplicateMatchCategory.EXACT_RESUME_FINGERPRINT
                                    || m.getMatchCategory() == DuplicateMatchCategory.HIGH_RESUME_SIMILARITY)
                                    ? RelationshipType.SHARED_DUPLICATE_RESUME
                                    : RelationshipType.SHARED_DUPLICATE_CANDIDATE;

                            graph.addEdge(GraphEdge.builder()
                                    .sourceId(node.getId())
                                    .targetId(targetNodeId)
                                    .relationshipType(relType)
                                    .weight(m.getConfidenceScore() != null ? m.getConfidenceScore() : 0.85)
                                    .observationTime(m.getCreatedAt() != null ? m.getCreatedAt() : LocalDateTime.now())
                                    .provenance("DuplicateMatch#" + m.getId())
                                    .build());
                        }
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
    }

    private void ingestTechnicalContext(RelationshipGraph graph, Long companyId) {
        if (observationRepoProvider == null) {
            return;
        }
        var obsRepo = observationRepoProvider.getIfAvailable();
        if (obsRepo == null) {
            return;
        }

        var observations = obsRepo.findByCompanyIdOrderByObservedAtDesc(companyId);
        Map<String, List<String>> hmacToAccounts = new HashMap<>();

        for (var obs : observations) {
            if (obs.getClientIdHmac() != null && !obs.getClientIdHmac().isBlank()) {
                String nodeKey = GraphNode.buildId(EntityType.ACCOUNT, obs.getSubjectId());
                if (graph.getNode(nodeKey) != null) {
                    hmacToAccounts.computeIfAbsent(obs.getClientIdHmac(), k -> new ArrayList<>()).add(nodeKey);
                }
            }
        }

        // Connect accounts that share identical device HMAC
        for (Map.Entry<String, List<String>> entry : hmacToAccounts.entrySet()) {
            List<String> accounts = entry.getValue();
            if (accounts.size() >= 2) {
                for (int i = 0; i < accounts.size(); i++) {
                    for (int j = i + 1; j < accounts.size(); j++) {
                        graph.addEdge(GraphEdge.builder()
                                .sourceId(accounts.get(i))
                                .targetId(accounts.get(j))
                                .relationshipType(RelationshipType.ACCOUNTS_SHARE_TECHNICAL_CONTEXT)
                                .weight(0.85)
                                .observationTime(LocalDateTime.now())
                                .provenance("SharedDeviceHMAC")
                                .build());
                    }
                }
            }
        }
    }
}
