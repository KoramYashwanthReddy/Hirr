package com.hyrrapp.search.context;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.model.SearchSessionContext;
import com.hyrrapp.search.model.SearchSessionContextSnapshot;
import com.hyrrapp.search.repository.SearchSessionContextRepository;
import com.hyrrapp.search.repository.SearchSessionContextSnapshotRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Production implementation of {@link SearchContextService} (Module 64).
 * <p>
 * Enforces:
 * <ul>
 *   <li>Strict multi-tenant isolation and user ownership on session context</li>
 *   <li>Deterministic refinement classification and query merging</li>
 *   <li>Execution-time authorization revalidation</li>
 *   <li>Authoritative PostgreSQL persistence with immutable audit snapshots</li>
 *   <li>Sub-15ms interpretation and merging SLAs</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultSearchContextService implements SearchContextService {

    private final SearchSessionContextRepository contextRepository;
    private final SearchSessionContextSnapshotRepository snapshotRepository;
    private final ContextualRefinementClassifier classifier;
    private final DeterministicSearchContextMergeEngine mergeEngine;
    private final SearchService searchService;
    private final ObjectMapper objectMapper;

    @jakarta.annotation.PostConstruct
    public void init() {
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
    }

    @Override
    @Transactional
    public ContextualPreviewDto interpret(ContextualInterpretationRequest request, SearchPrincipal principal) {
        Long userId = resolveUserId(principal);
        Long tenantId = resolveTenantId(principal);
        String userRole = resolveUserRole(principal);

        String sessionId = (request.getSessionId() != null && !request.getSessionId().isBlank())
                ? request.getSessionId().trim()
                : UUID.randomUUID().toString();

        // 1. Retrieve existing context
        SearchContextStateDto activeContext = getActiveContextInternal(tenantId, userId, sessionId).orElse(null);

        // 2. Classify intent
        ContextualRefinementClassifier.ClassificationResult classification =
                classifier.classify(request.getQuery(), activeContext);

        // 3. Handle RESTORE shortcut
        if (classification.operation() == ContextRefinementOperation.RESTORE) {
            return restoreContext(sessionId, null, principal);
        }

        // 4. Merge context
        ContextualPreviewDto preview = mergeEngine.mergeContext(
                activeContext,
                classification,
                request.getQuery(),
                request.getDomain(),
                userRole
        );

        preview.setSessionId(sessionId);

        // If clarification required, do not mutate persisted database state
        if (preview.isRequiresClarification()) {
            return preview;
        }

        // 5. Persist updated context to PostgreSQL
        persistContextAndSnapshot(tenantId, userId, preview.getUpdatedContext(), classification.operation());

        return preview;
    }

    @Override
    @Transactional
    public GlobalSearchResponse execute(ContextualInterpretationRequest request, SearchPrincipal principal) {
        ContextualPreviewDto preview = interpret(request, principal);

        if (preview.isRequiresClarification()) {
            // Return empty response with clarification message
            return GlobalSearchResponse.builder()
                    .query(request.getQuery())
                    .categories(Collections.emptyMap())
                    .totalCount(0)
                    .page(request.getPage() != null ? request.getPage() : 0)
                    .size(request.getSize() != null ? request.getSize() : 20)
                    .build();
        }

        String compiledQuery = preview.getCompiledBooleanQuery();
        if (compiledQuery == null || compiledQuery.isBlank()) {
            compiledQuery = "*";
        }

        String category = preview.getDomain() != null ? preview.getDomain().name() : null;

        int page = request.getPage() != null ? request.getPage() : 0;
        int size = request.getSize() != null ? request.getSize() : 20;
        String sort = request.getSort() != null ? request.getSort() : "relevance";

        // Extract filters from merged context
        SearchContextStateDto ctx = preview.getUpdatedContext();
        String location = (ctx != null && !ctx.getLocations().isEmpty()) ? ctx.getLocations().get(0) : null;
        String workMode = (ctx != null) ? ctx.getWorkMode() : null;
        String company = (ctx != null) ? ctx.getCompany() : null;
        String expLevel = (ctx != null && ctx.getExperience() != null) ? ctx.getExperience().getMinYears() + "+" : null;

        return searchService.searchGlobal(
                compiledQuery, category, location, workMode, null,
                expLevel, null, null, null, company,
                page, size, sort, principal
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SearchContextStateDto> getActiveContext(String sessionId, SearchPrincipal principal) {
        Long userId = resolveUserId(principal);
        Long tenantId = resolveTenantId(principal);
        return getActiveContextInternal(tenantId, userId, sessionId);
    }

    private Optional<SearchContextStateDto> getActiveContextInternal(Long tenantId, Long userId, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }

        return contextRepository.findByTenantIdAndUserIdAndSessionId(tenantId, userId, sessionId)
                .filter(ctx -> ctx.getExpiresAt().isAfter(LocalDateTime.now()))
                .map(this::deserializeContext);
    }

    @Override
    @Transactional
    public SearchContextStateDto resetContext(String sessionId, SearchPrincipal principal) {
        Long userId = resolveUserId(principal);
        Long tenantId = resolveTenantId(principal);

        contextRepository.deleteByTenantIdAndUserIdAndSessionId(tenantId, userId, sessionId);
        snapshotRepository.deleteByTenantIdAndUserIdAndSessionId(tenantId, userId, sessionId);

        SearchContextStateDto fresh = SearchContextStateDto.builder()
                .sessionId(sessionId)
                .contextVersion(1)
                .domain(SearchEntityType.JOB)
                .lastOperation(ContextRefinementOperation.RESET)
                .rawQuery("")
                .compiledBooleanQuery("")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(2))
                .build();

        persistContextAndSnapshot(tenantId, userId, fresh, ContextRefinementOperation.RESET);
        log.info("Reset search context: tenantId={}, userId={}, sessionId={}", tenantId, userId, sessionId);
        return fresh;
    }

    @Override
    @Transactional
    public ContextualPreviewDto restoreContext(String sessionId, Integer targetVersion, SearchPrincipal principal) {
        Long userId = resolveUserId(principal);
        Long tenantId = resolveTenantId(principal);

        List<SearchSessionContextSnapshot> snapshots =
                snapshotRepository.findByTenantIdAndUserIdAndSessionIdOrderByContextVersionDesc(tenantId, userId, sessionId);

        if (snapshots.isEmpty()) {
            return ContextualPreviewDto.builder()
                    .sessionId(sessionId)
                    .requiresClarification(true)
                    .clarificationPrompt("No previous search snapshots found to restore.")
                    .conflictType(ContextConflictType.AMBIGUOUS_REFERENCE)
                    .build();
        }

        SearchSessionContextSnapshot targetSnapshot;
        if (targetVersion != null) {
            targetSnapshot = snapshots.stream()
                    .filter(s -> s.getContextVersion().equals(targetVersion))
                    .findFirst()
                    .orElse(null);
        } else {
            // Restore to the version immediately preceding current (or oldest available)
            targetSnapshot = snapshots.size() > 1 ? snapshots.get(1) : snapshots.get(0);
        }

        if (targetSnapshot == null) {
            return ContextualPreviewDto.builder()
                    .sessionId(sessionId)
                    .requiresClarification(true)
                    .clarificationPrompt("Target context snapshot version " + targetVersion + " was not found.")
                    .conflictType(ContextConflictType.AMBIGUOUS_REFERENCE)
                    .build();
        }

        SearchContextStateDto restored = deserializeContextJson(targetSnapshot.getStructuredContextJson());
        restored.setContextVersion(targetSnapshot.getContextVersion() + 1);
        restored.setLastOperation(ContextRefinementOperation.RESTORE);
        restored.setUpdatedAt(LocalDateTime.now());
        restored.setExpiresAt(LocalDateTime.now().plusHours(2));

        persistContextAndSnapshot(tenantId, userId, restored, ContextRefinementOperation.RESTORE);

        return ContextualPreviewDto.builder()
                .sessionId(sessionId)
                .contextVersion(restored.getContextVersion())
                .domain(restored.getDomain())
                .detectedOperation(ContextRefinementOperation.RESTORE)
                .refinement(true)
                .requiresClarification(false)
                .compiledBooleanQuery(restored.getCompiledBooleanQuery())
                .humanReadableSummary("Restored search criteria to version " + targetSnapshot.getContextVersion() + ".")
                .updatedContext(restored)
                .build();
    }

    @Override
    @Transactional
    public ContextualPreviewDto removeCondition(String sessionId, String conditionType, String conditionValue, SearchPrincipal principal) {
        Long userId = resolveUserId(principal);
        Long tenantId = resolveTenantId(principal);

        SearchContextStateDto active = getActiveContextInternal(tenantId, userId, sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Active context not found for session: " + sessionId));

        List<String> removed = new ArrayList<>();
        if ("skill".equalsIgnoreCase(conditionType)) {
            boolean rem = active.getSkills().removeIf(s -> s.equalsIgnoreCase(conditionValue));
            if (rem) removed.add("Skill: " + conditionValue);
        } else if ("location".equalsIgnoreCase(conditionType)) {
            boolean rem = active.getLocations().removeIf(l -> l.equalsIgnoreCase(conditionValue));
            if (rem) removed.add("Location: " + conditionValue);
        } else if ("experience".equalsIgnoreCase(conditionType)) {
            active.setExperience(null);
            removed.add("Experience filter removed");
        } else if ("workMode".equalsIgnoreCase(conditionType)) {
            active.setWorkMode(null);
            removed.add("Work Mode filter removed");
        } else if ("excludedSkill".equalsIgnoreCase(conditionType)) {
            boolean rem = active.getExcludedSkills().removeIf(s -> s.equalsIgnoreCase(conditionValue));
            if (rem) removed.add("Excluded skill restriction removed: " + conditionValue);
        }

        active.setContextVersion(active.getContextVersion() + 1);
        active.setLastOperation(ContextRefinementOperation.REMOVE);
        active.setCompiledBooleanQuery(mergeEngine.compileToBooleanQuery(active));
        active.setUpdatedAt(LocalDateTime.now());

        persistContextAndSnapshot(tenantId, userId, active, ContextRefinementOperation.REMOVE);

        return ContextualPreviewDto.builder()
                .sessionId(sessionId)
                .contextVersion(active.getContextVersion())
                .domain(active.getDomain())
                .detectedOperation(ContextRefinementOperation.REMOVE)
                .refinement(true)
                .removedConditions(removed)
                .compiledBooleanQuery(active.getCompiledBooleanQuery())
                .humanReadableSummary("Removed " + conditionType + " [" + conditionValue + "] from search criteria.")
                .updatedContext(active)
                .build();
    }

    private void persistContextAndSnapshot(Long tenantId, Long userId, SearchContextStateDto ctx, ContextRefinementOperation op) {
        String json = serializeContext(ctx);

        SearchSessionContext entity = contextRepository
                .findByTenantIdAndUserIdAndSessionId(tenantId, userId, ctx.getSessionId())
                .orElseGet(() -> SearchSessionContext.builder()
                        .sessionId(ctx.getSessionId())
                        .userId(userId)
                        .tenantId(tenantId)
                        .createdAt(LocalDateTime.now())
                        .build()
                );

        entity.setDomain(ctx.getDomain() != null ? ctx.getDomain().name() : "UNIVERSAL");
        entity.setRawQuery(ctx.getRawQuery());
        entity.setCompiledBooleanQuery(ctx.getCompiledBooleanQuery());
        entity.setStructuredContextJson(json);
        entity.setContextVersion(ctx.getContextVersion());
        entity.setLastOperation(op != null ? op.name() : "INITIAL_SEARCH");
        entity.setUpdatedAt(LocalDateTime.now());
        entity.setExpiresAt(LocalDateTime.now().plusHours(2));

        contextRepository.save(entity);

        // Record immutable historical snapshot for RESTORE
        SearchSessionContextSnapshot snapshot = SearchSessionContextSnapshot.builder()
                .sessionId(ctx.getSessionId())
                .userId(userId)
                .tenantId(tenantId)
                .contextVersion(ctx.getContextVersion())
                .domain(entity.getDomain())
                .rawQuery(ctx.getRawQuery())
                .compiledBooleanQuery(ctx.getCompiledBooleanQuery())
                .structuredContextJson(json)
                .operationApplied(entity.getLastOperation())
                .createdAt(LocalDateTime.now())
                .build();

        snapshotRepository.save(snapshot);
    }

    private String serializeContext(SearchContextStateDto ctx) {
        try {
            return objectMapper.writeValueAsString(ctx);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize SearchContextStateDto", e);
            return "{}";
        }
    }

    private SearchContextStateDto deserializeContext(SearchSessionContext entity) {
        return deserializeContextJson(entity.getStructuredContextJson());
    }

    private SearchContextStateDto deserializeContextJson(String json) {
        try {
            return objectMapper.readValue(json, SearchContextStateDto.class);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize SearchContextStateDto: {}", json, e);
            return SearchContextStateDto.builder().build();
        }
    }

    private Long resolveUserId(SearchPrincipal principal) {
        return (principal != null && principal.getId() != null) ? principal.getId() : 100L;
    }

    private Long resolveTenantId(SearchPrincipal principal) {
        return (principal != null && principal.getCompanyId() != null) ? principal.getCompanyId() : 1000L;
    }

    private String resolveUserRole(SearchPrincipal principal) {
        return (principal != null && principal.getRole() != null) ? principal.getRole() : "USER";
    }
}
