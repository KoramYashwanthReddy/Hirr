package com.hyrrapp.search.navigation;

import com.hyrrapp.search.api.SearchFilterOperator;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.navigation.SearchFilterFieldDefinition.FilterValueType;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Server-controlled allowlist of structured filter fields, value types, and operators for HUSP (Module 22).
 *
 * <p>All filter paths correspond strictly to verified fields in the canonical OpenSearch index mappings
 * ({@code jobs-index-v1.json}, {@code candidates-index-v1.json}, {@code companies-index-v1.json},
 * {@code documents-index-v1.json}).
 */
@Component
public class SearchFilterFieldRegistry {

    private static final Set<String> ALLOWED_WORK_MODES = Set.of("REMOTE", "HYBRID", "ON_SITE");
    private static final Set<String> ALLOWED_EMPLOYMENT_TYPES = Set.of("FULL_TIME", "PART_TIME", "CONTRACT", "INTERNSHIP");
    private static final Set<String> ALLOWED_EXPERIENCE_LEVELS = Set.of("ENTRY", "MID", "MID_LEVEL", "SENIOR", "LEAD", "EXECUTIVE");
    private static final Set<String> ALLOWED_ACTIVE_STATUSES = Set.of("ACTIVE");

    private final Map<String, SearchFilterFieldDefinition> definitionsByPublicField;

    public SearchFilterFieldRegistry() {
        List<SearchFilterFieldDefinition> defs = List.of(
                SearchFilterFieldDefinition.builder()
                        .publicField("workMode")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.workMode")
                        .valueType(FilterValueType.KEYWORD_ENUM)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .allowedEnumValues(ALLOWED_WORK_MODES)
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("employmentType")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.employmentType")
                        .valueType(FilterValueType.KEYWORD_ENUM)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .allowedEnumValues(ALLOWED_EMPLOYMENT_TYPES)
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("experienceLevel")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.experienceLevel")
                        .valueType(FilterValueType.KEYWORD_ENUM)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .allowedEnumValues(ALLOWED_EXPERIENCE_LEVELS)
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("location")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.COMPANY, SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.location")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("department")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.department")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("skills")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.skills")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("company")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.companyName")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("companyId")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("companyId")
                        .valueType(FilterValueType.LONG_ID)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .lowercaseKeywordInOpenSearch(false)
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("salaryMin")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.salaryMax")
                        .valueType(FilterValueType.INTEGER)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.GTE, SearchFilterOperator.LTE))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("salaryMax")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.salaryMin")
                        .valueType(FilterValueType.INTEGER)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.GTE, SearchFilterOperator.LTE))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("easyApply")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.easyApply")
                        .valueType(FilterValueType.BOOLEAN)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("status")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.COMPANY))
                        .openSearchFieldPath("attributes.status")
                        .valueType(FilterValueType.KEYWORD_ENUM)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ))
                        .allowedEnumValues(ALLOWED_ACTIVE_STATUSES)
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("industry")
                        .applicableEntityTypes(Set.of(SearchEntityType.COMPANY))
                        .openSearchFieldPath("attributes.industry")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("sizeRange")
                        .applicableEntityTypes(Set.of(SearchEntityType.COMPANY))
                        .openSearchFieldPath("attributes.sizeRange")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("verified")
                        .applicableEntityTypes(Set.of(SearchEntityType.COMPANY))
                        .openSearchFieldPath("attributes.verified")
                        .valueType(FilterValueType.BOOLEAN)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("experienceYears")
                        .applicableEntityTypes(Set.of(SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.experienceYears")
                        .valueType(FilterValueType.INTEGER)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.GTE, SearchFilterOperator.LTE))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("publicProfile")
                        .applicableEntityTypes(Set.of(SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.publicProfile")
                        .valueType(FilterValueType.BOOLEAN)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("searchable")
                        .applicableEntityTypes(Set.of(SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.searchable")
                        .valueType(FilterValueType.BOOLEAN)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("documentCategory")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.documentCategory")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("verificationStatus")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.verificationStatus")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("mimeType")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.mimeType")
                        .valueType(FilterValueType.STRING)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("candidateId")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.candidateId")
                        .valueType(FilterValueType.LONG_ID)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("applicationId")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.applicationId")
                        .valueType(FilterValueType.LONG_ID)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ, SearchFilterOperator.IN))
                        .build(),
                SearchFilterFieldDefinition.builder()
                        .publicField("isActive")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.isActive")
                        .valueType(FilterValueType.BOOLEAN)
                        .allowedOperators(Set.of(SearchFilterOperator.EQ))
                        .build()
        );

        Map<String, SearchFilterFieldDefinition> map = new LinkedHashMap<>();
        for (SearchFilterFieldDefinition def : defs) {
            map.put(def.getPublicField(), def);
        }
        this.definitionsByPublicField = Collections.unmodifiableMap(map);
    }

    public Optional<SearchFilterFieldDefinition> findByPublicField(String publicField) {
        if (publicField == null || publicField.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(definitionsByPublicField.get(publicField.trim()));
    }

    public boolean isSupportedForAnyEntity(SearchFilterFieldDefinition def, Collection<SearchEntityType> entityTypes) {
        if (def == null || entityTypes == null || entityTypes.isEmpty()) {
            return false;
        }
        for (SearchEntityType type : entityTypes) {
            if (def.supportsEntity(type)) {
                return true;
            }
        }
        return false;
    }

    public Collection<SearchFilterFieldDefinition> getAllDefinitions() {
        return definitionsByPublicField.values();
    }
}

