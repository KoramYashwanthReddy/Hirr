package com.hyrrapp.search.retrieval;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.retrieval.SearchFieldDefinition.FieldMappingKind;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Server-controlled catalog of approved OpenSearch searchable fields and {@code _source} fetch allowlists
 * for each supported HUSP domain index family (Module 20).
 *
 * <p>Clients cannot specify or override OpenSearch field paths; all multi-field queries and source
 * projections are resolved exclusively from this catalog.
 */
@Component
public class SearchableFieldCatalog {

    private final Map<SearchEntityType, List<SearchFieldDefinition>> searchableFieldsByEntity =
            new EnumMap<>(SearchEntityType.class);

    private final Map<SearchEntityType, List<SearchFieldDefinition>> analyzedTextFieldsByEntity =
            new EnumMap<>(SearchEntityType.class);

    private final Map<SearchEntityType, List<String>> boostedAnalyzedFieldExpressionsByEntity =
            new EnumMap<>(SearchEntityType.class);

    private final Map<SearchEntityType, List<SearchFieldDefinition>> keywordAndRawFieldsByEntity =
            new EnumMap<>(SearchEntityType.class);

    private final Map<SearchEntityType, List<String>> sourceIncludesByEntity =
            new EnumMap<>(SearchEntityType.class);

    public SearchableFieldCatalog() {
        initializeCatalog();
    }

