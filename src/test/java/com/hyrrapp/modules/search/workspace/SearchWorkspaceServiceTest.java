package com.hyrrapp.modules.search.workspace;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.export.entity.SearchReport;
import com.hyrrapp.modules.search.export.enums.ExportFileFormat;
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
import com.hyrrapp.modules.search.workspace.service.impl.SearchWorkspaceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchWorkspaceServiceTest {

    @Mock
    private SearchWorkspaceCollectionRepository collectionRepository;
    @Mock
    private SearchWorkspaceCollectionItemRepository collectionItemRepository;
    @Mock
    private SearchWorkspaceResourcePreferenceRepository resourcePreferenceRepository;
    @Mock
    private SearchWorkspaceUserSettingsRepository userSettingsRepository;

    @Mock
    private SavedSearchRepository savedSearchRepository;
    @Mock
    private SearchTemplateRepository templateRepository;
    @Mock
    private SearchReportRepository reportRepository;
    @Mock
    private SearchExecutionHistoryRepository historyRepository;

    @InjectMocks
    private SearchWorkspaceServiceImpl workspaceService;

    private UserPrincipal testPrincipal;
    private final Long userId = 42L;

    @BeforeEach
    void setUp() {
        testPrincipal = mock(UserPrincipal.class);
        lenient().when(testPrincipal.getId()).thenReturn(userId);
    }

    @Test
    @DisplayName("getWorkspaceOverview should aggregate counts, quick access, and settings")
    void testGetWorkspaceOverview() {
        when(savedSearchRepository.countByOwnerUserId(userId)).thenReturn(10L);
        when(savedSearchRepository.countByOwnerUserIdAndAlertEnabled(userId, true)).thenReturn(3L);
        when(templateRepository.countByUserId(userId)).thenReturn(5L);
        when(reportRepository.countByUserIdAndDeletedAtIsNull(userId)).thenReturn(8L);
        when(collectionRepository.countByUserId(userId)).thenReturn(4L);
        when(resourcePreferenceRepository.countByUserIdAndPinnedTrue(userId)).thenReturn(2L);
        when(resourcePreferenceRepository.countByUserIdAndFavoriteTrue(userId)).thenReturn(6L);

        when(resourcePreferenceRepository.findByUserIdAndPinnedTrueOrderByUpdatedAtDesc(userId)).thenReturn(Collections.emptyList());
        when(resourcePreferenceRepository.findByUserIdAndFavoriteTrueOrderByUpdatedAtDesc(userId)).thenReturn(Collections.emptyList());
        when(collectionRepository.findByUserIdOrderByUpdatedAtDesc(userId)).thenReturn(Collections.emptyList());
        when(historyRepository.findByUserId(eq(userId), any())).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(reportRepository.findActiveByUserId(eq(userId), any())).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(savedSearchRepository.findByOwnerUserId(eq(userId), any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(templateRepository.findByUserId(eq(userId), any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));

        SearchWorkspaceUserSettings settings = SearchWorkspaceUserSettings.builder()
                .userId(userId)
                .defaultView(WorkspaceViewMode.OVERVIEW)
                .preferredSort(WorkspaceSortOrder.MODIFIED_DESC)
                .compactView(false)
                .updatedAt(LocalDateTime.now())
                .build();
        when(userSettingsRepository.findByUserId(userId)).thenReturn(Optional.of(settings));

        WorkspaceOverviewDto overview = workspaceService.getWorkspaceOverview(testPrincipal);

        assertThat(overview).isNotNull();
        assertThat(overview.getTotalSavedSearches()).isEqualTo(10L);
        assertThat(overview.getActiveAlerts()).isEqualTo(3L);
        assertThat(overview.getTotalTemplates()).isEqualTo(5L);
        assertThat(overview.getTotalReports()).isEqualTo(8L);
        assertThat(overview.getTotalCollections()).isEqualTo(4L);
        assertThat(overview.getTotalPinned()).isEqualTo(2L);
        assertThat(overview.getTotalFavorites()).isEqualTo(6L);
        assertThat(overview.getSettings()).isNotNull();
        assertThat(overview.getSettings().getDefaultView()).isEqualTo(WorkspaceViewMode.OVERVIEW);
    }

    @Test
    @DisplayName("createCollection should persist collection and return DTO")
    void testCreateCollection() {
        CreateWorkspaceCollectionRequest request = CreateWorkspaceCollectionRequest.builder()
                .name("Quarterly Senior Dev Candidates")
                .description("Key candidates for Q1 hiring")
                .color("#0A66C2")
                .icon("briefcase")
                .build();

        when(collectionRepository.save(any(SearchWorkspaceCollection.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkspaceCollectionDto result = workspaceService.createCollection(testPrincipal, request);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("Quarterly Senior Dev Candidates");
        assertThat(result.getDescription()).isEqualTo("Key candidates for Q1 hiring");
        assertThat(result.getColor()).isEqualTo("#0A66C2");
        assertThat(result.getIcon()).isEqualTo("briefcase");
        assertThat(result.getItemCount()).isEqualTo(0);
        verify(collectionRepository).save(any(SearchWorkspaceCollection.class));
    }

    @Test
    @DisplayName("deleteCollection should purge collection items without deleting underlying saved search or template")
    void testDeleteCollectionPreservesUnderlyingResources() {
        String colId = "col_test123";
        SearchWorkspaceCollection col = SearchWorkspaceCollection.builder()
                .collectionId(colId)
                .userId(userId)
                .name("To Delete")
                .build();

        when(collectionRepository.findByCollectionIdAndUserId(colId, userId)).thenReturn(Optional.of(col));

        workspaceService.deleteCollection(testPrincipal, colId);

        verify(collectionItemRepository).deleteByCollectionId(colId);
        verify(collectionRepository).delete(col);
        // Verify underlying repos were never called for deletion!
        verify(savedSearchRepository, never()).delete(any());
        verify(templateRepository, never()).delete(any());
        verify(reportRepository, never()).delete(any());
    }

    @Test
    @DisplayName("addResourceToCollection should verify ownership and persist item")
    void testAddResourceToCollection() {
        String colId = "col_target";
        SearchWorkspaceCollection col = SearchWorkspaceCollection.builder()
                .collectionId(colId)
                .userId(userId)
                .name("Dev Pipeline")
                .build();

        when(collectionRepository.findByCollectionIdAndUserId(colId, userId)).thenReturn(Optional.of(col));

        String savedSearchId = "ss_react123";
        SavedSearch savedSearch = SavedSearch.builder()
                .searchId(savedSearchId)
                .name("React Engineers in Boston")
                .description("Filtered by 5+ years")
                .domain("JOB")
                .ownerUserId(userId)
                .alertEnabled(true)
                .status("ACTIVE")
                .build();

        when(savedSearchRepository.findBySearchIdAndOwnerUserId(savedSearchId, userId)).thenReturn(Optional.of(savedSearch));
        when(collectionItemRepository.findByCollectionIdAndResourceTypeAndResourceId(colId, WorkspaceResourceType.SAVED_SEARCH, savedSearchId))
                .thenReturn(Optional.empty());
        when(collectionItemRepository.countByCollectionId(colId)).thenReturn(2L);
        when(collectionItemRepository.save(any(SearchWorkspaceCollectionItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AddResourceToCollectionRequest request = AddResourceToCollectionRequest.builder()
                .resourceType(WorkspaceResourceType.SAVED_SEARCH)
                .resourceId(savedSearchId)
                .notes("Key focus for hiring")
                .build();

        WorkspaceCollectionItemDto itemDto = workspaceService.addResourceToCollection(testPrincipal, colId, request);

        assertThat(itemDto).isNotNull();
        assertThat(itemDto.getResourceType()).isEqualTo(WorkspaceResourceType.SAVED_SEARCH);
        assertThat(itemDto.getResourceId()).isEqualTo(savedSearchId);
        assertThat(itemDto.getResolvedTitle()).isEqualTo("React Engineers in Boston");
        assertThat(itemDto.getStatus()).isEqualTo("ALERT_ACTIVE");
        assertThat(itemDto.getDisplayOrder()).isEqualTo(2);
        verify(collectionItemRepository).save(any(SearchWorkspaceCollectionItem.class));
    }

    @Test
    @DisplayName("addResourceToCollection should throw ResourceNotFoundException if user does not own resource")
    void testAddResourceToCollectionUnauthorized() {
        String colId = "col_target";
        SearchWorkspaceCollection col = SearchWorkspaceCollection.builder()
                .collectionId(colId)
                .userId(userId)
                .name("Dev Pipeline")
                .build();

        when(collectionRepository.findByCollectionIdAndUserId(colId, userId)).thenReturn(Optional.of(col));
        when(savedSearchRepository.findBySearchIdAndOwnerUserId("ss_other", userId)).thenReturn(Optional.empty());

        AddResourceToCollectionRequest request = AddResourceToCollectionRequest.builder()
                .resourceType(WorkspaceResourceType.SAVED_SEARCH)
                .resourceId("ss_other")
                .build();

        assertThatThrownBy(() -> workspaceService.addResourceToCollection(testPrincipal, colId, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Saved search not found or unauthorized");
    }

    @Test
    @DisplayName("toggleResourcePreference should toggle favorite and pinned flags")
    void testToggleResourcePreference() {
        String tmplId = "tmpl_java_lead";
        SearchTemplate template = SearchTemplate.builder()
                .templateId(tmplId)
                .userId(userId)
                .name("Java Lead Search Template")
                .description("Staff+ Java profiles")
                .domain("JOB")
                .category("ENGINEERING")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(templateRepository.findByTemplateIdAndUserId(tmplId, userId)).thenReturn(Optional.of(template));
        when(resourcePreferenceRepository.findByUserIdAndResourceTypeAndResourceId(userId, WorkspaceResourceType.SEARCH_TEMPLATE, tmplId))
                .thenReturn(Optional.empty());
        when(resourcePreferenceRepository.save(any(SearchWorkspaceResourcePreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ToggleResourcePreferenceRequest request = ToggleResourcePreferenceRequest.builder()
                .resourceType(WorkspaceResourceType.SEARCH_TEMPLATE)
                .resourceId(tmplId)
                .favorite(true)
                .pinned(true)
                .build();

        WorkspaceResourceItemDto result = workspaceService.toggleResourcePreference(testPrincipal, request);

        assertThat(result).isNotNull();
        assertThat(result.getTitle()).isEqualTo("Java Lead Search Template");
        assertThat(result.isFavorite()).isTrue();
        assertThat(result.isPinned()).isTrue();
        verify(resourcePreferenceRepository).save(any(SearchWorkspaceResourcePreference.class));
    }

    @Test
    @DisplayName("searchWorkspaceResources should filter by search query and type")
    void testSearchWorkspaceResourcesFiltering() {
        SavedSearch ss = SavedSearch.builder()
                .searchId("ss_1")
                .name("Senior DevOps Kubernetes")
                .domain("JOB")
                .ownerUserId(userId)
                .createdAt(LocalDateTime.now())
                .build();

        SearchTemplate tmpl = SearchTemplate.builder()
                .templateId("tmpl_1")
                .name("Frontend React Lead")
                .domain("JOB")
                .category("ENGINEERING")
                .userId(userId)
                .createdAt(LocalDateTime.now())
                .build();

        when(resourcePreferenceRepository.findByUserId(userId)).thenReturn(Collections.emptyList());
        when(savedSearchRepository.findByOwnerUserId(userId)).thenReturn(List.of(ss));
        when(templateRepository.findByUserId(userId)).thenReturn(List.of(tmpl));
        when(reportRepository.findByUserIdAndDeletedAtIsNull(userId)).thenReturn(Collections.emptyList());
        when(collectionRepository.findByUserIdOrderByUpdatedAtDesc(userId)).thenReturn(Collections.emptyList());

        // Query for "DevOps" should return only ss_1
        List<WorkspaceResourceItemDto> results = workspaceService.searchWorkspaceResources(
                testPrincipal, "devops", null, false, false, WorkspaceSortOrder.NAME_ASC);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getTitle()).isEqualTo("Senior DevOps Kubernetes");
        assertThat(results.get(0).getResourceId()).isEqualTo("ss_1");
    }

    @Test
    @DisplayName("updateUserSettings should update viewMode and preferredSort")
    void testUpdateUserSettings() {
        SearchWorkspaceUserSettings existing = SearchWorkspaceUserSettings.builder()
                .userId(userId)
                .defaultView(WorkspaceViewMode.OVERVIEW)
                .preferredSort(WorkspaceSortOrder.MODIFIED_DESC)
                .compactView(false)
                .updatedAt(LocalDateTime.now())
                .build();

        when(userSettingsRepository.findByUserId(userId)).thenReturn(Optional.of(existing));
        when(userSettingsRepository.save(any(SearchWorkspaceUserSettings.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateWorkspaceUserSettingsRequest request = UpdateWorkspaceUserSettingsRequest.builder()
                .defaultView(WorkspaceViewMode.COLLECTIONS)
                .preferredSort(WorkspaceSortOrder.NAME_ASC)
                .compactView(true)
                .build();

        WorkspaceUserSettingsDto updated = workspaceService.updateUserSettings(testPrincipal, request);

        assertThat(updated).isNotNull();
        assertThat(updated.getDefaultView()).isEqualTo(WorkspaceViewMode.COLLECTIONS);
        assertThat(updated.getPreferredSort()).isEqualTo(WorkspaceSortOrder.NAME_ASC);
        assertThat(updated.isCompactView()).isTrue();
    }
}

