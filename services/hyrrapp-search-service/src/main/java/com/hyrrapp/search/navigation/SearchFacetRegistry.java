package com.hyrrapp.search.navigation;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.navigation.SearchFacetDefinition.FacetPrivacyClassification;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Server-controlled registry of approved categorical facets and bucket limits for HUSP (Module 22).
 *
 * <p>Sensitive or high-cardinality identifier attributes ({@code ownerId}, {@code fileChecksum},
 * {@code userId}, {@code candidateId}, {@code applicationId}) are strictly excluded from faceting.
 */
@Component
public class SearchFacetRegistry {

    public static final int MAX_REQUESTED_FACETS = 10;
    public static final int MAX_BUCKETS_PER_FACET = 20;

    private final Map<String, SearchFacetDefinition> facetsByPublicKey;
    private final Map<SearchEntityType, List<SearchFacetDefinition>> facetsByEntity;

    public SearchFacetRegistry() {
        List<SearchFacetDefinition> defs = List.of(
                SearchFacetDefinition.builder()
                        .publicFacetKey("workMode")
                        .displayLabel("Work Mode")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.workMode")
                        .maxBuckets(10)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .uppercaseBucketKeys(true)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("employmentType")
                        .displayLabel("Employment Type")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.employmentType")
                        .maxBuckets(10)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .uppercaseBucketKeys(true)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("experienceLevel")
                        .displayLabel("Experience Level")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.experienceLevel")
                        .maxBuckets(10)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .uppercaseBucketKeys(true)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("location")
                        .displayLabel("Location")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.COMPANY, SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.location.raw")
                        .maxBuckets(15)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("department")
                        .displayLabel("Department")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.department.raw")
                        .maxBuckets(15)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("company")
                        .displayLabel("Company")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB))
                        .openSearchFieldPath("attributes.companyName.raw")
                        .maxBuckets(15)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("skills")
                        .displayLabel("Skills")
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.CANDIDATE))
                        .openSearchFieldPath("attributes.skills")
                        .maxBuckets(20)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("industry")
                        .displayLabel("Industry")
                        .applicableEntityTypes(Set.of(SearchEntityType.COMPANY))
                        .openSearchFieldPath("attributes.industry")
                        .maxBuckets(15)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("sizeRange")
                        .displayLabel("Company Size")
                        .applicableEntityTypes(Set.of(SearchEntityType.COMPANY))
                        .openSearchFieldPath("attributes.sizeRange")
                        .maxBuckets(10)
                        .privacyClassification(FacetPrivacyClassification.PUBLIC)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("documentCategory")
                        .displayLabel("Document Category")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.documentCategory")
                        .maxBuckets(10)
                        .privacyClassification(FacetPrivacyClassification.TENANT_RESTRICTED)
                        .uppercaseBucketKeys(true)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("verificationStatus")
                        .displayLabel("Verification Status")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.verificationStatus")
                        .maxBuckets(10)
                        .privacyClassification(FacetPrivacyClassification.TENANT_RESTRICTED)
                        .uppercaseBucketKeys(true)
                        .build(),
                SearchFacetDefinition.builder()
                        .publicFacetKey("mimeType")
                        .displayLabel("MIME Type")
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT))
                        .openSearchFieldPath("attributes.mimeType")
                        .maxBuckets(10)
                        .privacyClassification(FacetPrivacyClassification.TENANT_RESTRICTED)
                        .build()
        );

        Map<String, SearchFacetDefinition> keyMap = new LinkedHashMap<>();
        for (SearchFacetDefinition def : defs) {
            keyMap.put(def.getPublicFacetKey(), def);
        }
        this.facetsByPublicKey = Collections.unmodifiableMap(keyMap);

        Map<SearchEntityType, List<SearchFacetDefinition>> entityMap = new EnumMap<>(SearchEntityType.class);
        for (SearchEntityType entityType : SearchEntityType.values()) {
            List<SearchFacetDefinition> entityFacets = defs.stream()
                    .filter(d -> d.supportsEntity(entityType))
                    .toList();
            entityMap.put(entityType, entityFacets);
        }
        this.facetsByEntity = Collections.unmodifiableMap(entityMap);
    }

    public Optional<SearchFacetDefinition> findByPublicKey(String publicKey) {
        if (publicKey == null || publicKey.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(facetsByPublicKey.get(publicKey.trim()));
    }

    public boolean isSupportedForAnyEntity(SearchFacetDefinition def, Collection<SearchEntityType> entityTypes) {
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

    public List<SearchFacetDefinition> getFacetsForEntity(SearchEntityType entityType, Collection<String> requestedFacetKeys) {
        if (entityType == null || requestedFacetKeys == null || requestedFacetKeys.isEmpty()) {
            return List.of();
        }
        return requestedFacetKeys.stream()
                .map(facetsByPublicKey::get)
                .filter(def -> def != null && def.supportsEntity(entityType))
                .toList();
    }

    public Collection<SearchFacetDefinition> getAllDefinitions() {
        return facetsByPublicKey.values();
    }
}

