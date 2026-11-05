package com.hyrrapp.search.querybuilder;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.search.api.UnifiedSearchExecutionPort;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.api.UnifiedSearchRequestValidator;
import com.hyrrapp.search.api.UnifiedSearchResponse;
import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.model.SavedSearchQuery;
import com.hyrrapp.search.repository.SavedSearchQueryRepository;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultSavedSearchQueryService implements SavedSearchQueryService {

    private final SavedSearchQueryRepository savedSearchQueryRepository;
    private final QueryBuilderCompilerAndValidator compilerAndValidator;
    private final QueryBuilderFieldRegistry fieldRegistry;
    private final SearchAuthorizationService authorizationService;
    private final UnifiedSearchRequestValidator requestValidator;
    private final UnifiedSearchExecutionPort executionPort;
    private final SearchService searchService;
    private final ObjectMapper objectMapper;

    public static final int CURRENT_SCHEMA_VERSION = 1;

    private Long resolveTenantId(SearchPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access saved search queries.");
        }
        return principal.getCompanyId() != null ? principal.getCompanyId() : 0L;
    }

    private Long resolveUserId(SearchPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access saved search queries.");
        }
        return principal.getId();
    }

    @Override
    @Transactional
    public SavedSearchQueryDto saveQuery(SearchPrincipal principal, SaveSearchQueryCommand command) {
        Long tenantId = resolveTenantId(principal);
        Long userId = resolveUserId(principal);

        if (command == null) {
            throw new QueryBuilderValidationException("Save command cannot be null");
        }
        if (command.getName() == null || command.getName().isBlank()) {
            throw new QueryBuilderValidationException("Saved query name is required");
        }
        String domain = (command.getDomain() == null || command.getDomain().isBlank()) ? "JOB" : command.getDomain().trim().toUpperCase(Locale.ROOT);
        ConditionGroupDto rootGroup = command.getRootGroup();
        if (rootGroup == null) {
            throw new QueryBuilderValidationException("Query condition group cannot be null");
        }

        // Validate structure and permissions
        StructuredQueryBuilderRequest valReq = StructuredQueryBuilderRequest.builder()
                .domain(domain)
                .rootGroup(rootGroup)
                .build();
        compilerAndValidator.validate(valReq, principal);

        String humanReadable = compilerAndValidator.compileToHumanReadable(rootGroup, domain);
        String compiledBoolean = compilerAndValidator.compileToBooleanQuery(rootGroup, domain);

        String jsonPayload;
        try {
            jsonPayload = objectMapper.writeValueAsString(rootGroup);
        } catch (JsonProcessingException e) {
            throw new QueryBuilderValidationException("Failed to serialize query structure: " + e.getMessage());
        }

        String queryId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        String labelsStr = command.getLabels() != null ? String.join(",", command.getLabels()) : null;
        String visibility = (command.getVisibility() != null && command.getVisibility().equalsIgnoreCase("SHARED_ORGANIZATION"))
                ? "SHARED_ORGANIZATION" : "PRIVATE";

        SavedSearchQuery entity = SavedSearchQuery.builder()
                .queryId(queryId)
                .name(command.getName().trim())
                .description(command.getDescription() != null ? command.getDescription().trim() : null)
                .domain(domain)
                .ownerUserId(userId)
                .tenantId(tenantId)
                .queryDefinitionJson(jsonPayload)
                .compiledBooleanQuery(compiledBoolean)
                .schemaVersion(CURRENT_SCHEMA_VERSION)
                .visibility(visibility)
                .labels(labelsStr)
                .createdAt(now)
                .updatedAt(now)
                .executionCount(0)
                .build();

        SavedSearchQuery saved = savedSearchQueryRepository.save(entity);
        log.info("Saved search query created: id={}, queryId={}, owner={}, tenant={}", saved.getId(), queryId, userId, tenantId);

        return mapToDto(saved, rootGroup, humanReadable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SavedSearchQueryDto> listSavedQueries(SearchPrincipal principal, String domain, String label, Pageable pageable) {
        Long tenantId = resolveTenantId(principal);
        Long userId = resolveUserId(principal);

        Page<SavedSearchQuery> page;
        if (domain != null && !domain.isBlank() && !domain.equalsIgnoreCase("ALL")) {
            page = savedSearchQueryRepository.findAccessibleQueriesByDomain(tenantId, userId, domain.trim().toUpperCase(Locale.ROOT), pageable);
        } else {
            page = savedSearchQueryRepository.findAccessibleQueries(tenantId, userId, pageable);
        }

        List<SavedSearchQueryDto> dtos = page.getContent().stream()
                .filter(q -> label == null || label.isBlank() || (q.getLabels() != null && q.getLabels().contains(label.trim())))
                .map(this::mapToDto)
                .toList();

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public SavedSearchQueryDto getSavedQuery(SearchPrincipal principal, String queryId) {
        SavedSearchQuery entity = findAndAuthorize(principal, queryId, false);
        return mapToDto(entity);
    }

    @Override
    @Transactional
    public SavedSearchQueryDto updateSavedQuery(SearchPrincipal principal, String queryId, UpdateSearchQueryCommand command) {
        SavedSearchQuery entity = findAndAuthorize(principal, queryId, true);

        if (command == null) {
            throw new QueryBuilderValidationException("Update command cannot be null");
        }
        if (command.getName() != null && !command.getName().isBlank()) {
            entity.setName(command.getName().trim());
        }
        if (command.getDescription() != null) {
            entity.setDescription(command.getDescription().trim());
        }
        if (command.getVisibility() != null) {
            entity.setVisibility(command.getVisibility().equalsIgnoreCase("SHARED_ORGANIZATION") ? "SHARED_ORGANIZATION" : "PRIVATE");
        }
        if (command.getLabels() != null) {
            entity.setLabels(String.join(",", command.getLabels()));
        }

        ConditionGroupDto rootGroup = command.getRootGroup();
        if (rootGroup != null) {
            StructuredQueryBuilderRequest valReq = StructuredQueryBuilderRequest.builder()
                    .domain(entity.getDomain())
                    .rootGroup(rootGroup)
                    .build();
            compilerAndValidator.validate(valReq, principal);

            try {
                entity.setQueryDefinitionJson(objectMapper.writeValueAsString(rootGroup));
            } catch (JsonProcessingException e) {
                throw new QueryBuilderValidationException("Failed to serialize query structure: " + e.getMessage());
            }
            entity.setCompiledBooleanQuery(compilerAndValidator.compileToBooleanQuery(rootGroup, entity.getDomain()));
        }

        entity.setUpdatedAt(LocalDateTime.now());
        SavedSearchQuery updated = savedSearchQueryRepository.save(entity);
        log.info("Saved search query updated: queryId={}, user={}", queryId, principal.getId());

        return mapToDto(updated);
    }

    @Override
    @Transactional
    public SavedSearchQueryDto duplicateSavedQuery(SearchPrincipal principal, String queryId, String newName) {
        SavedSearchQuery original = findAndAuthorize(principal, queryId, false);
        Long tenantId = resolveTenantId(principal);
        Long userId = resolveUserId(principal);

        String duplicateName = (newName != null && !newName.isBlank())
                ? newName.trim()
                : original.getName() + " (Copy)";

        LocalDateTime now = LocalDateTime.now();
        String newQueryId = UUID.randomUUID().toString();

        SavedSearchQuery copy = SavedSearchQuery.builder()
                .queryId(newQueryId)
                .name(duplicateName)
                .description(original.getDescription())
                .domain(original.getDomain())
                .ownerUserId(userId)
                .tenantId(tenantId)
                .queryDefinitionJson(original.getQueryDefinitionJson())
                .compiledBooleanQuery(original.getCompiledBooleanQuery())
                .schemaVersion(original.getSchemaVersion())
                .visibility("PRIVATE")
                .labels(original.getLabels())
                .createdAt(now)
                .updatedAt(now)
                .executionCount(0)
                .build();

        SavedSearchQuery saved = savedSearchQueryRepository.save(copy);
        log.info("Saved search query duplicated: source={}, newQueryId={}, owner={}", queryId, newQueryId, userId);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deleteSavedQuery(SearchPrincipal principal, String queryId) {
        SavedSearchQuery entity = findAndAuthorize(principal, queryId, true);
        savedSearchQueryRepository.delete(entity);
        log.info("Saved search query deleted: queryId={}, user={}", queryId, principal.getId());
    }

    @Override
    @Transactional
    public UnifiedSearchResponse executeSavedQuery(SearchPrincipal principal, String queryId, Integer page, Integer size, String sort) {
        SavedSearchQuery entity = findAndAuthorize(principal, queryId, false);

        // Version check
        if (entity.getSchemaVersion() > CURRENT_SCHEMA_VERSION) {
            throw new QueryBuilderValidationException("Saved query has unsupported schema version " + entity.getSchemaVersion() + ". Max supported is " + CURRENT_SCHEMA_VERSION);
        }

        ConditionGroupDto rootGroup = deserializeGroup(entity.getQueryDefinitionJson());

        // Revalidate field-level permissions for the current caller!
        StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                .domain(entity.getDomain())
                .rootGroup(rootGroup)
                .page(page != null ? page : 0)
                .size(size != null ? size : 20)
                .sort(sort != null ? sort : "relevance")
                .build();
        compilerAndValidator.validate(req, principal);

        String compiledQuery = entity.getCompiledBooleanQuery();
        if (compiledQuery == null || compiledQuery.isBlank()) {
            compiledQuery = compilerAndValidator.compileToBooleanQuery(rootGroup, entity.getDomain());
        }

        // Build UnifiedSearchRequest
        UnifiedSearchRequest unifiedReq = new UnifiedSearchRequest();
        unifiedReq.setQuery(compiledQuery);
        if (!entity.getDomain().equalsIgnoreCase("ALL") && !entity.getDomain().equalsIgnoreCase("UNIVERSAL")) {
            unifiedReq.setEntityTypes(List.of(entity.getDomain().toLowerCase(Locale.ROOT)));
        }
        unifiedReq.setPage(page != null ? page : 0);
        unifiedReq.setSize(size != null ? size : 20);
        unifiedReq.setSort(sort != null ? sort : "relevance");

        ValidatedSearchCriteria criteria = requestValidator.validate(unifiedReq, principal);
        UnifiedSearchResponse response = executionPort.execute(criteria);

        // Update last executed stats
        entity.setLastExecutedAt(LocalDateTime.now());
        entity.setExecutionCount(entity.getExecutionCount() + 1);
        savedSearchQueryRepository.save(entity);

        return response;
    }

    @Override
    @Transactional
    public GlobalSearchResponse executeSavedQueryAsGlobal(SearchPrincipal principal, String queryId, Integer page, Integer size, String sort) {
        SavedSearchQuery entity = findAndAuthorize(principal, queryId, false);

        if (entity.getSchemaVersion() > CURRENT_SCHEMA_VERSION) {
            throw new QueryBuilderValidationException("Saved query has unsupported schema version " + entity.getSchemaVersion());
        }

        ConditionGroupDto rootGroup = deserializeGroup(entity.getQueryDefinitionJson());
        StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                .domain(entity.getDomain())
                .rootGroup(rootGroup)
                .page(page != null ? page : 0)
                .size(size != null ? size : 20)
                .sort(sort != null ? sort : "relevance")
                .build();
        compilerAndValidator.validate(req, principal);

        String compiledQuery = entity.getCompiledBooleanQuery();
        if (compiledQuery == null || compiledQuery.isBlank()) {
            compiledQuery = compilerAndValidator.compileToBooleanQuery(rootGroup, entity.getDomain());
        }

        String cat = entity.getDomain().equalsIgnoreCase("ALL") ? null : entity.getDomain().toUpperCase(Locale.ROOT);
        int p = page != null ? page : 0;
        int s = size != null ? size : 20;
        String srt = sort != null ? sort : "relevance";

        GlobalSearchResponse response = searchService.searchGlobal(
                compiledQuery, cat, null, null, null,
                null, null, null, null, null,
                p, s, srt, principal
        );

        entity.setLastExecutedAt(LocalDateTime.now());
        entity.setExecutionCount(entity.getExecutionCount() + 1);
        savedSearchQueryRepository.save(entity);

        return response;
    }

    private SavedSearchQuery findAndAuthorize(SearchPrincipal principal, String queryId, boolean writeAccessRequired) {
        Long tenantId = resolveTenantId(principal);
        Long userId = resolveUserId(principal);

        SavedSearchQuery entity = savedSearchQueryRepository.findByQueryId(queryId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search query not found with id: " + queryId));

        // 1. Strict Tenant Isolation
        if (!entity.getTenantId().equals(tenantId)) {
            log.warn("Cross-tenant access attempt to saved query: targetTenant={}, principalTenant={}, user={}",
                    entity.getTenantId(), tenantId, userId);
            throw new AccessDeniedException("Access denied: Query does not belong to your organization tenant.");
        }

        boolean isOwner = entity.getOwnerUserId().equals(userId);
        boolean isAdmin = authorizationService != null && authorizationService.isPlatformAdmin(principal);

        if (writeAccessRequired) {
            if (!isOwner && !isAdmin) {
                throw new AccessDeniedException("Only the owner or an administrator can modify or delete this saved query.");
            }
        } else {
            // Read access
            if (!isOwner && !isAdmin && !entity.getVisibility().equalsIgnoreCase("SHARED_ORGANIZATION")) {
                throw new AccessDeniedException("Access denied to private saved query.");
            }
        }

        return entity;
    }

    private ConditionGroupDto deserializeGroup(String json) {
        try {
            return objectMapper.readValue(json, ConditionGroupDto.class);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize ConditionGroupDto: {}", e.getMessage());
            return new ConditionGroupDto();
        }
    }

    private SavedSearchQueryDto mapToDto(SavedSearchQuery entity) {
        ConditionGroupDto group = deserializeGroup(entity.getQueryDefinitionJson());
        String humanReadable = compilerAndValidator.compileToHumanReadable(group, entity.getDomain());
        return mapToDto(entity, group, humanReadable);
    }

    private SavedSearchQueryDto mapToDto(SavedSearchQuery entity, ConditionGroupDto group, String humanReadable) {
        List<String> labelList = entity.getLabels() != null && !entity.getLabels().isBlank()
                ? Arrays.asList(entity.getLabels().split(","))
                : Collections.emptyList();

        return SavedSearchQueryDto.builder()
                .queryId(entity.getQueryId())
                .name(entity.getName())
                .description(entity.getDescription())
                .domain(entity.getDomain())
                .ownerUserId(entity.getOwnerUserId())
                .tenantId(entity.getTenantId())
                .rootGroup(group)
                .humanReadable(humanReadable)
                .compiledBooleanQuery(entity.getCompiledBooleanQuery())
                .schemaVersion(entity.getSchemaVersion())
                .visibility(entity.getVisibility())
                .labels(labelList)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .lastExecutedAt(entity.getLastExecutedAt())
                .executionCount(entity.getExecutionCount())
                .build();
    }
}