    private void initializeCatalog() {
        // 1. JOB (hirrapp_jobs_v1 / jobs-index-v1.json)
        searchableFieldsByEntity.put(SearchEntityType.JOB, List.of(
                field(SearchEntityType.JOB, "title", "title", FieldMappingKind.ANALYZED_TEXT, 3.0f, "job_title_analyzer", "PUBLIC"),
                field(SearchEntityType.JOB, "titleRaw", "title.raw", FieldMappingKind.RAW_SUBFIELD, 4.0f, "job_keyword_normalizer", "PUBLIC"),
                field(SearchEntityType.JOB, "skills", "attributes.skills", FieldMappingKind.NORMALIZED_KEYWORD, 3.5f, "job_keyword_normalizer", "PUBLIC"),
                field(SearchEntityType.JOB, "skillsText", "attributes.skillsText", FieldMappingKind.ANALYZED_TEXT, 2.5f, "job_text_analyzer", "PUBLIC"),
                field(SearchEntityType.JOB, "companyName", "attributes.companyName", FieldMappingKind.ANALYZED_TEXT, 2.0f, "job_title_analyzer", "PUBLIC"),
                field(SearchEntityType.JOB, "location", "attributes.location", FieldMappingKind.ANALYZED_TEXT, 1.5f, "job_title_analyzer", "PUBLIC"),
                field(SearchEntityType.JOB, "department", "attributes.department", FieldMappingKind.ANALYZED_TEXT, 1.5f, "job_title_analyzer", "PUBLIC"),
                field(SearchEntityType.JOB, "content", "content", FieldMappingKind.ANALYZED_TEXT, 1.0f, "job_text_analyzer", "PUBLIC")
        ));
        sourceIncludesByEntity.put(SearchEntityType.JOB, List.of(
                "id", "entityType", "sourceId", "companyId", "title", "visibility", "sourceUpdatedAt",
                "attributes.companyName", "attributes.workMode", "attributes.employmentType",
                "attributes.experienceLevel", "attributes.department", "attributes.location",
                "attributes.skills", "attributes.salaryMin", "attributes.salaryMax",
                "attributes.currency", "attributes.easyApply", "attributes.status", "attributes.applicantCount"
        ));

        // 2. CANDIDATE (hirrapp_candidates_v1 / candidates-index-v1.json)
        searchableFieldsByEntity.put(SearchEntityType.CANDIDATE, List.of(
                field(SearchEntityType.CANDIDATE, "fullName", "title", FieldMappingKind.ANALYZED_TEXT, 3.0f, "candidate_name_analyzer", "RECRUITER_VISIBLE"),
                field(SearchEntityType.CANDIDATE, "fullNameRaw", "title.raw", FieldMappingKind.RAW_SUBFIELD, 4.0f, "candidate_keyword_normalizer", "RECRUITER_VISIBLE"),
                field(SearchEntityType.CANDIDATE, "headline", "attributes.headline", FieldMappingKind.ANALYZED_TEXT, 2.5f, "candidate_text_analyzer", "RECRUITER_VISIBLE"),
                field(SearchEntityType.CANDIDATE, "skills", "attributes.skills", FieldMappingKind.NORMALIZED_KEYWORD, 3.5f, "candidate_keyword_normalizer", "RECRUITER_VISIBLE"),
                field(SearchEntityType.CANDIDATE, "skillsText", "attributes.skillsText", FieldMappingKind.ANALYZED_TEXT, 2.5f, "candidate_text_analyzer", "RECRUITER_VISIBLE"),
                field(SearchEntityType.CANDIDATE, "currentCompany", "attributes.currentCompany", FieldMappingKind.ANALYZED_TEXT, 1.5f, "candidate_name_analyzer", "RECRUITER_VISIBLE"),
                field(SearchEntityType.CANDIDATE, "location", "attributes.location", FieldMappingKind.ANALYZED_TEXT, 1.5f, "candidate_name_analyzer", "RECRUITER_VISIBLE"),
                field(SearchEntityType.CANDIDATE, "content", "content", FieldMappingKind.ANALYZED_TEXT, 1.0f, "candidate_text_analyzer", "RECRUITER_VISIBLE")
        ));
        sourceIncludesByEntity.put(SearchEntityType.CANDIDATE, List.of(
                "id", "entityType", "sourceId", "title", "visibility", "sourceUpdatedAt",
                "attributes.userId", "attributes.headline", "attributes.location", "attributes.skills",
                "attributes.experienceYears", "attributes.currentCompany", "attributes.avatarUrl",
                "attributes.publicProfile", "attributes.searchable"
        ));

        // 3. COMPANY (hirrapp_companies_v1 / companies-index-v1.json)
        searchableFieldsByEntity.put(SearchEntityType.COMPANY, List.of(
                field(SearchEntityType.COMPANY, "name", "title", FieldMappingKind.ANALYZED_TEXT, 3.5f, "company_name_analyzer", "PUBLIC"),
                field(SearchEntityType.COMPANY, "nameRaw", "title.raw", FieldMappingKind.RAW_SUBFIELD, 4.5f, "company_keyword_normalizer", "PUBLIC"),
                field(SearchEntityType.COMPANY, "industry", "attributes.industry", FieldMappingKind.NORMALIZED_KEYWORD, 2.5f, "company_keyword_normalizer", "PUBLIC"),
                field(SearchEntityType.COMPANY, "location", "attributes.location", FieldMappingKind.ANALYZED_TEXT, 1.5f, "company_name_analyzer", "PUBLIC"),
                field(SearchEntityType.COMPANY, "content", "content", FieldMappingKind.ANALYZED_TEXT, 1.0f, "company_text_analyzer", "PUBLIC")
        ));
        sourceIncludesByEntity.put(SearchEntityType.COMPANY, List.of(
                "id", "entityType", "sourceId", "companyId", "title", "content", "visibility", "sourceUpdatedAt",
                "attributes.industry", "attributes.location", "attributes.website", "attributes.sizeRange",
                "attributes.logoUrl", "attributes.activeJobsCount", "attributes.verified", "attributes.status"
        ));

        // 4. DOCUMENT (hirrapp_documents_v1 / documents-index-v1.json)
        searchableFieldsByEntity.put(SearchEntityType.DOCUMENT, List.of(
                field(SearchEntityType.DOCUMENT, "title", "title", FieldMappingKind.ANALYZED_TEXT, 3.0f, "document_name_analyzer", "TENANT_RESTRICTED"),
                field(SearchEntityType.DOCUMENT, "titleRaw", "title.raw", FieldMappingKind.RAW_SUBFIELD, 4.0f, "document_keyword_normalizer", "TENANT_RESTRICTED"),
                field(SearchEntityType.DOCUMENT, "originalFilename", "attributes.originalFilename", FieldMappingKind.ANALYZED_TEXT, 2.5f, "document_name_analyzer", "TENANT_RESTRICTED"),
                field(SearchEntityType.DOCUMENT, "originalFilenameRaw", "attributes.originalFilename.raw", FieldMappingKind.RAW_SUBFIELD, 3.0f, "document_keyword_normalizer", "TENANT_RESTRICTED"),
                field(SearchEntityType.DOCUMENT, "documentCategory", "attributes.documentCategory", FieldMappingKind.NORMALIZED_KEYWORD, 2.0f, "document_keyword_normalizer", "TENANT_RESTRICTED"),
                field(SearchEntityType.DOCUMENT, "content", "content", FieldMappingKind.ANALYZED_TEXT, 1.0f, "document_text_analyzer", "TENANT_RESTRICTED")
        ));
        // Explicitly excludes attributes.fileChecksum and attributes.ownerId from public/tenant DTO projection
        sourceIncludesByEntity.put(SearchEntityType.DOCUMENT, List.of(
                "id", "entityType", "sourceId", "companyId", "title", "visibility", "sourceUpdatedAt",
                "attributes.documentCategory", "attributes.originalFilename", "attributes.mimeType",
                "attributes.fileSize", "attributes.verificationStatus", "attributes.candidateId",
                "attributes.applicationId", "attributes.isActive", "attributes.isPublic"
        ));

        // Pre-compute immutable field partitions and boosted multi_match field expressions at startup (Module 24)
        for (Map.Entry<SearchEntityType, List<SearchFieldDefinition>> entry : searchableFieldsByEntity.entrySet()) {
            SearchEntityType type = entry.getKey();
            List<SearchFieldDefinition> allFields = entry.getValue();

            List<SearchFieldDefinition> analyzed = allFields.stream()
                    .filter(f -> f.getMappingKind() == FieldMappingKind.ANALYZED_TEXT)
                    .toList();
            analyzedTextFieldsByEntity.put(type, analyzed);
            boostedAnalyzedFieldExpressionsByEntity.put(type, analyzed.stream()
                    .map(SearchFieldDefinition::toBoostedFieldExpression)
                    .toList());

            List<SearchFieldDefinition> kwAndRaw = allFields.stream()
                    .filter(f -> f.getMappingKind() == FieldMappingKind.NORMALIZED_KEYWORD
                            || f.getMappingKind() == FieldMappingKind.RAW_SUBFIELD)
                    .toList();
            keywordAndRawFieldsByEntity.put(type, kwAndRaw);
        }
    }

