package com.hyrrapp.modules.search.history.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CategorySearchResult;
import com.hyrrapp.modules.search.history.dto.SearchHistoryDtos.*;
import com.hyrrapp.modules.search.history.entity.SearchExecutionHistory;
import com.hyrrapp.modules.search.history.repository.SearchExecutionHistoryRepository;
import com.hyrrapp.modules.search.history.service.SearchHistoryService;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.SavedSearchCriteriaDto;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchHistoryServiceImpl implements SearchHistoryService {

    private final SearchExecutionHistoryRepository historyRepository;
    private final CandidateSearchService candidateSearchService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final int DEFAULT_MAX_HISTORY_ENTRIES_PER_USER = 200;

    private Long requireUserId(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to manage search history.");
        }
        return principal.getId();
    }

    private Long resolveTenantId(UserPrincipal principal) {
        return 0L;
    }

    @Override
    @Transactional
    public SearchExecutionHistoryDto recordExecution(UserPrincipal principal, RecordSearchExecutionRequest request) {
        Long userId = requireUserId(principal);
        Long tenantId = resolveTenantId(principal);

        String jsonDef = toJson(request.getCriteria() != null ? request.getCriteria() : new SavedSearchCriteriaDto());
        String domain = (request.getDomain() != null && !request.getDomain().isBlank())
                ? request.getDomain().toUpperCase(Locale.ROOT) : "JOB";

        String title = request.getTitle();
        if (title == null || title.isBlank()) {
            if (request.getQueryText() != null && !request.getQueryText().isBlank()) {
                title = "Search: \"" + request.getQueryText().trim() + "\"";
            } else {
                title = domain + " Search";
            }
        }

        SearchExecutionHistory history = SearchExecutionHistory.builder()
                .executionId("hx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .userId(userId)
                .tenantId(tenantId)
                .domain(domain)
                .title(title)
                .queryText(request.getQueryText())
                .queryDefinitionJson(jsonDef)
                .filtersSummary(request.getFiltersSummary())
                .sortCriteria(request.getSortCriteria() != null ? request.getSortCriteria() : "relevance")
                .status(request.getStatus() != null ? request.getStatus().toUpperCase(Locale.ROOT) : "SUCCESS")
                .resultCount(request.getResultCount() != null ? request.getResultCount() : 0)
                .durationMs(request.getDurationMs() != null ? request.getDurationMs() : 0L)
                .source(request.getSource() != null ? request.getSource().toUpperCase(Locale.ROOT) : "DIRECT_SEARCH")
                .schemaVersion(1)
                .executedAt(LocalDateTime.now())
                .build();

        SearchExecutionHistory saved = historyRepository.save(history);
        log.debug("Recorded search execution history [{}] for user [{}]", saved.getExecutionId(), userId);

        // Bounded retention enforcement
        enforceUserHistoryRetention(userId);

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SearchExecutionHistoryDto> getHistory(
            UserPrincipal principal,
            String domain,
            String status,
            String query,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable) {

        Long userId = requireUserId(principal);
        String domParam = (domain != null && !domain.equalsIgnoreCase("ALL")) ? domain.toUpperCase(Locale.ROOT) : null;
        String statusParam = (status != null && !status.equalsIgnoreCase("ALL")) ? status.toUpperCase(Locale.ROOT) : null;
        String queryParam = (query != null && !query.isBlank()) ? query.trim() : null;

        return historyRepository.searchHistory(userId, domParam, statusParam, queryParam, from, to, pageable)
                .map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchExecutionHistoryDto getHistoryDetails(UserPrincipal principal, String executionId) {
        Long userId = requireUserId(principal);
        SearchExecutionHistory history = historyRepository.findByExecutionIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search history record not found: " + executionId));

        return mapToDto(history);
    }

    @Override
    @Transactional
    public ReExecuteHistoryResponse reExecute(UserPrincipal principal, String executionId, Pageable pageable) {
        Long userId = requireUserId(principal);
        SearchExecutionHistory source = historyRepository.findByExecutionIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search history record not found: " + executionId));

        SavedSearchCriteriaDto criteria = fromJson(source.getQueryDefinitionJson(), SavedSearchCriteriaDto.class);
        String q = criteria.getQuery() != null ? criteria.getQuery() : (source.getQueryText() != null ? source.getQueryText() : "");
        String domain = source.getDomain() != null ? source.getDomain() : "JOB";
        int page = pageable != null ? pageable.getPageNumber() : 0;
        int size = pageable != null ? pageable.getPageSize() : 20;

        long startTime = System.currentTimeMillis();
        CandidateSearchResponse response = candidateSearchService.search(
                q,
                domain,
                page,
                size,
                criteria.getSort() != null ? criteria.getSort() : "relevance",
                criteria.getLocation(),
                criteria.getExperience(),
                criteria.getEmploymentType(),
                criteria.getWorkMode(),
                null,
                null,
                criteria.getCompany(),
                null
        );
        long duration = System.currentTimeMillis() - startTime;

        int totalMatches = (int) response.getTotalCount();
        List<?> items = Collections.emptyList();
        if (response.getCategories() != null) {
            String catKey = domain.toLowerCase(Locale.ROOT) + "s";
            CategorySearchResult cat = response.getCategories().get(catKey);
            if (cat != null && cat.getItems() != null) {
                items = cat.getItems();
            } else if (response.getCategories().containsKey("jobs") && response.getCategories().get("jobs").getItems() != null) {
                items = response.getCategories().get("jobs").getItems();
            }
        }

        // Record re-execution into history
        String newExecId = "hx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        SearchExecutionHistory newHistory = SearchExecutionHistory.builder()
                .executionId(newExecId)
                .userId(userId)
                .tenantId(source.getTenantId())
                .domain(domain)
                .title("Re-run: " + source.getTitle())
                .queryText(q)
                .queryDefinitionJson(source.getQueryDefinitionJson())
                .filtersSummary(source.getFiltersSummary())
                .sortCriteria(criteria.getSort() != null ? criteria.getSort() : "relevance")
                .status("SUCCESS")
                .resultCount(totalMatches)
                .durationMs(duration)
                .source("RE_EXECUTION")
                .schemaVersion(source.getSchemaVersion())
                .executedAt(LocalDateTime.now())
                .build();
        SearchExecutionHistory savedNew = historyRepository.save(newHistory);

        return ReExecuteHistoryResponse.builder()
                .historyEntry(mapToDto(savedNew))
                .executionId(newExecId)
                .totalMatches(totalMatches)
                .results(items)
                .executedAt(savedNew.getExecutedAt())
                .personalized(true)
                .build();
    }

    @Override
    @Transactional
    public void deleteHistoryItem(UserPrincipal principal, String executionId) {
        Long userId = requireUserId(principal);
        historyRepository.deleteByExecutionIdAndUserId(executionId, userId);
        log.info("Deleted search history entry [{}] for user [{}]", executionId, userId);
    }

    @Override
    @Transactional
    public void clearHistory(UserPrincipal principal) {
        Long userId = requireUserId(principal);
        historyRepository.deleteAllByUserId(userId);
        log.info("Cleared entire search history for user [{}]", userId);
    }

    @Override
    @Transactional
    public int pruneHistory(int retentionDays) {
        if (retentionDays <= 0) retentionDays = 90;
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        int deleted = historyRepository.deleteOlderThan(cutoff);
        log.info("Pruned [{}] search history records older than [{}] days", deleted, retentionDays);
        return deleted;
    }

    private void enforceUserHistoryRetention(Long userId) {
        try {
            long count = historyRepository.countByUserId(userId);
            if (count > DEFAULT_MAX_HISTORY_ENTRIES_PER_USER) {
                // Prune records older than 90 days for safety
                historyRepository.deleteOlderThan(LocalDateTime.now().minusDays(90));
            }
        } catch (Exception ex) {
            log.warn("Non-fatal history retention prune exception for user [{}]: {}", userId, ex.getMessage());
        }
    }

    private SearchExecutionHistoryDto mapToDto(SearchExecutionHistory entity) {
        return SearchExecutionHistoryDto.builder()
                .id(entity.getId())
                .executionId(entity.getExecutionId())
                .userId(entity.getUserId())
                .tenantId(entity.getTenantId())
                .domain(entity.getDomain())
                .title(entity.getTitle())
                .queryText(entity.getQueryText())
                .criteria(fromJson(entity.getQueryDefinitionJson(), SavedSearchCriteriaDto.class))
                .filtersSummary(entity.getFiltersSummary())
                .sortCriteria(entity.getSortCriteria())
                .status(entity.getStatus())
                .resultCount(entity.getResultCount())
                .durationMs(entity.getDurationMs())
                .source(entity.getSource())
                .schemaVersion(entity.getSchemaVersion())
                .executedAt(entity.getExecutedAt())
                .build();
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize criteria to JSON: {}", e.getMessage());
            return "{}";
        }
    }

    private <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) {
            try {
                return clazz.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                return null;
            }
        }
        try {
            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            log.warn("Failed to deserialize JSON to {}: {}", clazz.getSimpleName(), e.getMessage());
            try {
                return clazz.getDeclaredConstructor().newInstance();
            } catch (Exception ex) {
                return null;
            }
        }
    }
}

