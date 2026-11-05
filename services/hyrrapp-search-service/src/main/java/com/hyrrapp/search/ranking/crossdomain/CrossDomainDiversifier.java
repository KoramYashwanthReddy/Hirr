package com.hyrrapp.search.ranking.crossdomain;

import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Deterministic Cross-Domain Search Diversification Engine (Module 29).
 *
 * <p>Invariants:
 * <ul>
 *   <li><b>Preserves Explicit User Intent:</b> Never applies diversification when an explicit
 *       non-relevance sort is requested (e.g. {@code date_desc}, {@code title_asc}, {@code salary_desc})
 *       or when the user searches a single domain ({@code participatingDomainCount <= 1}).</li>
 *   <li><b>Domain Burst Limiting:</b> In multi-domain relevance search, prevents a single domain
 *       from monopolizing consecutive positions (max consecutive hits per domain = 2).</li>
 *   <li><b>Organization Repetition Dampening:</b> In recruitment search, prevents multiple postings
 *       from the identical company/organization from appearing immediately consecutively (max consecutive
 *       hits per organization = 1).</li>
 *   <li><b>Lossless and Fully Deterministic:</b> No items are discarded. Reordering uses a stable,
 *       bounded lookahead buffer. Results are 100% reproducible for identical inputs.</li>
 * </ul>
 */
@Component
public class CrossDomainDiversifier {

    public static final int MAX_CONSECUTIVE_PER_DOMAIN = 2;
    public static final int MAX_CONSECUTIVE_PER_ORGANIZATION = 1;
    public static final int MAX_LOOKAHEAD_WINDOW = 6;

    private final int defaultMaxConsecutivePerDomain;
    private final int defaultMaxConsecutivePerOrganization;
    private final int defaultMaxLookaheadWindow;
    private final com.hyrrapp.search.ranking.config.SearchRankingConfigurationService configurationService;

    public CrossDomainDiversifier() {
        this(MAX_CONSECUTIVE_PER_DOMAIN, MAX_CONSECUTIVE_PER_ORGANIZATION, MAX_LOOKAHEAD_WINDOW, null);
    }

