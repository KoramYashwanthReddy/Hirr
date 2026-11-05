package com.hyrrapp.search.document;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe canonical entity registry defining the searchable entity types,
 * field capabilities, and authoritative sources supported by HUSP.
 */
@Slf4j
@Component
public class SearchEntityRegistry {

    private final Map<SearchEntityType, SearchEntityMetadata> registry = new ConcurrentHashMap<>();

    public SearchEntityRegistry() {
        initializeDefaultRegistrations();
    }

    private void initializeDefaultRegistrations() {
        // 1. Job Requisitions & Opportunities
        register(SearchEntityMetadata.builder()
                .entityType(SearchEntityType.JOB)
                .label("Job Requisitions")
                .authoritativeService("hyrrapp-jobs-service")
                .schemaVersion(1)
                .searchableFields(Set.of("title", "description", "skills", "companyName", "location", "department"))
                .filterableFields(Set.of("companyId", "workMode", "employmentType", "experienceLevel", "salaryMin", "salaryMax", "status", "easyApply"))
                .sortableFields(Set.of("createdAt", "salaryMax", "salaryMin", "applicantCount"))
                .displayFields(Set.of("id", "title", "companyName", "companyId", "location", "workMode", "employmentType", "salaryMin", "salaryMax", "currency", "postedAt"))
                .tenantScoped(true)
                .active(true)
                .build()
        );

        // 2. Candidates & Professional Profiles
        register(SearchEntityMetadata.builder()
                .entityType(SearchEntityType.CANDIDATE)
                .label("Candidate Profiles")
                .authoritativeService("hyrrapp-profile-service")
                .schemaVersion(1)
                .searchableFields(Set.of("fullName", "headline", "skills", "location", "currentCompany"))
                .filterableFields(Set.of("experienceYears", "location", "publicProfile", "searchable"))
                .sortableFields(Set.of("experienceYears", "updatedAt"))
                .displayFields(Set.of("id", "userId", "fullName", "headline", "location", "skills", "experienceYears", "currentCompany", "avatarUrl"))
                .tenantScoped(false)
                .active(true)
                .build()
        );

        // 3. Companies & Organizations
        register(SearchEntityMetadata.builder()
                .entityType(SearchEntityType.COMPANY)
                .label("Companies")
                .authoritativeService("hyrrapp-company-service")
                .schemaVersion(1)
                .searchableFields(Set.of("name", "industry", "location", "description"))
                .filterableFields(Set.of("industry", "location", "sizeRange", "verified", "status"))
                .sortableFields(Set.of("name", "activeJobsCount"))
                .displayFields(Set.of("id", "name", "industry", "location", "sizeRange", "logoUrl", "activeJobsCount", "verified"))
                .tenantScoped(false)
                .active(true)
                .build()
        );

        // 4. Recruitment Documents & Evidence (Module 10)
        register(SearchEntityMetadata.builder()
                .entityType(SearchEntityType.DOCUMENT)
                .label("Recruitment Documents")
                .authoritativeService("hyrrapp-core-backend")
                .schemaVersion(1)
                .searchableFields(Set.of("title", "contentSummary", "originalFilename", "documentCategory"))
                .filterableFields(Set.of("documentCategory", "verificationStatus", "companyId", "candidateId", "applicationId", "mimeType", "isActive"))
                .sortableFields(Set.of("fileSize", "updatedAt"))
                .displayFields(Set.of("id", "title", "documentCategory", "originalFilename", "mimeType", "fileSize", "verificationStatus", "companyId", "candidateId", "updatedAt"))
                .tenantScoped(true)
                .active(true)
                .build()
        );

        // 5. Recruitment Content (Templates, Hiring Guides - Extension)
        register(SearchEntityMetadata.builder()
                .entityType(SearchEntityType.RECRUITMENT_CONTENT)
                .label("Recruitment Content")
                .authoritativeService("hyrrapp-core-backend")
                .schemaVersion(1)
                .searchableFields(Set.of("title", "body", "tags", "category"))
                .filterableFields(Set.of("category", "published", "authorId"))
                .sortableFields(Set.of("publishedAt", "viewCount"))
                .displayFields(Set.of("id", "title", "category", "snippet", "publishedAt"))
                .tenantScoped(false)
                .active(true)
                .build()
        );
    }

    public void register(SearchEntityMetadata metadata) {
        Objects.requireNonNull(metadata, "SearchEntityMetadata must not be null");
        registry.put(metadata.getEntityType(), metadata);
        log.info("Registered canonical search entity: [{}] ({}) -> AuthSource: {}",
                metadata.getEntityType().getCode(), metadata.getLabel(), metadata.getAuthoritativeService());
    }

    public SearchEntityMetadata get(SearchEntityType type) {
        Objects.requireNonNull(type, "SearchEntityType must not be null");
        SearchEntityMetadata metadata = registry.get(type);
        if (metadata == null) {
            throw new IllegalArgumentException("Entity type not registered in search registry: " + type);
        }
        return metadata;
    }

    public SearchEntityMetadata getByCode(String code) {
        SearchEntityType type = SearchEntityType.fromCode(code);
        return get(type);
    }

    public boolean isRegistered(SearchEntityType type) {
        return type != null && registry.containsKey(type);
    }

    public Collection<SearchEntityMetadata> getAllRegistered() {
        return Collections.unmodifiableCollection(registry.values());
    }

    public int size() {
        return registry.size();
    }
}

