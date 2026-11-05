package com.hyrrapp.modules.search.workspace.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.export.entity.SearchReport;
import com.hyrrapp.modules.search.export.repository.SearchReportRepository;
import com.hyrrapp.modules.search.history.entity.SearchExecutionHistory;
import com.hyrrapp.modules.search.history.repository.SearchExecutionHistoryRepository;
import com.hyrrapp.modules.search.saved.entity.SavedSearch;
import com.hyrrapp.modules.search.saved.repository.SavedSearchRepository;
import com.hyrrapp.modules.search.template.entity.SearchTemplate;
import com.hyrrapp.modules.search.template.repository.SearchTemplateRepository;
import com.hyrrapp.modules.search.workspace.dto.SearchWorkspaceDtos.*;
import com.hyrrapp.modules.search.workspace.entity.SearchWorkspaceCollection;
import com.hyrrapp.modules.search.workspace.entity.SearchWorkspaceCollectionItem;
import com.hyrrapp.modules.search.workspace.entity.SearchWorkspaceResourcePreference;
import com.hyrrapp.modules.search.workspace.entity.SearchWorkspaceUserSettings;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceResourceType;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceSortOrder;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceViewMode;
import com.hyrrapp.modules.search.workspace.repository.SearchWorkspaceCollectionItemRepository;
import com.hyrrapp.modules.search.workspace.repository.SearchWorkspaceCollectionRepository;
import com.hyrrapp.modules.search.workspace.repository.SearchWorkspaceResourcePreferenceRepository;
import com.hyrrapp.modules.search.workspace.repository.SearchWorkspaceUserSettingsRepository;
import com.hyrrapp.modules.search.workspace.service.SearchWorkspaceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchWorkspaceServiceImpl implements SearchWorkspaceService {

    private final SearchWorkspaceCollectionRepository collectionRepository;
    private final SearchWorkspaceCollectionItemRepository collectionItemRepository;
    private final SearchWorkspaceResourcePreferenceRepository resourcePreferenceRepository;
    private final SearchWorkspaceUserSettingsRepository userSettingsRepository;

    private final SavedSearchRepository savedSearchRepository;
    private final SearchTemplateRepository templateRepository;
    private final SearchReportRepository reportRepository;
    private final SearchExecutionHistoryRepository historyRepository;

    private Long requireUserId(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access search workspace.");
        }
        return principal.getId();
    }

    private Long resolveTenantId(UserPrincipal principal) {
        return 0L;
    }

    @Override
    @Transactional(readOnly = true)
    public WorkspaceOverviewDto getWorkspaceOverview(UserPrincipal principal) {
        Long userId = requireUserId(principal);

        long totalSaved = savedSearchRepository.countByOwnerUserId(userId);
        long activeAlerts = savedSearchRepository.countByOwnerUserIdAndAlertEnabled(userId, true);
        long totalTemplates = templateRepository.countByUserId(userId);
        long totalReports = reportRepository.countByUserIdAndDeletedAtIsNull(userId);
        long totalCollections = collectionRepository.countByUserId(userId);
        long totalPinned = resourcePreferenceRepository.countByUserIdAndPinnedTrue(userId);
        long totalFavorites = resourcePreferenceRepository.countByUserIdAndFavoriteTrue(userId);

        List<WorkspaceResourceItemDto> pinnedResources = listPinned(principal);
        List<WorkspaceResourceItemDto> favoriteResources = listFavorites(principal);
        List<WorkspaceActivityItemDto> recentActivity = getRecentActivity(principal, 8);
        List<WorkspaceCollectionDto> recentCollections = listCollections(principal).stream()
                .limit(5)
                .collect(Collectors.toList());
        WorkspaceUserSettingsDto settings = getUserSettings(principal);

        return WorkspaceOverviewDto.builder()
                .totalSavedSearches(totalSaved)
                .totalTemplates(totalTemplates)
                .activeAlerts(activeAlerts)
                .totalReports(totalReports)
                .totalCollections(totalCollections)
                .totalPinned(totalPinned)
                .totalFavorites(totalFavorites)
                .pinnedResources(pinnedResources)
                .favoriteResources(favoriteResources)
                .recentActivity(recentActivity)
                .recentCollections(recentCollections)
                .settings(settings)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkspaceCollectionDto> listCollections(UserPrincipal principal) {
        Long userId = requireUserId(principal);
        List<SearchWorkspaceCollection> collections = collectionRepository.findByUserIdOrderByUpdatedAtDesc(userId);

        return collections.stream().map(c -> {
            long count = collectionItemRepository.countByCollectionId(c.getCollectionId());
            return WorkspaceCollectionDto.builder()
                    .collectionId(c.getCollectionId())
                    .name(c.getName())
                    .description(c.getDescription())
                    .color(c.getColor())
                    .icon(c.getIcon())
                    .itemCount(count)
                    .createdAt(c.getCreatedAt())
                    .updatedAt(c.getUpdatedAt())
                    .items(Collections.emptyList())
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public WorkspaceCollectionDto getCollection(UserPrincipal principal, String collectionId) {
        Long userId = requireUserId(principal);
        SearchWorkspaceCollection collection = collectionRepository.findByCollectionIdAndUserId(collectionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search workspace collection not found: " + collectionId));

        List<SearchWorkspaceCollectionItem> items = collectionItemRepository.findByCollectionIdOrderByDisplayOrderAsc(collectionId);
        List<WorkspaceCollectionItemDto> resolvedItems = items.stream().map(item -> resolveCollectionItem(userId, item)).collect(Collectors.toList());

        return WorkspaceCollectionDto.builder()
                .collectionId(collection.getCollectionId())
                .name(collection.getName())
                .description(collection.getDescription())
                .color(collection.getColor())
                .icon(collection.getIcon())
                .itemCount(resolvedItems.size())
                .createdAt(collection.getCreatedAt())
                .updatedAt(collection.getUpdatedAt())
                .items(resolvedItems)
                .build();
    }

    @Override
    @Transactional
    public WorkspaceCollectionDto createCollection(UserPrincipal principal, CreateWorkspaceCollectionRequest request) {
        Long userId = requireUserId(principal);
        Long tenantId = resolveTenantId(principal);

        if (request == null || request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Collection name is required.");
        }

        String collectionId = "col_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        LocalDateTime now = LocalDateTime.now();

        SearchWorkspaceCollection collection = SearchWorkspaceCollection.builder()
                .collectionId(collectionId)
                .userId(userId)
                .tenantId(tenantId)
                .name(request.getName().trim())
                .description(request.getDescription())
                .color(request.getColor() != null && !request.getColor().isBlank() ? request.getColor() : "#4F46E5")
                .icon(request.getIcon() != null && !request.getIcon().isBlank() ? request.getIcon() : "folder")
                .createdAt(now)
                .updatedAt(now)
                .build();

        SearchWorkspaceCollection saved = collectionRepository.save(collection);
        log.info("Created search workspace collection '{}' ({}) for user {}", saved.getName(), saved.getCollectionId(), userId);

        return WorkspaceCollectionDto.builder()
                .collectionId(saved.getCollectionId())
                .name(saved.getName())
                .description(saved.getDescription())
                .color(saved.getColor())
                .icon(saved.getIcon())
                .itemCount(0)
                .createdAt(saved.getCreatedAt())
                .updatedAt(saved.getUpdatedAt())
                .items(Collections.emptyList())
                .build();
    }

    @Override
    @Transactional
    public WorkspaceCollectionDto updateCollection(UserPrincipal principal, String collectionId, UpdateWorkspaceCollectionRequest request) {
        Long userId = requireUserId(principal);
        SearchWorkspaceCollection collection = collectionRepository.findByCollectionIdAndUserId(collectionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search workspace collection not found: " + collectionId));

        if (request == null || request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Collection name is required.");
        }

        collection.setName(request.getName().trim());
        if (request.getDescription() != null) {
            collection.setDescription(request.getDescription());
        }
        if (request.getColor() != null && !request.getColor().isBlank()) {
            collection.setColor(request.getColor());
        }
        if (request.getIcon() != null && !request.getIcon().isBlank()) {
            collection.setIcon(request.getIcon());
        }
        collection.setUpdatedAt(LocalDateTime.now());

        SearchWorkspaceCollection saved = collectionRepository.save(collection);
        return getCollection(principal, saved.getCollectionId());
    }

    @Override
    @Transactional
    public void deleteCollection(UserPrincipal principal, String collectionId) {
        Long userId = requireUserId(principal);
        SearchWorkspaceCollection collection = collectionRepository.findByCollectionIdAndUserId(collectionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search workspace collection not found: " + collectionId));

        // Delete all items in the collection. Note: This NEVER touches the underlying saved searches, templates, or reports.
        collectionItemRepository.deleteByCollectionId(collectionId);
        collectionRepository.delete(collection);
        log.info("Deleted workspace collection {} (items purged, underlying resources preserved) for user {}", collectionId, userId);
    }

    @Override
    @Transactional
    public WorkspaceCollectionItemDto addResourceToCollection(UserPrincipal principal, String collectionId, AddResourceToCollectionRequest request) {
        Long userId = requireUserId(principal);
        Long tenantId = resolveTenantId(principal);

        SearchWorkspaceCollection collection = collectionRepository.findByCollectionIdAndUserId(collectionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search workspace collection not found: " + collectionId));

        if (request == null || request.getResourceType() == null || request.getResourceId() == null || request.getResourceId().isBlank()) {
            throw new IllegalArgumentException("Valid resource type and resource ID are required.");
        }

        // Verify resource existence and user ownership
        verifyResourceOwnership(userId, request.getResourceType(), request.getResourceId(), collectionId);

        // Check if already in collection
        Optional<SearchWorkspaceCollectionItem> existingOpt = collectionItemRepository.findByCollectionIdAndResourceTypeAndResourceId(
                collectionId, request.getResourceType(), request.getResourceId());

        SearchWorkspaceCollectionItem item;
        if (existingOpt.isPresent()) {
            item = existingOpt.get();
            if (request.getNotes() != null) {
                item.setNotes(request.getNotes());
            }
            if (request.getDisplayOrder() != null) {
                item.setDisplayOrder(request.getDisplayOrder());
            }
            item = collectionItemRepository.save(item);
        } else {
            int nextOrder = request.getDisplayOrder() != null ? request.getDisplayOrder() : (int) collectionItemRepository.countByCollectionId(collectionId);
            String itemId = "item_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);

            item = SearchWorkspaceCollectionItem.builder()
                    .itemId(itemId)
                    .collectionId(collectionId)
                    .resourceType(request.getResourceType())
                    .resourceId(request.getResourceId())
                    .userId(userId)
                    .tenantId(tenantId)
                    .displayOrder(nextOrder)
                    .notes(request.getNotes())
                    .addedAt(LocalDateTime.now())
                    .build();
            item = collectionItemRepository.save(item);
        }

        collection.setUpdatedAt(LocalDateTime.now());
        collectionRepository.save(collection);

        return resolveCollectionItem(userId, item);
    }

    @Override
    @Transactional
    public void removeResourceFromCollection(UserPrincipal principal, String collectionId, String itemId) {
        Long userId = requireUserId(principal);
        SearchWorkspaceCollection collection = collectionRepository.findByCollectionIdAndUserId(collectionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search workspace collection not found: " + collectionId));

        collectionItemRepository.deleteByCollectionIdAndItemIdAndUserId(collectionId, itemId, userId);
        collection.setUpdatedAt(LocalDateTime.now());
        collectionRepository.save(collection);
        log.info("Removed item {} from collection {} for user {}", itemId, collectionId, userId);
    }

    @Override
    @Transactional
    public void reorderCollectionItems(UserPrincipal principal, String collectionId, ReorderCollectionItemsRequest request) {
        Long userId = requireUserId(principal);
        SearchWorkspaceCollection collection = collectionRepository.findByCollectionIdAndUserId(collectionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search workspace collection not found: " + collectionId));

        if (request == null || request.getItemIdsInOrder() == null) {
            return;
        }

        List<SearchWorkspaceCollectionItem> items = collectionItemRepository.findByCollectionIdOrderByDisplayOrderAsc(collectionId);
        Map<String, SearchWorkspaceCollectionItem> itemMap = items.stream()
                .collect(Collectors.toMap(SearchWorkspaceCollectionItem::getItemId, it -> it, (a, b) -> a));

        List<String> orderedIds = request.getItemIdsInOrder();
        for (int i = 0; i < orderedIds.size(); i++) {
            SearchWorkspaceCollectionItem item = itemMap.get(orderedIds.get(i));
            if (item != null) {
                item.setDisplayOrder(i);
                collectionItemRepository.save(item);
            }
        }

        collection.setUpdatedAt(LocalDateTime.now());
        collectionRepository.save(collection);
    }

    @Override
    @Transactional
    public WorkspaceResourceItemDto toggleResourcePreference(UserPrincipal principal, ToggleResourcePreferenceRequest request) {
        Long userId = requireUserId(principal);
        Long tenantId = resolveTenantId(principal);

        if (request == null || request.getResourceType() == null || request.getResourceId() == null) {
            throw new IllegalArgumentException("Resource type and resource ID are required.");
        }

        Optional<SearchWorkspaceResourcePreference> prefOpt = resourcePreferenceRepository.findByUserIdAndResourceTypeAndResourceId(
                userId, request.getResourceType(), request.getResourceId());

        SearchWorkspaceResourcePreference pref;
        LocalDateTime now = LocalDateTime.now();

        if (prefOpt.isPresent()) {
            pref = prefOpt.get();
            if (request.getFavorite() != null) {
                pref.setFavorite(request.getFavorite());
            }
            if (request.getPinned() != null) {
                pref.setPinned(request.getPinned());
            }
            pref.setUpdatedAt(now);
            pref = resourcePreferenceRepository.save(pref);
        } else {
            pref = SearchWorkspaceResourcePreference.builder()
                    .userId(userId)
                    .tenantId(tenantId)
                    .resourceType(request.getResourceType())
                    .resourceId(request.getResourceId())
                    .favorite(Boolean.TRUE.equals(request.getFavorite()))
                    .pinned(Boolean.TRUE.equals(request.getPinned()))
                    .lastAccessedAt(now)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            pref = resourcePreferenceRepository.save(pref);
        }

        return resolveResourceDetails(userId, pref.getResourceType(), pref.getResourceId(), pref);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkspaceResourceItemDto> listFavorites(UserPrincipal principal) {
        Long userId = requireUserId(principal);
        List<SearchWorkspaceResourcePreference> favorites = resourcePreferenceRepository.findByUserIdAndFavoriteTrueOrderByUpdatedAtDesc(userId);

        return favorites.stream()
                .map(p -> resolveResourceDetails(userId, p.getResourceType(), p.getResourceId(), p))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkspaceResourceItemDto> listPinned(UserPrincipal principal) {
        Long userId = requireUserId(principal);
        List<SearchWorkspaceResourcePreference> pinned = resourcePreferenceRepository.findByUserIdAndPinnedTrueOrderByUpdatedAtDesc(userId);

        return pinned.stream()
                .map(p -> resolveResourceDetails(userId, p.getResourceType(), p.getResourceId(), p))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkspaceResourceItemDto> searchWorkspaceResources(
            UserPrincipal principal,
            String query,
            WorkspaceResourceType type,
            Boolean favoriteOnly,
            Boolean pinnedOnly,
            WorkspaceSortOrder sort
    ) {
        Long userId = requireUserId(principal);

        // Fetch all preferences for quick lookup
        Map<String, SearchWorkspaceResourcePreference> prefMap = resourcePreferenceRepository.findByUserId(userId).stream()
                .collect(Collectors.toMap(p -> p.getResourceType().name() + ":" + p.getResourceId(), p -> p, (a, b) -> a));

        List<WorkspaceResourceItemDto> allItems = new ArrayList<>();

        // 1. Saved searches
        if (type == null || type == WorkspaceResourceType.SAVED_SEARCH) {
            List<SavedSearch> savedSearches = savedSearchRepository.findByOwnerUserId(userId);
            for (SavedSearch ss : savedSearches) {
                SearchWorkspaceResourcePreference pref = prefMap.get(WorkspaceResourceType.SAVED_SEARCH.name() + ":" + ss.getSearchId());
                allItems.add(WorkspaceResourceItemDto.builder()
                        .resourceType(WorkspaceResourceType.SAVED_SEARCH)
                        .resourceId(ss.getSearchId())
                        .title(ss.getName())
                        .description(ss.getDescription())
                        .domain(ss.getDomain())
                        .category("SAVED_SEARCH")
                        .createdAt(ss.getCreatedAt())
                        .lastAccessedAt(pref != null ? pref.getLastAccessedAt() : ss.getLastExecutedAt())
                        .favorite(pref != null && Boolean.TRUE.equals(pref.getFavorite()))
                        .pinned(pref != null && Boolean.TRUE.equals(pref.getPinned()))
                        .status(Boolean.TRUE.equals(ss.getAlertEnabled()) ? "ALERT_ACTIVE" : ss.getStatus())
                        .build());
            }
        }

        // 2. Search templates
        if (type == null || type == WorkspaceResourceType.SEARCH_TEMPLATE) {
            List<SearchTemplate> templates = templateRepository.findByUserId(userId);
            for (SearchTemplate tmpl : templates) {
                SearchWorkspaceResourcePreference pref = prefMap.get(WorkspaceResourceType.SEARCH_TEMPLATE.name() + ":" + tmpl.getTemplateId());
                allItems.add(WorkspaceResourceItemDto.builder()
                        .resourceType(WorkspaceResourceType.SEARCH_TEMPLATE)
                        .resourceId(tmpl.getTemplateId())
                        .title(tmpl.getName())
                        .description(tmpl.getDescription())
                        .domain(tmpl.getDomain())
                        .category(tmpl.getCategory())
                        .createdAt(tmpl.getCreatedAt())
                        .lastAccessedAt(pref != null ? pref.getLastAccessedAt() : tmpl.getUpdatedAt())
                        .favorite(pref != null && Boolean.TRUE.equals(pref.getFavorite()))
                        .pinned(pref != null && Boolean.TRUE.equals(pref.getPinned()))
                        .status("ACTIVE")
                        .build());
            }
        }

        // 3. Search reports
        if (type == null || type == WorkspaceResourceType.SEARCH_REPORT) {
            List<SearchReport> reports = reportRepository.findByUserIdAndDeletedAtIsNull(userId);
            for (SearchReport rpt : reports) {
                SearchWorkspaceResourcePreference pref = prefMap.get(WorkspaceResourceType.SEARCH_REPORT.name() + ":" + rpt.getReportId());
                allItems.add(WorkspaceResourceItemDto.builder()
                        .resourceType(WorkspaceResourceType.SEARCH_REPORT)
                        .resourceId(rpt.getReportId())
                        .title(rpt.getReportName())
                        .description(rpt.getDescription())
                        .domain("REPORT")
                        .category(rpt.getFileFormat() != null ? rpt.getFileFormat().name() : "EXPORT")
                        .createdAt(rpt.getCreatedAt())
                        .lastAccessedAt(pref != null ? pref.getLastAccessedAt() : rpt.getCreatedAt())
                        .favorite(pref != null && Boolean.TRUE.equals(pref.getFavorite()))
                        .pinned(pref != null && Boolean.TRUE.equals(pref.getPinned()))
                        .status(rpt.getDeletedAt() == null ? "ACTIVE" : "EXPIRED")
                        .build());
            }
        }

        // 4. Collections
        if (type == null || type == WorkspaceResourceType.SEARCH_COLLECTION) {
            List<SearchWorkspaceCollection> collections = collectionRepository.findByUserIdOrderByUpdatedAtDesc(userId);
            for (SearchWorkspaceCollection col : collections) {
                SearchWorkspaceResourcePreference pref = prefMap.get(WorkspaceResourceType.SEARCH_COLLECTION.name() + ":" + col.getCollectionId());
                allItems.add(WorkspaceResourceItemDto.builder()
                        .resourceType(WorkspaceResourceType.SEARCH_COLLECTION)
                        .resourceId(col.getCollectionId())
                        .title(col.getName())
                        .description(col.getDescription())
                        .domain("COLLECTION")
                        .category("COLLECTION")
                        .createdAt(col.getCreatedAt())
                        .lastAccessedAt(pref != null ? pref.getLastAccessedAt() : col.getUpdatedAt())
                        .favorite(pref != null && Boolean.TRUE.equals(pref.getFavorite()))
                        .pinned(pref != null && Boolean.TRUE.equals(pref.getPinned()))
                        .status("ACTIVE")
                        .build());
            }
        }

        // Apply filters
        List<WorkspaceResourceItemDto> filtered = allItems.stream()
                .filter(item -> {
                    if (Boolean.TRUE.equals(favoriteOnly) && !item.isFavorite()) {
                        return false;
                    }
                    if (Boolean.TRUE.equals(pinnedOnly) && !item.isPinned()) {
                        return false;
                    }
                    if (query != null && !query.trim().isEmpty()) {
                        String q = query.trim().toLowerCase();
                        boolean matchesTitle = item.getTitle() != null && item.getTitle().toLowerCase().contains(q);
                        boolean matchesDesc = item.getDescription() != null && item.getDescription().toLowerCase().contains(q);
                        boolean matchesDomain = item.getDomain() != null && item.getDomain().toLowerCase().contains(q);
                        boolean matchesCategory = item.getCategory() != null && item.getCategory().toLowerCase().contains(q);
                        return matchesTitle || matchesDesc || matchesDomain || matchesCategory;
                    }
                    return true;
                })
                .collect(Collectors.toList());

        // Apply sorting
        WorkspaceSortOrder effectiveSort = sort != null ? sort : WorkspaceSortOrder.MODIFIED_DESC;
        Comparator<WorkspaceResourceItemDto> comparator;

        switch (effectiveSort) {
            case NAME_ASC:
                comparator = Comparator.comparing(item -> item.getTitle() != null ? item.getTitle().toLowerCase() : "");
                break;
            case NAME_DESC:
                comparator = Comparator.comparing((WorkspaceResourceItemDto item) -> item.getTitle() != null ? item.getTitle().toLowerCase() : "").reversed();
                break;
            case CREATED_DESC:
                comparator = Comparator.comparing(WorkspaceResourceItemDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
                break;
            case LAST_ACCESSED_DESC:
                comparator = Comparator.comparing(WorkspaceResourceItemDto::getLastAccessedAt, Comparator.nullsLast(Comparator.reverseOrder()));
                break;
            case MOST_FREQUENT:
                comparator = Comparator.comparing(WorkspaceResourceItemDto::isPinned).reversed()
                        .thenComparing(WorkspaceResourceItemDto::isFavorite).reversed()
                        .thenComparing(WorkspaceResourceItemDto::getLastAccessedAt, Comparator.nullsLast(Comparator.reverseOrder()));
                break;
            case MODIFIED_DESC:
            default:
                comparator = Comparator.comparing(
                        (WorkspaceResourceItemDto item) -> item.getLastAccessedAt() != null ? item.getLastAccessedAt() : item.getCreatedAt(),
                        Comparator.nullsLast(Comparator.reverseOrder())
                );
                break;
        }

        filtered.sort(comparator);
        return filtered;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkspaceActivityItemDto> getRecentActivity(UserPrincipal principal, int limit) {
        Long userId = requireUserId(principal);
        int maxItems = Math.max(1, Math.min(limit, 50));

        List<WorkspaceActivityItemDto> activities = new ArrayList<>();

        // 1. Recent Search Executions
        try {
            historyRepository.findByUserId(userId, PageRequest.of(0, maxItems)).getContent().forEach(h -> {
                activities.add(WorkspaceActivityItemDto.builder()
                        .activityId("act_hx_" + h.getExecutionId())
                        .activityType("SEARCH_EXECUTED")
                        .title(h.getTitle() != null && !h.getTitle().isBlank() ? h.getTitle() : h.getQueryText())
                        .description("Executed search in domain " + h.getDomain() + " returning " + h.getResultCount() + " results")
                        .timestamp(h.getExecutedAt() != null ? h.getExecutedAt() : LocalDateTime.now())
                        .resourceType(WorkspaceResourceType.SEARCH_HISTORY_ENTRY)
                        .resourceId(h.getExecutionId())
                        .build());
            });
        } catch (Exception e) {
            log.warn("Error gathering recent search history for user {}: {}", userId, e.getMessage());
        }

        // 2. Recent Reports
        try {
            reportRepository.findActiveByUserId(userId, PageRequest.of(0, maxItems)).getContent().forEach(r -> {
                activities.add(WorkspaceActivityItemDto.builder()
                        .activityId("act_rpt_" + r.getReportId())
                        .activityType("REPORT_GENERATED")
                        .title(r.getReportName())
                        .description("Exported " + r.getRecordCount() + " records as " + r.getFileFormat())
                        .timestamp(r.getCreatedAt() != null ? r.getCreatedAt() : LocalDateTime.now())
                        .resourceType(WorkspaceResourceType.SEARCH_REPORT)
                        .resourceId(r.getReportId())
                        .build());
            });
        } catch (Exception e) {
            log.warn("Error gathering recent reports for user {}: {}", userId, e.getMessage());
        }

        // 3. Recent Saved Searches
        try {
            savedSearchRepository.findByOwnerUserId(userId, PageRequest.of(0, maxItems)).getContent().forEach(s -> {
                activities.add(WorkspaceActivityItemDto.builder()
                        .activityId("act_ss_" + s.getSearchId())
                        .activityType("SAVED_SEARCH_MODIFIED")
                        .title(s.getName())
                        .description("Saved search configured with alerts: " + (Boolean.TRUE.equals(s.getAlertEnabled()) ? s.getAlertFrequency() : "Off"))
                        .timestamp(s.getUpdatedAt() != null ? s.getUpdatedAt() : s.getCreatedAt())
                        .resourceType(WorkspaceResourceType.SAVED_SEARCH)
                        .resourceId(s.getSearchId())
                        .build());
            });
        } catch (Exception e) {
            log.warn("Error gathering recent saved searches for user {}: {}", userId, e.getMessage());
        }

        // 4. Recent Templates
        try {
            templateRepository.findByUserId(userId, PageRequest.of(0, maxItems)).getContent().forEach(t -> {
                activities.add(WorkspaceActivityItemDto.builder()
                        .activityId("act_tmpl_" + t.getTemplateId())
                        .activityType("TEMPLATE_UPDATED")
                        .title(t.getName())
                        .description("Search template in category " + t.getCategory())
                        .timestamp(t.getUpdatedAt() != null ? t.getUpdatedAt() : t.getCreatedAt())
                        .resourceType(WorkspaceResourceType.SEARCH_TEMPLATE)
                        .resourceId(t.getTemplateId())
                        .build());
            });
        } catch (Exception e) {
            log.warn("Error gathering recent templates for user {}: {}", userId, e.getMessage());
        }

        activities.sort(Comparator.comparing(WorkspaceActivityItemDto::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        return activities.stream().limit(maxItems).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public WorkspaceUserSettingsDto getUserSettings(UserPrincipal principal) {
        Long userId = requireUserId(principal);
        SearchWorkspaceUserSettings settings = userSettingsRepository.findByUserId(userId)
                .orElseGet(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    SearchWorkspaceUserSettings defaultSettings = SearchWorkspaceUserSettings.builder()
                            .userId(userId)
                            .tenantId(resolveTenantId(principal))
                            .defaultView(WorkspaceViewMode.OVERVIEW)
                            .preferredSort(WorkspaceSortOrder.MODIFIED_DESC)
                            .compactView(false)
                            .updatedAt(now)
                            .build();
                    return userSettingsRepository.save(defaultSettings);
                });

        return WorkspaceUserSettingsDto.builder()
                .defaultView(settings.getDefaultView())
                .preferredSort(settings.getPreferredSort())
                .defaultCollectionId(settings.getDefaultCollectionId())
                .compactView(Boolean.TRUE.equals(settings.getCompactView()))
                .updatedAt(settings.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
    public WorkspaceUserSettingsDto updateUserSettings(UserPrincipal principal, UpdateWorkspaceUserSettingsRequest request) {
        Long userId = requireUserId(principal);
        SearchWorkspaceUserSettings settings = userSettingsRepository.findByUserId(userId)
                .orElseGet(() -> SearchWorkspaceUserSettings.builder()
                        .userId(userId)
                        .tenantId(resolveTenantId(principal))
                        .updatedAt(LocalDateTime.now())
                        .build());

        if (request != null) {
            if (request.getDefaultView() != null) {
                settings.setDefaultView(request.getDefaultView());
            }
            if (request.getPreferredSort() != null) {
                settings.setPreferredSort(request.getPreferredSort());
            }
            if (request.getDefaultCollectionId() != null) {
                settings.setDefaultCollectionId(request.getDefaultCollectionId());
            }
            if (request.getCompactView() != null) {
                settings.setCompactView(request.getCompactView());
            }
        }
        settings.setUpdatedAt(LocalDateTime.now());
        SearchWorkspaceUserSettings saved = userSettingsRepository.save(settings);

        return WorkspaceUserSettingsDto.builder()
                .defaultView(saved.getDefaultView())
                .preferredSort(saved.getPreferredSort())
                .defaultCollectionId(saved.getDefaultCollectionId())
                .compactView(Boolean.TRUE.equals(saved.getCompactView()))
                .updatedAt(saved.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
    public void recordResourceAccess(UserPrincipal principal, WorkspaceResourceType resourceType, String resourceId) {
        Long userId = requireUserId(principal);
        Long tenantId = resolveTenantId(principal);
        LocalDateTime now = LocalDateTime.now();

        SearchWorkspaceResourcePreference pref = resourcePreferenceRepository.findByUserIdAndResourceTypeAndResourceId(
                userId, resourceType, resourceId)
                .orElseGet(() -> SearchWorkspaceResourcePreference.builder()
                        .userId(userId)
                        .tenantId(tenantId)
                        .resourceType(resourceType)
                        .resourceId(resourceId)
                        .favorite(false)
                        .pinned(false)
                        .createdAt(now)
                        .updatedAt(now)
                        .build());

        pref.setLastAccessedAt(now);
        pref.setUpdatedAt(now);
        resourcePreferenceRepository.save(pref);
    }

    // --- Helper Methods ---

    private void verifyResourceOwnership(Long userId, WorkspaceResourceType type, String resourceId, String currentCollectionId) {
        switch (type) {
            case SAVED_SEARCH:
                if (savedSearchRepository.findBySearchIdAndOwnerUserId(resourceId, userId).isEmpty()) {
                    throw new ResourceNotFoundException("Saved search not found or unauthorized: " + resourceId);
                }
                break;
            case SEARCH_TEMPLATE:
                if (templateRepository.findByTemplateIdAndUserId(resourceId, userId).isEmpty()) {
                    throw new ResourceNotFoundException("Search template not found or unauthorized: " + resourceId);
                }
                break;
            case SEARCH_REPORT:
                if (reportRepository.findByReportIdAndUserId(resourceId, userId).isEmpty()) {
                    throw new ResourceNotFoundException("Search report not found or unauthorized: " + resourceId);
                }
                break;
            case SEARCH_HISTORY_ENTRY:
                if (historyRepository.findByExecutionIdAndUserId(resourceId, userId).isEmpty()) {
                    throw new ResourceNotFoundException("Search history entry not found or unauthorized: " + resourceId);
                }
                break;
            case SEARCH_COLLECTION:
                if (resourceId.equals(currentCollectionId)) {
                    throw new IllegalArgumentException("Cannot add a collection to itself.");
                }
                if (collectionRepository.findByCollectionIdAndUserId(resourceId, userId).isEmpty()) {
                    throw new ResourceNotFoundException("Search collection not found or unauthorized: " + resourceId);
                }
                break;
            default:
                throw new IllegalArgumentException("Unsupported resource type: " + type);
        }
    }

    private WorkspaceCollectionItemDto resolveCollectionItem(Long userId, SearchWorkspaceCollectionItem item) {
        String title = "[Deleted Resource]";
        String description = "";
        String domain = "GENERAL";
        String status = "UNAVAILABLE";

        switch (item.getResourceType()) {
            case SAVED_SEARCH:
                Optional<SavedSearch> ssOpt = savedSearchRepository.findBySearchIdAndOwnerUserId(item.getResourceId(), userId);
                if (ssOpt.isPresent()) {
                    SavedSearch ss = ssOpt.get();
                    title = ss.getName();
                    description = ss.getDescription();
                    domain = ss.getDomain();
                    status = Boolean.TRUE.equals(ss.getAlertEnabled()) ? "ALERT_ACTIVE" : ss.getStatus();
                }
                break;
            case SEARCH_TEMPLATE:
                Optional<SearchTemplate> tmplOpt = templateRepository.findByTemplateIdAndUserId(item.getResourceId(), userId);
                if (tmplOpt.isPresent()) {
                    SearchTemplate tmpl = tmplOpt.get();
                    title = tmpl.getName();
                    description = tmpl.getDescription();
                    domain = tmpl.getDomain();
                    status = "ACTIVE";
                }
                break;
            case SEARCH_REPORT:
                Optional<SearchReport> rptOpt = reportRepository.findByReportIdAndUserId(item.getResourceId(), userId);
                if (rptOpt.isPresent()) {
                    SearchReport rpt = rptOpt.get();
                    title = rpt.getReportName();
                    description = rpt.getDescription();
                    domain = "REPORT";
                    status = rpt.getDeletedAt() == null ? "ACTIVE" : "EXPIRED";
                }
                break;
            case SEARCH_HISTORY_ENTRY:
                Optional<SearchExecutionHistory> histOpt = historyRepository.findByExecutionIdAndUserId(item.getResourceId(), userId);
                if (histOpt.isPresent()) {
                    SearchExecutionHistory hist = histOpt.get();
                    title = hist.getTitle() != null && !hist.getTitle().isBlank() ? hist.getTitle() : hist.getQueryText();
                    description = hist.getFiltersSummary();
                    domain = hist.getDomain();
                    status = hist.getStatus();
                }
                break;
            case SEARCH_COLLECTION:
                Optional<SearchWorkspaceCollection> colOpt = collectionRepository.findByCollectionIdAndUserId(item.getResourceId(), userId);
                if (colOpt.isPresent()) {
                    SearchWorkspaceCollection col = colOpt.get();
                    title = col.getName();
                    description = col.getDescription();
                    domain = "COLLECTION";
                    status = "ACTIVE";
                }
                break;
        }

        return WorkspaceCollectionItemDto.builder()
                .itemId(item.getItemId())
                .collectionId(item.getCollectionId())
                .resourceType(item.getResourceType())
                .resourceId(item.getResourceId())
                .displayOrder(item.getDisplayOrder())
                .notes(item.getNotes())
                .addedAt(item.getAddedAt())
                .resolvedTitle(title)
                .resolvedDescription(description)
                .resolvedDomain(domain)
                .status(status)
                .build();
    }

    private WorkspaceResourceItemDto resolveResourceDetails(
            Long userId,
            WorkspaceResourceType resourceType,
            String resourceId,
            SearchWorkspaceResourcePreference pref
    ) {
        String title = "[Deleted Resource]";
        String description = "";
        String domain = "GENERAL";
        String category = resourceType.name();
        String status = "UNAVAILABLE";
        LocalDateTime createdAt = pref != null ? pref.getCreatedAt() : LocalDateTime.now();

        switch (resourceType) {
            case SAVED_SEARCH:
                Optional<SavedSearch> ssOpt = savedSearchRepository.findBySearchIdAndOwnerUserId(resourceId, userId);
                if (ssOpt.isPresent()) {
                    SavedSearch ss = ssOpt.get();
                    title = ss.getName();
                    description = ss.getDescription();
                    domain = ss.getDomain();
                    category = "SAVED_SEARCH";
                    status = Boolean.TRUE.equals(ss.getAlertEnabled()) ? "ALERT_ACTIVE" : ss.getStatus();
                    createdAt = ss.getCreatedAt();
                } else {
                    return null;
                }
                break;
            case SEARCH_TEMPLATE:
                Optional<SearchTemplate> tmplOpt = templateRepository.findByTemplateIdAndUserId(resourceId, userId);
                if (tmplOpt.isPresent()) {
                    SearchTemplate tmpl = tmplOpt.get();
                    title = tmpl.getName();
                    description = tmpl.getDescription();
                    domain = tmpl.getDomain();
                    category = tmpl.getCategory();
                    status = "ACTIVE";
                    createdAt = tmpl.getCreatedAt();
                } else {
                    return null;
                }
                break;
            case SEARCH_REPORT:
                Optional<SearchReport> rptOpt = reportRepository.findByReportIdAndUserId(resourceId, userId);
                if (rptOpt.isPresent() && rptOpt.get().getDeletedAt() == null) {
                    SearchReport rpt = rptOpt.get();
                    title = rpt.getReportName();
                    description = rpt.getDescription();
                    domain = "REPORT";
                    category = rpt.getFileFormat() != null ? rpt.getFileFormat().name() : "EXPORT";
                    status = "ACTIVE";
                    createdAt = rpt.getCreatedAt();
                } else {
                    return null;
                }
                break;
            case SEARCH_HISTORY_ENTRY:
                Optional<SearchExecutionHistory> histOpt = historyRepository.findByExecutionIdAndUserId(resourceId, userId);
                if (histOpt.isPresent()) {
                    SearchExecutionHistory hist = histOpt.get();
                    title = hist.getTitle() != null && !hist.getTitle().isBlank() ? hist.getTitle() : hist.getQueryText();
                    description = hist.getFiltersSummary();
                    domain = hist.getDomain();
                    category = "HISTORY";
                    status = hist.getStatus();
                    createdAt = hist.getExecutedAt();
                } else {
                    return null;
                }
                break;
            case SEARCH_COLLECTION:
                Optional<SearchWorkspaceCollection> colOpt = collectionRepository.findByCollectionIdAndUserId(resourceId, userId);
                if (colOpt.isPresent()) {
                    SearchWorkspaceCollection col = colOpt.get();
                    title = col.getName();
                    description = col.getDescription();
                    domain = "COLLECTION";
                    category = "COLLECTION";
                    status = "ACTIVE";
                    createdAt = col.getCreatedAt();
                } else {
                    return null;
                }
                break;
        }

        return WorkspaceResourceItemDto.builder()
                .resourceType(resourceType)
                .resourceId(resourceId)
                .title(title)
                .description(description)
                .domain(domain)
                .category(category)
                .createdAt(createdAt)
                .lastAccessedAt(pref != null ? pref.getLastAccessedAt() : createdAt)
                .favorite(pref != null && Boolean.TRUE.equals(pref.getFavorite()))
                .pinned(pref != null && Boolean.TRUE.equals(pref.getPinned()))
                .status(status)
                .build();
    }
}
