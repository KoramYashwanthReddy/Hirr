package com.hyrrapp.search.navigation;

import com.hyrrapp.search.document.SearchEntityType;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Server-controlled allowlist of sort options and deterministic tie-breaking rules for HUSP (Module 22).
 *
 * <p>Every sort option maps to a verified sortable OpenSearch field (`_score`, `sourceUpdatedAt`,
 * `title.raw`, `attributes.salaryMax`, `attributes.salaryMin`, `attributes.applicantCount`,
 * `attributes.experienceYears`, `attributes.activeJobsCount`, `attributes.fileSize`) and uses
 * {@code id ASC} as the mandatory deterministic tie-breaker.
 */
@Component
public class SearchSortRegistry {

    private static final Set<SearchEntityType> ALL_RETRIEVABLE_ENTITIES = Set.of(
            SearchEntityType.JOB,
            SearchEntityType.COMPANY,
            SearchEntityType.CANDIDATE,
            SearchEntityType.DOCUMENT
    );

    private final Map<String, SearchSortOption> optionsByAlias;
    private final List<SearchSortOption> allCanonicalOptions;

    public SearchSortRegistry() {
        List<SearchSortOption> options = List.of(
                SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .acceptedAliases(Set.of("relevance", "relevance_desc", "score", "default"))
                        .applicableEntityTypes(ALL_RETRIEVABLE_ENTITIES)
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("date_desc")
                        .acceptedAliases(Set.of("date_desc", "recent", "newest", "date", "createdat", "updatedat"))
                        .applicableEntityTypes(ALL_RETRIEVABLE_ENTITIES)
                        .openSearchFieldPath("sourceUpdatedAt")
                        .direction("DESC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("date_asc")
                        .acceptedAliases(Set.of("date_asc", "oldest", "createdat_asc", "updatedat_asc"))
                        .applicableEntityTypes(ALL_RETRIEVABLE_ENTITIES)
                        .openSearchFieldPath("sourceUpdatedAt")
                        .direction("ASC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("title_asc")
                        .acceptedAliases(Set.of("title_asc", "name", "name_asc", "title"))
                        .applicableEntityTypes(ALL_RETRIEVABLE_ENTITIES)
                        .openSearchFieldPath("title.raw")
                        .direction("ASC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("title_desc")
                        .acceptedAliases(Set.of("title_desc", "name_desc"))
                        .applicableEntityTypes(ALL_RETRIEVABLE_ENTITIES)
                        .openSearchFieldPath("title.raw")
                        .direction("DESC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("salary_desc")
                        .acceptedAliases(Set.of("salary_desc", "salary_high"))
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.salaryMax")
                        .direction("DESC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("salary_asc")
                        .acceptedAliases(Set.of("salary_asc", "salary_low"))
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.salaryMin")
                        .direction("ASC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("applicants_desc")
                        .acceptedAliases(Set.of("applicants_desc", "applicantcount"))
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.applicantCount")
                        .direction("DESC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("experience_desc")
                        .acceptedAliases(Set.of("experience_desc", "experienceyears"))
                        .applicableEntityTypes(Set.of(SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.experienceYears")
                        .direction("DESC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("experience_asc")
                        .acceptedAliases(Set.of("experience_asc"))
                        .applicableEntityTypes(Set.of(SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.experienceYears")
                        .direction("ASC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("active_jobs_desc")
                        .acceptedAliases(Set.of("active_jobs_desc", "activejobscount"))
                        .applicableEntityTypes(Set.of(SearchEntityType.COMPANY))
                        .openSearchFieldPath("attributes.activeJobsCount")
                        .direction("DESC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("file_size_desc")
                        .acceptedAliases(Set.of("file_size_desc", "filesize"))
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.fileSize")
                        .direction("DESC")
                        .missingPolicy("_last")
                        .build(),
                SearchSortOption.builder()
                        .canonicalKey("file_size_asc")
                        .acceptedAliases(Set.of("file_size_asc"))
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.fileSize")
                        .direction("ASC")
                        .missingPolicy("_last")
                        .build()
        );

        Map<String, SearchSortOption> map = new LinkedHashMap<>();
        for (SearchSortOption opt : options) {
            for (String alias : opt.getAcceptedAliases()) {
                map.put(alias.toLowerCase(Locale.ROOT), opt);
            }
        }
        this.optionsByAlias = Collections.unmodifiableMap(map);
        this.allCanonicalOptions = List.copyOf(options);
    }

    public Optional<SearchSortOption> resolve(String rawSortKey) {
        if (rawSortKey == null || rawSortKey.isBlank()) {
            return Optional.of(optionsByAlias.get("relevance"));
        }
        String normalized = rawSortKey.trim().toLowerCase(Locale.ROOT);
        // Reject comma-separated or multi-field client sort strings
        if (normalized.contains(",") || normalized.contains(";") || normalized.contains(":")) {
            return Optional.empty();
        }
        return Optional.ofNullable(optionsByAlias.get(normalized));
    }

    public boolean isSupportedForAllEntities(SearchSortOption option, Collection<SearchEntityType> entityTypes) {
        if (option == null || entityTypes == null || entityTypes.isEmpty()) {
            return false;
        }
        for (SearchEntityType type : entityTypes) {
            if (!option.supportsEntity(type)) {
                return false;
            }
        }
        return true;
    }

    public List<SearchSortOption> getAllCanonicalOptions() {
        return allCanonicalOptions;
    }
}