    public CrossDomainDiversifier(int maxConsecutivePerDomain, int maxConsecutivePerOrganization, int maxLookaheadWindow) {
        this(maxConsecutivePerDomain, maxConsecutivePerOrganization, maxLookaheadWindow, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CrossDomainDiversifier(
            @org.springframework.beans.factory.annotation.Autowired(required = false)
            com.hyrrapp.search.ranking.config.SearchRankingConfigurationService configurationService) {
        this(MAX_CONSECUTIVE_PER_DOMAIN, MAX_CONSECUTIVE_PER_ORGANIZATION, MAX_LOOKAHEAD_WINDOW, configurationService);
    }

    public CrossDomainDiversifier(
            int maxConsecutivePerDomain,
            int maxConsecutivePerOrganization,
            int maxLookaheadWindow,
            com.hyrrapp.search.ranking.config.SearchRankingConfigurationService configurationService) {
        this.defaultMaxConsecutivePerDomain = maxConsecutivePerDomain;
        this.defaultMaxConsecutivePerOrganization = maxConsecutivePerOrganization;
        this.defaultMaxLookaheadWindow = maxLookaheadWindow;
        this.configurationService = configurationService;
    }

    public record DiversificationResult(
            List<UniversalSearchHitDto> diversifiedHits,
            boolean applied,
            int reorderedCount,
            String skippedReason
    ) {}

    /**
     * Diversifies a ranked, deduplicated list of universal search hits.
     *
     * @param hits ranked unique hits across participating domains
     * @param sortOption active sort option
     * @param participatingDomainCount number of successfully participating domains
     * @return diversification result
     */
    public DiversificationResult diversify(
            List<UniversalSearchHitDto> hits,
            SearchSortOption sortOption,
            int participatingDomainCount) {

        if (hits == null || hits.isEmpty()) {
            return new DiversificationResult(List.of(), false, 0, "EMPTY_INPUT");
        }

        // 1. Guard: single-domain searches must never be cross-domain diversified
        if (participatingDomainCount <= 1) {
            return new DiversificationResult(hits, false, 0, "SINGLE_DOMAIN_SEARCH");
        }

        // 2. Guard: explicit user-selected sorts (e.g. date_desc, title_asc) must be preserved without diversification override
        if (sortOption != null && !sortOption.isRelevanceSort()) {
            return new DiversificationResult(hits, false, 0, "EXPLICIT_NON_RELEVANCE_SORT");
        }

        // 3. Guard: insufficient items to diversify
        if (hits.size() <= 2) {
            return new DiversificationResult(hits, false, 0, "INSUFFICIENT_ITEMS");
        }

        int maxConsecutivePerDomain = defaultMaxConsecutivePerDomain;
        int maxConsecutivePerOrganization = defaultMaxConsecutivePerOrganization;
        int maxLookaheadWindow = defaultMaxLookaheadWindow;

        if (configurationService != null) {
            com.hyrrapp.search.ranking.SearchRankingProperties.CrossDomainProperties props =
                    configurationService.getCrossDomainProperties();
            if (props != null) {
                maxConsecutivePerDomain = props.getMaxConsecutivePerDomain();
                maxConsecutivePerOrganization = props.getMaxConsecutivePerOrganization();
                maxLookaheadWindow = props.getMaxLookaheadWindow();
            }
        }

        // 4. Apply deterministic greedy diversification with bounded lookahead
        LinkedList<UniversalSearchHitDto> pool = new LinkedList<>(hits);
        List<UniversalSearchHitDto> diversified = new ArrayList<>(hits.size());
        int reorderedCount = 0;

        String lastDomain = null;
        int consecutiveDomainCount = 0;
        String lastOrgKey = null;
        int consecutiveOrgCount = 0;

        while (!pool.isEmpty()) {
            int selectedIdx = -1;
            int searchLimit = Math.min(pool.size(), maxLookaheadWindow);

            for (int i = 0; i < searchLimit; i++) {
                UniversalSearchHitDto candidate = pool.get(i);
                String domain = candidate.getEntityType();
                String orgKey = extractOrganizationKey(candidate);

                boolean domainAllowed = (lastDomain == null)
                        || !Objects.equals(lastDomain, domain)
                        || consecutiveDomainCount < maxConsecutivePerDomain;

                // Organization repetition dampening applies to multiple same-domain postings from the same employer
                boolean orgAllowed = (lastOrgKey == null || orgKey == null || lastDomain == null)
                        || !Objects.equals(lastDomain, domain)
                        || !Objects.equals(lastOrgKey, orgKey)
                        || consecutiveOrgCount < maxConsecutivePerOrganization;

                if (domainAllowed && orgAllowed) {
                    selectedIdx = i;
                    break;
                }
            }

            // Fallback: if all items in lookahead violate constraints, pick head of pool to ensure progress
            if (selectedIdx == -1) {
                selectedIdx = 0;
            }

            if (selectedIdx > 0) {
                reorderedCount++;
            }

            UniversalSearchHitDto chosen = pool.remove(selectedIdx);
            diversified.add(chosen);

            // Update consecutive counters
            String chosenDomain = chosen.getEntityType();
            String chosenOrg = extractOrganizationKey(chosen);
            if (Objects.equals(lastDomain, chosenDomain)) {
                consecutiveDomainCount++;
                if (chosenOrg != null && Objects.equals(lastOrgKey, chosenOrg)) {
                    consecutiveOrgCount++;
                } else {
                    lastOrgKey = chosenOrg;
                    consecutiveOrgCount = (chosenOrg != null) ? 1 : 0;
                }
            } else {
                lastDomain = chosenDomain;
                consecutiveDomainCount = 1;
                lastOrgKey = chosenOrg;
                consecutiveOrgCount = (chosenOrg != null) ? 1 : 0;
            }
        }

        boolean applied = reorderedCount > 0;
        return new DiversificationResult(
                List.copyOf(diversified),
                applied,
                reorderedCount,
                applied ? null : "NO_REORDERING_REQUIRED"
        );
    }

    private String extractOrganizationKey(UniversalSearchHitDto hit) {
        if (hit == null) {
            return null;
        }
        // For jobs: subtitle is company name
        if ("job".equalsIgnoreCase(hit.getEntityType()) && hit.getSubtitle() != null && !hit.getSubtitle().isBlank()) {
            return hit.getSubtitle().trim().toLowerCase(Locale.ROOT);
        }
        // For companies: title is company name
        if ("company".equalsIgnoreCase(hit.getEntityType()) && hit.getTitle() != null && !hit.getTitle().isBlank()) {
            return hit.getTitle().trim().toLowerCase(Locale.ROOT);
        }
        // For documents: check companyId in metadata
        if ("document".equalsIgnoreCase(hit.getEntityType()) && hit.getMetadata() != null && hit.getMetadata().containsKey("companyId")) {
            return "org-id-" + hit.getMetadata().get("companyId");
        }
        return null;
    }
}

