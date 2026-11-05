package com.hyrrapp.search.contract;

import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Governance service responsible for managing search API and event contract inventory,
 * validating incoming contract version bounds, and evaluating breaking vs. compatible changes.
 */
@Slf4j
@Service
public class SearchContractCompatibilityService {

    public static final String CURRENT_API_VERSION = "v1";
    public static final List<String> SUPPORTED_API_VERSIONS = List.of("v1");
    public static final List<Integer> SUPPORTED_EVENT_SCHEMA_VERSIONS = List.of(1, 2);

    /**
     * Evaluates the compatibility classification of a proposed change.
     */
    public SearchContractCompatibilityLevel evaluateChange(EvaluateContractChangeRequest request) {
        if (request == null || request.getChangeType() == null) {
            throw new IllegalArgumentException("Change request and changeType cannot be null");
        }

        String type = request.getChangeType().toUpperCase();
        boolean optional = Boolean.TRUE.equals(request.getIsOptional());

        return switch (type) {
            case "ADD_FIELD" -> optional
                    ? SearchContractCompatibilityLevel.COMPATIBLE_ADDITIVE
                    : SearchContractCompatibilityLevel.BREAKING_VALIDATION_TIGHTENED;
            case "RELAX_VALIDATION", "ADD_OPTIONAL_PARAM" ->
                    SearchContractCompatibilityLevel.COMPATIBLE_OPTIONAL;
            case "REMOVE_FIELD", "DELETE_FIELD" ->
                    SearchContractCompatibilityLevel.BREAKING_FIELD_REMOVED;
            case "RENAME_FIELD" ->
                    SearchContractCompatibilityLevel.BREAKING_FIELD_REMOVED;
            case "CHANGE_TYPE", "MUTATE_TYPE" ->
                    SearchContractCompatibilityLevel.BREAKING_TYPE_CHANGED;
            case "TIGHTEN_VALIDATION", "MAKE_REQUIRED" ->
                    SearchContractCompatibilityLevel.BREAKING_VALIDATION_TIGHTENED;
            case "CHANGE_SEMANTICS", "ALTER_FILTERING" ->
                    SearchContractCompatibilityLevel.BREAKING_SEMANTICS_CHANGED;
            default -> throw new IllegalArgumentException("Unknown contract change type: " + request.getChangeType());
        };
    }

    /**
     * Validates whether an incoming API version string is supported.
     */
    public boolean isApiVersionSupported(String version) {
        if (version == null || version.isBlank()) {
            return true; // default version accepted
        }
        String normalized = version.trim().toLowerCase();
        return SUPPORTED_API_VERSIONS.contains(normalized);
    }

    /**
     * Validates whether an incoming event schema version is supported.
     */
    public boolean isEventSchemaVersionSupported(int schemaVersion) {
        return SUPPORTED_EVENT_SCHEMA_VERSIONS.contains(schemaVersion);
    }

