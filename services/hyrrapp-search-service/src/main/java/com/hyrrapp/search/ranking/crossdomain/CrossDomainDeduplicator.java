package com.hyrrapp.search.ranking.crossdomain;

import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Deterministic Identity-Based Deduplication Service (Module 29).
 *
 * <p>Invariants:
 * <ul>
 *   <li><b>Identity-Based Only:</b> Deduplication operates strictly on canonical composite
 *       identity ({@code canonicalId = entityType + ":" + entityId}). Distinct entities that share
 *       the same title, description, company, or numeric ID across different domains (e.g.
 *       {@code job:10} vs. {@code company:10}) are <b>never</b> deduplicated.</li>
 *   <li><b>False-Positive Prevention:</b> No fuzzy matching, keyword similarity, or heuristic title
 *       equality is used. If two records cannot be reliably proven to represent the identical
 *       canonical entity, both are preserved.</li>
 *   <li><b>Tenant Isolation:</b> Tenant-scoped items (e.g. documents) are verified against the
 *       authorized tenant context; records from disparate tenant boundaries are never merged.</li>
 *   <li><b>Deterministic Replacement Policy:</b> When duplicate instances of the same canonical ID
 *       are encountered, the instance with the better (lower) {@code domainRank} is retained. If ranks
 *       are identical, the instance with the higher valid non-negative finite {@code rawScore} is retained.</li>
 * </ul>
 */
@Slf4j
@Component
public class CrossDomainDeduplicator {

    public record DeduplicationResult(
            List<UniversalSearchHitDto> uniqueHits,
            int initialCount,
            int duplicatesRemovedCount
    ) {}

    /**
     * Deduplicates candidate hits strictly by verified canonical identity.
     *
     * @param hits raw normalized hits across participating domains
     * @param effectiveTenantId optional trusted server-side tenant context for tenant-scoped boundary validation
     * @return deduplication result containing unique hits and removal statistics
     */
    public DeduplicationResult deduplicate(List<UniversalSearchHitDto> hits, Long effectiveTenantId) {
        if (hits == null || hits.isEmpty()) {
            return new DeduplicationResult(List.of(), 0, 0);
        }

        Map<String, UniversalSearchHitDto> deduplicatedMap = new LinkedHashMap<>();
        int initialCount = 0;
        int duplicatesRemoved = 0;

        for (UniversalSearchHitDto hit : hits) {
            if (hit == null || hit.getCanonicalId() == null || hit.getEntityId() == null || hit.getEntityType() == null) {
                continue;
            }
            initialCount++;

            // Secondary tenant isolation check for tenant-scoped items
            if (effectiveTenantId != null && hit.getMetadata() != null && hit.getMetadata().containsKey("companyId")) {
                Object rawCompanyId = hit.getMetadata().get("companyId");
                if (rawCompanyId instanceof Number n && !Objects.equals(effectiveTenantId, n.longValue())) {
                    log.warn("Filtered out cross-tenant document hit '{}' during deduplication", hit.getCanonicalId());
                    continue;
                }
            }

            String key = hit.getCanonicalId();
            UniversalSearchHitDto existing = deduplicatedMap.get(key);

            if (existing == null) {
                deduplicatedMap.put(key, hit);
            } else {
                duplicatesRemoved++;
                if (shouldReplaceDuplicate(existing, hit)) {
                    deduplicatedMap.put(key, hit);
                }
            }
        }

        List<UniversalSearchHitDto> uniqueList = new ArrayList<>(deduplicatedMap.values());
        return new DeduplicationResult(List.copyOf(uniqueList), initialCount, duplicatesRemoved);
    }

    private boolean shouldReplaceDuplicate(UniversalSearchHitDto existing, UniversalSearchHitDto incoming) {
        if (incoming.getDomainRank() != existing.getDomainRank()) {
            return incoming.getDomainRank() < existing.getDomainRank();
        }
        double existingScore = isValidNonNegativeFinite(existing.getRawScore()) ? existing.getRawScore() : -1.0;
        double incomingScore = isValidNonNegativeFinite(incoming.getRawScore()) ? incoming.getRawScore() : -1.0;
        return incomingScore > existingScore;
    }

    private boolean isValidNonNegativeFinite(Double score) {
        return score != null && Double.isFinite(score) && score >= 0.0d;
    }
}

