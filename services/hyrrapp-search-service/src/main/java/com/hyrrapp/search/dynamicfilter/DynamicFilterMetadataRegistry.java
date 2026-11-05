package com.hyrrapp.search.dynamicfilter;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.querybuilder.QueryBuilderOperator;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Server-governed canonical Dynamic Filter Metadata Registry (Module 65).
 * <p>
 * Single source of truth for dynamic filter definitions, field data types, supported operators,
 * pre-populated enum values, multi-select capabilities, filter dependencies, and role-based masking.
 */
@Slf4j
@Component
public class DynamicFilterMetadataRegistry {

    private final Map<SearchEntityType, Map<String, DynamicFilterDefinitionDto>> registry = new EnumMap<>(SearchEntityType.class);

    public DynamicFilterMetadataRegistry() {
        initJobFilters();
        initCandidateFilters();
        initCompanyFilters();
        initDocumentFilters();
    }

    private void initJobFilters() {
        Map<String, DynamicFilterDefinitionDto> defs = new LinkedHashMap<>();

        defs.put("title", DynamicFilterDefinitionDto.builder()
                .field("title")
                .displayName("Job Title")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.TEXT)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS,
                        QueryBuilderOperator.STARTS_WITH
                ))
                .openSearchFieldPath("attributes.title")
                .build());

        defs.put("company", DynamicFilterDefinitionDto.builder()
                .field("company")
                .displayName("Company Name")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.TEXT)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS,
                        QueryBuilderOperator.STARTS_WITH
                ))
                .openSearchFieldPath("attributes.companyName")
                .build());

        defs.put("skills", DynamicFilterDefinitionDto.builder()
                .field("skills")
                .displayName("Required Skills")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.MULTI_VALUE)
                .supportedOperators(List.of(
                        QueryBuilderOperator.CONTAINS_ALL,
                        QueryBuilderOperator.CONTAINS_ANY,
                        QueryBuilderOperator.EXCLUDES,
                        QueryBuilderOperator.EQUALS
                ))
                .multiSelect(true)
                .openSearchFieldPath("attributes.skills")
                .build());

        defs.put("experience", DynamicFilterDefinitionDto.builder()
                .field("experience")
                .displayName("Years of Experience")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.NUMERIC)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.GREATER_THAN_OR_EQUAL,
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .openSearchFieldPath("attributes.experienceYears")
                .build());

        defs.put("experienceMin", DynamicFilterDefinitionDto.builder()
                .field("experienceMin")
                .displayName("Minimum Years of Experience")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.NUMERIC)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.GREATER_THAN_OR_EQUAL,
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .openSearchFieldPath("attributes.experienceYears")
                .build());

        defs.put("location", DynamicFilterDefinitionDto.builder()
                .field("location")
                .displayName("Job Location")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.LOCATION)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS,
                        QueryBuilderOperator.STARTS_WITH
                ))
                .openSearchFieldPath("attributes.location")
                .build());

        defs.put("workMode", DynamicFilterDefinitionDto.builder()
                .field("workMode")
                .displayName("Work Mode")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.ENUM)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS_ANY,
                        QueryBuilderOperator.EXCLUDES
                ))
                .allowedValues(List.of("REMOTE", "HYBRID", "ON_SITE"))
                .multiSelect(true)
                .openSearchFieldPath("attributes.workMode")
                .build());

        defs.put("employmentType", DynamicFilterDefinitionDto.builder()
                .field("employmentType")
                .displayName("Employment Type")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.ENUM)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS_ANY
                ))
                .allowedValues(List.of("FULL_TIME", "PART_TIME", "CONTRACT", "INTERNSHIP"))
                .multiSelect(true)
                .openSearchFieldPath("attributes.employmentType")
                .build());

        defs.put("experienceLevel", DynamicFilterDefinitionDto.builder()
                .field("experienceLevel")
                .displayName("Experience Level")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.ENUM)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS_ANY
                ))
                .allowedValues(List.of("ENTRY", "MID_LEVEL", "SENIOR", "LEAD", "EXECUTIVE"))
                .multiSelect(true)
                .openSearchFieldPath("attributes.experienceLevel")
                .build());

        defs.put("department", DynamicFilterDefinitionDto.builder()
                .field("department")
                .displayName("Department")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.TEXT)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS,
                        QueryBuilderOperator.STARTS_WITH
                ))
                .openSearchFieldPath("attributes.department")
                .build());

        defs.put("salaryMin", DynamicFilterDefinitionDto.builder()
                .field("salaryMin")
                .displayName("Minimum Base Salary")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.NUMERIC)
                .supportedOperators(List.of(
                        QueryBuilderOperator.GREATER_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .openSearchFieldPath("attributes.salaryMin")
                .build());

        defs.put("salaryMax", DynamicFilterDefinitionDto.builder()
                .field("salaryMax")
                .displayName("Maximum Base Salary")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.NUMERIC)
                .supportedOperators(List.of(
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .openSearchFieldPath("attributes.salaryMax")
                .build());

        defs.put("postedAt", DynamicFilterDefinitionDto.builder()
                .field("postedAt")
                .displayName("Publication Date")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.DATE)
                .supportedOperators(List.of(
                        QueryBuilderOperator.AFTER,
                        QueryBuilderOperator.BEFORE,
                        QueryBuilderOperator.GREATER_THAN_OR_EQUAL,
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .openSearchFieldPath("postedAt")
                .build());

        defs.put("postedDate", DynamicFilterDefinitionDto.builder()
                .field("postedDate")
                .displayName("Posted Date")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.DATE)
                .supportedOperators(List.of(
                        QueryBuilderOperator.AFTER,
                        QueryBuilderOperator.BEFORE,
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.GREATER_THAN_OR_EQUAL,
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .openSearchFieldPath("postedAt")
                .build());

        defs.put("easyApply", DynamicFilterDefinitionDto.builder()
                .field("easyApply")
                .displayName("Easy Apply")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.BOOLEAN)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.IS_TRUE,
                        QueryBuilderOperator.IS_FALSE
                ))
                .openSearchFieldPath("attributes.easyApply")
                .build());

        defs.put("status", DynamicFilterDefinitionDto.builder()
                .field("status")
                .displayName("Job Requisition Status")
                .domain(SearchEntityType.JOB)
                .valueType(FilterValueType.ENUM)
                .supportedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS_ANY))
                .allowedValues(List.of("ACTIVE", "PAUSED", "CLOSED"))
                .defaultValue("ACTIVE")
                .openSearchFieldPath("attributes.status")
                .build());

        registry.put(SearchEntityType.JOB, defs);
    }

    private void initCandidateFilters() {
        Map<String, DynamicFilterDefinitionDto> defs = new LinkedHashMap<>();

        defs.put("skills", DynamicFilterDefinitionDto.builder()
                .field("skills")
                .displayName("Candidate Skills")
                .domain(SearchEntityType.CANDIDATE)
                .valueType(FilterValueType.MULTI_VALUE)
                .supportedOperators(List.of(
                        QueryBuilderOperator.CONTAINS_ALL,
                        QueryBuilderOperator.CONTAINS_ANY,
                        QueryBuilderOperator.EXCLUDES,
                        QueryBuilderOperator.EQUALS
                ))
                .multiSelect(true)
                .openSearchFieldPath("attributes.skills")
                .build());

        defs.put("experience", DynamicFilterDefinitionDto.builder()
                .field("experience")
                .displayName("Years of Experience")
                .domain(SearchEntityType.CANDIDATE)
                .valueType(FilterValueType.NUMERIC)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.GREATER_THAN_OR_EQUAL,
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .openSearchFieldPath("attributes.experienceYears")
                .build());

        defs.put("location", DynamicFilterDefinitionDto.builder()
                .field("location")
                .displayName("Candidate Location")
                .domain(SearchEntityType.CANDIDATE)
                .valueType(FilterValueType.LOCATION)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS,
                        QueryBuilderOperator.STARTS_WITH
                ))
                .openSearchFieldPath("attributes.location")
                .build());

        defs.put("headline", DynamicFilterDefinitionDto.builder()
                .field("headline")
                .displayName("Professional Headline")
                .domain(SearchEntityType.CANDIDATE)
                .valueType(FilterValueType.TEXT)
                .supportedOperators(List.of(
                        QueryBuilderOperator.CONTAINS,
                        QueryBuilderOperator.STARTS_WITH
                ))
                .openSearchFieldPath("attributes.headline")
                .build());

        defs.put("noticePeriod", DynamicFilterDefinitionDto.builder()
                .field("noticePeriod")
                .displayName("Notice Period (Days)")
                .domain(SearchEntityType.CANDIDATE)
                .valueType(FilterValueType.NUMERIC)
                .supportedOperators(List.of(
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.EQUALS
                ))
                .requiresRecruiterOrAdmin(true)
                .openSearchFieldPath("attributes.noticePeriod")
                .build());

        defs.put("salaryExpectation", DynamicFilterDefinitionDto.builder()
                .field("salaryExpectation")
                .displayName("Expected Base Compensation")
                .domain(SearchEntityType.CANDIDATE)
                .valueType(FilterValueType.NUMERIC)
                .supportedOperators(List.of(
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .requiresRecruiterOrAdmin(true)
                .openSearchFieldPath("attributes.salaryExpectation")
                .build());

        defs.put("candidateStatus", DynamicFilterDefinitionDto.builder()
                .field("candidateStatus")
                .displayName("Pipeline Candidate Status")
                .domain(SearchEntityType.CANDIDATE)
                .valueType(FilterValueType.ENUM)
                .supportedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS_ANY))
                .allowedValues(List.of("ACTIVE", "INTERVIEWING", "OFFERED", "REJECTED"))
                .requiresRecruiterOrAdmin(true)
                .openSearchFieldPath("attributes.candidateStatus")
                .build());

        registry.put(SearchEntityType.CANDIDATE, defs);
    }

    private void initCompanyFilters() {
        Map<String, DynamicFilterDefinitionDto> defs = new LinkedHashMap<>();

        defs.put("name", DynamicFilterDefinitionDto.builder()
                .field("name")
                .displayName("Company Name")
                .domain(SearchEntityType.COMPANY)
                .valueType(FilterValueType.TEXT)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS,
                        QueryBuilderOperator.STARTS_WITH
                ))
                .openSearchFieldPath("title")
                .build());

        defs.put("industry", DynamicFilterDefinitionDto.builder()
                .field("industry")
                .displayName("Industry Sector")
                .domain(SearchEntityType.COMPANY)
                .valueType(FilterValueType.TEXT)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS_ANY
                ))
                .multiSelect(true)
                .openSearchFieldPath("attributes.industry")
                .build());

        defs.put("location", DynamicFilterDefinitionDto.builder()
                .field("location")
                .displayName("Headquarters Location")
                .domain(SearchEntityType.COMPANY)
                .valueType(FilterValueType.LOCATION)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS
                ))
                .openSearchFieldPath("attributes.location")
                .build());

        defs.put("sizeRange", DynamicFilterDefinitionDto.builder()
                .field("sizeRange")
                .displayName("Company Headcount Tier")
                .domain(SearchEntityType.COMPANY)
                .valueType(FilterValueType.ENUM)
                .supportedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS_ANY))
                .allowedValues(List.of("1-10", "11-50", "51-200", "201-1000", "1000+"))
                .multiSelect(true)
                .openSearchFieldPath("attributes.sizeRange")
                .build());

        defs.put("verified", DynamicFilterDefinitionDto.builder()
                .field("verified")
                .displayName("Verified Enterprise Badge")
                .domain(SearchEntityType.COMPANY)
                .valueType(FilterValueType.BOOLEAN)
                .supportedOperators(List.of(QueryBuilderOperator.EQUALS))
                .openSearchFieldPath("attributes.verified")
                .build());

        defs.put("activeJobsCount", DynamicFilterDefinitionDto.builder()
                .field("activeJobsCount")
                .displayName("Open Requisitions Count")
                .domain(SearchEntityType.COMPANY)
                .valueType(FilterValueType.NUMERIC)
                .supportedOperators(List.of(
                        QueryBuilderOperator.GREATER_THAN_OR_EQUAL,
                        QueryBuilderOperator.EQUALS
                ))
                .openSearchFieldPath("attributes.activeJobsCount")
                .build());

        registry.put(SearchEntityType.COMPANY, defs);
    }

    private void initDocumentFilters() {
        Map<String, DynamicFilterDefinitionDto> defs = new LinkedHashMap<>();

        defs.put("title", DynamicFilterDefinitionDto.builder()
                .field("title")
                .displayName("Document Title")
                .domain(SearchEntityType.DOCUMENT)
                .valueType(FilterValueType.TEXT)
                .supportedOperators(List.of(
                        QueryBuilderOperator.EQUALS,
                        QueryBuilderOperator.CONTAINS,
                        QueryBuilderOperator.STARTS_WITH
                ))
                .openSearchFieldPath("title")
                .build());

        defs.put("documentCategory", DynamicFilterDefinitionDto.builder()
                .field("documentCategory")
                .displayName("Document Category")
                .domain(SearchEntityType.DOCUMENT)
                .valueType(FilterValueType.ENUM)
                .supportedOperators(List.of(QueryBuilderOperator.EQUALS, QueryBuilderOperator.CONTAINS_ANY))
                .allowedValues(List.of("RESUME", "PORTFOLIO", "COVER_LETTER", "POLICY"))
                .multiSelect(true)
                .openSearchFieldPath("attributes.documentCategory")
                .build());

        defs.put("createdAt", DynamicFilterDefinitionDto.builder()
                .field("createdAt")
                .displayName("Upload Date")
                .domain(SearchEntityType.DOCUMENT)
                .valueType(FilterValueType.DATE)
                .supportedOperators(List.of(
                        QueryBuilderOperator.GREATER_THAN_OR_EQUAL,
                        QueryBuilderOperator.LESS_THAN_OR_EQUAL,
                        QueryBuilderOperator.BETWEEN
                ))
                .rangeSupported(true)
                .openSearchFieldPath("createdAt")
                .build());

        registry.put(SearchEntityType.DOCUMENT, defs);
    }

    /**
     * Retrieves authorized filter definitions for a given search domain, applying role-based security masking.
     */
    public List<DynamicFilterDefinitionDto> getAuthorizedFilterDefinitions(SearchEntityType domain, SearchPrincipal principal) {
        SearchEntityType effectiveDomain = domain != null ? domain : SearchEntityType.JOB;
        Map<String, DynamicFilterDefinitionDto> domainMap = registry.getOrDefault(effectiveDomain, Collections.emptyMap());

        boolean isRecruiterOrAdmin = isRecruiterOrAdmin(principal);

        List<DynamicFilterDefinitionDto> result = new ArrayList<>();
        for (DynamicFilterDefinitionDto def : domainMap.values()) {
            if (def.isRequiresRecruiterOrAdmin() && !isRecruiterOrAdmin) {
                continue; // Mask privileged fields for non-recruiter roles
            }
            result.add(def);
        }

        return result;
    }

    public List<DynamicFilterDefinitionDto> getDefinitions(SearchEntityType domain, SearchPrincipal principal) {
        return getAuthorizedFilterDefinitions(domain, principal);
    }

    public Optional<DynamicFilterDefinitionDto> getDefinition(SearchEntityType domain, String field) {
        SearchEntityType effectiveDomain = domain != null ? domain : SearchEntityType.JOB;
        Map<String, DynamicFilterDefinitionDto> domainMap = registry.get(effectiveDomain);
        if (domainMap == null) return Optional.empty();
        return Optional.ofNullable(domainMap.get(field));
    }

    private boolean isRecruiterOrAdmin(SearchPrincipal principal) {
        if (principal == null || principal.getRole() == null) return false;
        String role = principal.getRole().toUpperCase(Locale.ROOT);
        return role.contains("RECRUITER") ||
               role.contains("ADMIN") ||
               role.contains("OWNER") ||
               role.contains("SUPER_ADMIN");
    }
}