    public boolean isSupportedForRetrieval(SearchEntityType entityType) {
        return entityType != null && searchableFieldsByEntity.containsKey(entityType);
    }

    public List<SearchFieldDefinition> getSearchableFields(SearchEntityType entityType) {
        List<SearchFieldDefinition> fields = searchableFieldsByEntity.get(entityType);
        if (fields == null || fields.isEmpty()) {
            throw new IllegalArgumentException("No approved OpenSearch field catalog registered for entity type: " + entityType);
        }
        return Collections.unmodifiableList(fields);
    }

    public List<SearchFieldDefinition> getAnalyzedTextFields(SearchEntityType entityType) {
        List<SearchFieldDefinition> fields = analyzedTextFieldsByEntity.get(entityType);
        if (fields == null) {
            throw new IllegalArgumentException("No approved OpenSearch field catalog registered for entity type: " + entityType);
        }
        return fields;
    }

    public List<String> getBoostedAnalyzedFieldExpressions(SearchEntityType entityType) {
        List<String> expressions = boostedAnalyzedFieldExpressionsByEntity.get(entityType);
        if (expressions == null) {
            throw new IllegalArgumentException("No approved OpenSearch field catalog registered for entity type: " + entityType);
        }
        return expressions;
    }

    public List<SearchFieldDefinition> getKeywordAndRawFields(SearchEntityType entityType) {
        List<SearchFieldDefinition> fields = keywordAndRawFieldsByEntity.get(entityType);
        if (fields == null) {
            throw new IllegalArgumentException("No approved OpenSearch field catalog registered for entity type: " + entityType);
        }
        return fields;
    }

    public List<String> getSourceIncludes(SearchEntityType entityType) {
        List<String> includes = sourceIncludesByEntity.get(entityType);
        if (includes == null || includes.isEmpty()) {
            throw new IllegalArgumentException("No approved _source include list registered for entity type: " + entityType);
        }
        return Collections.unmodifiableList(includes);
    }

    private static SearchFieldDefinition field(
            SearchEntityType entityType,
            String logicalName,
            String openSearchFieldPath,
            FieldMappingKind mappingKind,
            float boost,
            String analyzerOrNormalizer,
            String privacyClassification) {
        return SearchFieldDefinition.builder()
                .entityType(entityType)
                .logicalName(logicalName)
                .openSearchFieldPath(openSearchFieldPath)
                .mappingKind(mappingKind)
                .boost(boost)
                .analyzerOrNormalizer(analyzerOrNormalizer)
                .privacyClassification(privacyClassification)
                .build();
    }
}

