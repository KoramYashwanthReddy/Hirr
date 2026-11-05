package com.hyrrapp.search.orchestration;

import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainResultProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Normalizes domain-specific search result DTOs into {@link UniversalSearchHitDto} and blends
 * multi-domain results using a deterministic, deduplicated strategy (Module 23).
 *
 * <p>Guarantees:
 * <ul>
 *   <li>Identity-based deduplication occurs strictly on {@code canonicalId} ({@code entityType:entityId});
 *       distinct entities with identical titles or cross-domain entities are never collapsed.</li>
 *   <li>Stored untrusted markup tags ({@code <script>}, {@code <...>}) are stripped from display fields.</li>
 *   <li>Because raw BM25 scores across separate index families are not directly comparable, relevance
 *       blending uses deterministic intra-domain rank interleaving ({@code domainRank ASC},
 *       {@code domainPriority ASC}, {@code canonicalId ASC}), while shared field sorts ({@code title_asc},
 *       {@code title_desc}, {@code date_desc}, {@code date_asc}) order across domains by that shared field
 *       with {@code domainPriority ASC} and {@code canonicalId ASC} tie-breakers.</li>
 * </ul>
 */
@Component
public class UniversalResultBlender {

    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]*>");
    private static final int MAX_SUMMARY_LENGTH = 240;

    private final CrossDomainResultProcessor crossDomainProcessor;

    @Autowired
    public UniversalResultBlender(CrossDomainResultProcessor crossDomainProcessor) {
        this.crossDomainProcessor = crossDomainProcessor != null ? crossDomainProcessor : new CrossDomainResultProcessor();
    }

    public UniversalResultBlender() {
        this(new CrossDomainResultProcessor());
    }

    public static int domainPriorityFor(SearchEntityType entityType) {
        if (entityType == null) {
            return 99;
        }
        return switch (entityType) {
            case JOB -> 1;
            case COMPANY -> 2;
            case CANDIDATE -> 3;
            case DOCUMENT -> 4;
            case RECRUITMENT_CONTENT -> 5;
        };
    }

    /**
     * Maps a single domain's result list into normalized {@link UniversalSearchHitDto} items.
     */
    public List<UniversalSearchHitDto> normalizeDomainItems(SearchEntityType entityType, List<?> rawItems) {
        if (entityType == null || rawItems == null || rawItems.isEmpty()) {
            return List.of();
        }

        List<UniversalSearchHitDto> normalized = new ArrayList<>(rawItems.size());
        int rank = 0;

        for (Object item : rawItems) {
            UniversalSearchHitDto hit = switch (entityType) {
                case JOB -> (item instanceof JobSearchResultDto j) ? mapJob(j, rank) : null;
                case COMPANY -> (item instanceof CompanySearchResultDto c) ? mapCompany(c, rank) : null;
                case CANDIDATE -> (item instanceof CandidateSearchResultDto c) ? mapCandidate(c, rank) : null;
                case DOCUMENT -> (item instanceof DocumentSearchResultDto d) ? mapDocument(d, rank) : null;
                default -> null;
            };
            if (hit != null && hit.getCanonicalId() != null) {
                normalized.add(hit);
                rank++;
            }
        }
        return List.copyOf(normalized);
    }

    /**
     * Deduplicates by {@code canonicalId} and deterministically blends normalized hits across participating domains.
     *
     * <p>The final order is completely independent of the order in which domains were executed or passed in.
     */
    public List<UniversalSearchHitDto> deduplicateAndBlend(
            List<UniversalSearchHitDto> allHits,
            SearchSortOption sortOption,
            int maxBlendedResults) {
        return processCrossDomainResults(allHits, sortOption, maxBlendedResults, 4, null).blendedHits();
    }

    /**
     * Executes the full cross-domain deduplication, ordering, and diversification pipeline (Module 29).
     */
    public CrossDomainResultProcessor.ProcessingResult processCrossDomainResults(
            List<UniversalSearchHitDto> allHits,
            SearchSortOption sortOption,
            int maxBlendedResults,
            int participatingDomainCount,
            Long effectiveTenantId) {
        return crossDomainProcessor.process(
                allHits,
                sortOption,
                maxBlendedResults,
                participatingDomainCount,
                effectiveTenantId
        );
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

    private Comparator<UniversalSearchHitDto> buildBlendComparator(SearchSortOption sortOption) {
        Comparator<UniversalSearchHitDto> tieBreakers = Comparator
                .comparingInt(UniversalSearchHitDto::getDomainPriority)
                .thenComparingInt(UniversalSearchHitDto::getDomainRank)
                .thenComparing(h -> h.getCanonicalId() != null ? h.getCanonicalId() : "");

        String sortKey = sortOption != null ? sortOption.getCanonicalKey() : "relevance";

        return switch (sortKey) {
            case "title_asc" -> Comparator.comparing(
                    (UniversalSearchHitDto h) -> h.getTitle() != null ? h.getTitle().toLowerCase(Locale.ROOT) : "\uffff"
            ).thenComparing(tieBreakers);
            case "title_desc" -> Comparator.comparing(
                    (UniversalSearchHitDto h) -> h.getTitle() != null ? h.getTitle().toLowerCase(Locale.ROOT) : ""
            ).reversed().thenComparing(tieBreakers);
            case "date_desc" -> Comparator.comparing(
                    (UniversalSearchHitDto h) -> h.getTimestamp() != null ? h.getTimestamp() : LocalDateTime.MIN
            ).reversed().thenComparing(tieBreakers);
            case "date_asc" -> Comparator.comparing(
                    (UniversalSearchHitDto h) -> h.getTimestamp() != null ? h.getTimestamp() : LocalDateTime.MAX
            ).thenComparing(tieBreakers);
            default ->
                // Deterministic Rank-Priority Interleaving:
                // Interleaves rank 0 from each domain in canonical priority order (JOB -> COMPANY -> CANDIDATE -> DOCUMENT),
                // then rank 1, rank 2, etc., with canonicalId ASC as the final tie-breaker.
                Comparator.comparingInt(UniversalSearchHitDto::getDomainRank)
                        .thenComparingInt(UniversalSearchHitDto::getDomainPriority)
                        .thenComparing(h -> h.getCanonicalId() != null ? h.getCanonicalId() : "");
        };
    }

    private UniversalSearchHitDto mapJob(JobSearchResultDto job, int rank) {
        if (job == null || job.getId() == null || job.getId() <= 0) {
            return null;
        }
        String canonicalId = SearchDocumentId.of(SearchEntityType.JOB, job.getId()).getValue();
        Map<String, Object> meta = new LinkedHashMap<>();
        putIfPresent(meta, "workMode", job.getWorkMode());
        putIfPresent(meta, "employmentType", job.getEmploymentType());
        putIfPresent(meta, "experienceLevel", job.getExperienceLevel());
        putIfPresent(meta, "salaryMin", job.getSalaryMin());
        putIfPresent(meta, "salaryMax", job.getSalaryMax());
        putIfPresent(meta, "currency", job.getCurrency());
        putIfPresent(meta, "easyApply", job.getEasyApply());

        return UniversalSearchHitDto.builder()
                .canonicalId(canonicalId)
                .entityType(SearchEntityType.JOB.getCode())
                .entityId(job.getId())
                .title(sanitizeDisplayString(job.getTitle()))
                .subtitle(sanitizeDisplayString(job.getCompanyName()))
                .summary(truncateSummary(sanitizeDisplayString(job.getDescription())))
                .location(sanitizeDisplayString(job.getLocation()))
                .navigationPath("/jobs/" + job.getId())
                .domainRank(rank)
                .domainPriority(domainPriorityFor(SearchEntityType.JOB))
                .rawScore(job.getScore())
                .timestamp(job.getPostedAt())
                .metadata(meta)
                .build();
    }

    private UniversalSearchHitDto mapCompany(CompanySearchResultDto company, int rank) {
        if (company == null || company.getId() == null || company.getId() <= 0) {
            return null;
        }
        String canonicalId = SearchDocumentId.of(SearchEntityType.COMPANY, company.getId()).getValue();
        Map<String, Object> meta = new LinkedHashMap<>();
        putIfPresent(meta, "industry", company.getIndustry());
        putIfPresent(meta, "sizeRange", company.getSizeRange());
        putIfPresent(meta, "activeJobsCount", company.getActiveJobsCount());
        putIfPresent(meta, "verified", company.getVerified());

        return UniversalSearchHitDto.builder()
                .canonicalId(canonicalId)
                .entityType(SearchEntityType.COMPANY.getCode())
                .entityId(company.getId())
                .title(sanitizeDisplayString(company.getName()))
                .subtitle(sanitizeDisplayString(company.getIndustry()))
                .summary(truncateSummary(sanitizeDisplayString(company.getDescription())))
                .location(sanitizeDisplayString(company.getLocation()))
                .navigationPath("/companies/" + company.getId())
                .domainRank(rank)
                .domainPriority(domainPriorityFor(SearchEntityType.COMPANY))
                .rawScore(company.getScore())
                .metadata(meta)
                .build();
    }

    private UniversalSearchHitDto mapCandidate(CandidateSearchResultDto candidate, int rank) {
        if (candidate == null || candidate.getId() == null || candidate.getId() <= 0) {
            return null;
        }
        String canonicalId = SearchDocumentId.of(SearchEntityType.CANDIDATE, candidate.getId()).getValue();
        Map<String, Object> meta = new LinkedHashMap<>();
        putIfPresent(meta, "experienceYears", candidate.getExperienceYears());
        putIfPresent(meta, "currentCompany", sanitizeDisplayString(candidate.getCurrentCompany()));
        if (candidate.getSkills() != null && !candidate.getSkills().isEmpty()) {
            meta.put("skills", candidate.getSkills());
        }

        return UniversalSearchHitDto.builder()
                .canonicalId(canonicalId)
                .entityType(SearchEntityType.CANDIDATE.getCode())
                .entityId(candidate.getId())
                .title(sanitizeDisplayString(candidate.getFullName()))
                .subtitle(sanitizeDisplayString(candidate.getHeadline()))
                .location(sanitizeDisplayString(candidate.getLocation()))
                .navigationPath("/candidates/" + candidate.getId())
                .domainRank(rank)
                .domainPriority(domainPriorityFor(SearchEntityType.CANDIDATE))
                .rawScore(candidate.getScore())
                .metadata(meta)
                .build();
    }

    private UniversalSearchHitDto mapDocument(DocumentSearchResultDto doc, int rank) {
        if (doc == null || doc.getId() == null || doc.getId() <= 0) {
            return null;
        }
        String canonicalId = SearchDocumentId.of(SearchEntityType.DOCUMENT, doc.getId()).getValue();
        Map<String, Object> meta = new LinkedHashMap<>();
        putIfPresent(meta, "documentCategory", doc.getDocumentCategory());
        putIfPresent(meta, "mimeType", doc.getMimeType());
        putIfPresent(meta, "fileSize", doc.getFileSize());
        putIfPresent(meta, "verificationStatus", doc.getVerificationStatus());
        putIfPresent(meta, "companyId", doc.getCompanyId());

        return UniversalSearchHitDto.builder()
                .canonicalId(canonicalId)
                .entityType(SearchEntityType.DOCUMENT.getCode())
                .entityId(doc.getId())
                .title(sanitizeDisplayString(doc.getTitle()))
                .subtitle(sanitizeDisplayString(doc.getDocumentCategory()))
                .navigationPath("/documents/" + doc.getId())
                .domainRank(rank)
                .domainPriority(domainPriorityFor(SearchEntityType.DOCUMENT))
                .rawScore(doc.getScore())
                .timestamp(doc.getUpdatedAt())
                .metadata(meta)
                .build();
    }

    private void putIfPresent(Map<String, Object> map, String key, Object val) {
        if (val != null) {
            map.put(key, val);
        }
    }

    /**
     * Strips HTML/script markup tags from untrusted stored text so it can never execute in frontend markup.
     */
    String sanitizeDisplayString(String raw) {
        if (raw == null) {
            return null;
        }
        String stripped = HTML_TAG_PATTERN.matcher(raw).replaceAll(" ").replaceAll("\\s+", " ").trim();
        return stripped.isEmpty() ? null : stripped;
    }

    private String truncateSummary(String text) {
        if (text == null || text.length() <= MAX_SUMMARY_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_SUMMARY_LENGTH).trim() + "...";
    }
}