    /**
     * Returns the comprehensive inventory of all active HUSP search API and event contracts.
     */
    public SearchContractInventory getContractInventory() {
        List<SearchApiContractDescriptor> apis = new ArrayList<>();

        apis.add(SearchApiContractDescriptor.builder()
                .method("POST")
                .path("/api/v1/search")
                .version("v1")
                .purpose("Unified search across authorized recruitment entities")
                .requestDto("UnifiedSearchRequest")
                .responseDto("UnifiedSearchResponse")
                .authRequirement("PUBLIC_OR_AUTHENTICATED")
                .tenantEnforcement("SERVER_SIDE_PRINCIPAL")
                .supportedParameters(List.of("query", "entityTypes", "filters", "facets", "page", "size", "sort", "apiVersion"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search")
                .version("v1")
                .purpose("Global search with query parameters")
                .requestDto("QueryParams")
                .responseDto("GlobalSearchResponse")
                .authRequirement("PUBLIC_OR_AUTHENTICATED")
                .tenantEnforcement("SERVER_SIDE_PRINCIPAL")
                .supportedParameters(List.of("q", "query", "type", "category", "location", "workMode", "employmentType", "experienceLevel", "salaryMin", "salaryMax", "skills", "company", "page", "size", "sort"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search/jobs")
                .version("v1")
                .purpose("Job domain search")
                .requestDto("QueryParams")
                .responseDto("CategoryResultDto")
                .authRequirement("PUBLIC")
                .tenantEnforcement("PUBLIC_DOMAINS_OPEN")
                .supportedParameters(List.of("q", "location", "workMode", "employmentType", "department", "salaryMin", "salaryMax", "easyApply", "page", "size", "sort"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search/companies")
                .version("v1")
                .purpose("Company domain search")
                .requestDto("QueryParams")
                .responseDto("CategoryResultDto")
                .authRequirement("PUBLIC")
                .tenantEnforcement("PUBLIC_DOMAINS_OPEN")
                .supportedParameters(List.of("q", "industry", "location", "page", "size"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search/candidates")
                .version("v1")
                .purpose("Candidate domain search for authorized recruiters")
                .requestDto("QueryParams")
                .responseDto("CategoryResultDto")
                .authRequirement("ROLE_RECRUITER_OR_ADMIN")
                .tenantEnforcement("SERVER_SIDE_TENANT_ISOLATION")
                .supportedParameters(List.of("q", "location", "skills", "minExperience", "page", "size"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search/autocomplete")
                .version("v1")
                .purpose("Typeahead entity suggestions across domains")
                .requestDto("QueryParams")
                .responseDto("AutocompleteResponse")
                .authRequirement("PUBLIC_OR_AUTHENTICATED")
                .tenantEnforcement("SERVER_SIDE_PRINCIPAL")
                .supportedParameters(List.of("q", "domain", "limit"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search/query-suggestions")
                .version("v1")
                .purpose("Blended query suggestions (recent + popular)")
                .requestDto("QueryParams")
                .responseDto("QuerySuggestionsResponse")
                .authRequirement("PUBLIC_OR_AUTHENTICATED")
                .tenantEnforcement("SERVER_SIDE_PRINCIPAL")
                .supportedParameters(List.of("q", "category", "limit"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search/popular")
                .version("v1")
                .purpose("Trending privacy-screened search queries")
                .requestDto("QueryParams")
                .responseDto("List<PopularSearchDto>")
                .authRequirement("PUBLIC_OR_AUTHENTICATED")
                .tenantEnforcement("GLOBAL_AGGREGATED")
                .supportedParameters(List.of("category", "limit"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search/recent")
                .version("v1")
                .purpose("Authenticated user search history")
                .requestDto("QueryParams")
                .responseDto("List<RecentSearchDto>")
                .authRequirement("AUTHENTICATED_USER")
                .tenantEnforcement("SERVER_SIDE_USER_ID")
                .supportedParameters(List.of("limit"))
                .status("ACTIVE")
                .build());

        apis.add(SearchApiContractDescriptor.builder()
                .method("GET")
                .path("/api/v1/search/facets")
                .version("v1")
                .purpose("Aggregated facet counts for filters")
                .requestDto("QueryParams")
                .responseDto("FacetResponse")
                .authRequirement("PUBLIC_OR_AUTHENTICATED")
                .tenantEnforcement("SERVER_SIDE_PRINCIPAL")
                .supportedParameters(List.of("companyId"))
                .status("ACTIVE")
                .build());

        // Event Contracts
        List<SearchEventContractDescriptor> events = new ArrayList<>();

        events.add(SearchEventContractDescriptor.builder()
                .topic(HuspKafkaTopicCatalog.TOPIC_JOBS)
                .dltTopic(HuspKafkaTopicCatalog.TOPIC_JOBS_DLT)
                .aggregateType("JOB_POSTING")
                .supportedSchemaVersions(List.of(1, 2))
                .requiredHeaders(List.of(
                        HuspKafkaTopicCatalog.HEADER_EVENT_ID,
                        HuspKafkaTopicCatalog.HEADER_TENANT_ID,
                        HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE,
                        HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID
                ))
                .requiredPayloadFields(List.of("eventId", "tenantId", "aggregateType", "aggregateId", "action"))
                .optionalPayloadFields(List.of("schemaVersion", "aggregateVersion", "occurredAt", "payload.title", "payload.department", "payload.employmentType", "payload.status"))
                .idempotencyKey("eventId")
                .status("ACTIVE")
                .build());

        events.add(SearchEventContractDescriptor.builder()
                .topic(HuspKafkaTopicCatalog.TOPIC_CANDIDATES)
                .dltTopic(HuspKafkaTopicCatalog.TOPIC_CANDIDATES_DLT)
                .aggregateType("CANDIDATE")
                .supportedSchemaVersions(List.of(1, 2))
                .requiredHeaders(List.of(
                        HuspKafkaTopicCatalog.HEADER_EVENT_ID,
                        HuspKafkaTopicCatalog.HEADER_TENANT_ID,
                        HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE,
                        HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID
                ))
                .requiredPayloadFields(List.of("eventId", "tenantId", "aggregateType", "aggregateId", "action"))
                .optionalPayloadFields(List.of("schemaVersion", "aggregateVersion", "occurredAt", "payload.title", "payload.status", "payload.skills"))
                .idempotencyKey("eventId")
                .status("ACTIVE")
                .build());

        events.add(SearchEventContractDescriptor.builder()
                .topic(HuspKafkaTopicCatalog.TOPIC_COMPANIES)
                .dltTopic(HuspKafkaTopicCatalog.TOPIC_COMPANIES_DLT)
                .aggregateType("COMPANY")
                .supportedSchemaVersions(List.of(1, 2))
                .requiredHeaders(List.of(
                        HuspKafkaTopicCatalog.HEADER_EVENT_ID,
                        HuspKafkaTopicCatalog.HEADER_TENANT_ID,
                        HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE,
                        HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID
                ))
                .requiredPayloadFields(List.of("eventId", "tenantId", "aggregateType", "aggregateId", "action"))
                .optionalPayloadFields(List.of("schemaVersion", "aggregateVersion", "occurredAt", "payload.title", "payload.industry"))
                .idempotencyKey("eventId")
                .status("ACTIVE")
                .build());

        events.add(SearchEventContractDescriptor.builder()
                .topic(HuspKafkaTopicCatalog.TOPIC_CONTENT)
                .dltTopic(HuspKafkaTopicCatalog.TOPIC_CONTENT_DLT)
                .aggregateType("RECRUITMENT_CONTENT")
                .supportedSchemaVersions(List.of(1, 2))
                .requiredHeaders(List.of(
                        HuspKafkaTopicCatalog.HEADER_EVENT_ID,
                        HuspKafkaTopicCatalog.HEADER_TENANT_ID,
                        HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE,
                        HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID
                ))
                .requiredPayloadFields(List.of("eventId", "tenantId", "aggregateType", "aggregateId", "action"))
                .optionalPayloadFields(List.of("schemaVersion", "aggregateVersion", "occurredAt", "payload.title", "payload.content"))
                .idempotencyKey("eventId")
                .status("ACTIVE")
                .build());

        return SearchContractInventory.builder()
                .apiContracts(apis)
                .eventContracts(events)
                .supportedApiVersions(SUPPORTED_API_VERSIONS)
                .supportedEventSchemaVersions(SUPPORTED_EVENT_SCHEMA_VERSIONS)
                .generatedAt(Instant.now())
                .build();
    }
}

