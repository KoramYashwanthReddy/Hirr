package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationHistoryDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationHistory;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationHistoryRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationHistoryService;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationHistoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 05: Recommendation History Service Tests")
class RecommendationHistoryServiceTest {

    @Mock
    private RecommendationHistoryRepository historyRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    private RecommendationHistoryServiceImpl historyService;

    private UserPrincipal regularUser;
    private UserPrincipal adminUser;

    @BeforeEach
    void setUp() {
        historyService = new RecommendationHistoryServiceImpl(historyRepository, securityValidator);

        regularUser = UserPrincipal.builder()
                .id(201L)
                .email("user201@example.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminUser = UserPrincipal.builder()
                .id(999L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
    }

    @Test
    @DisplayName("Should record single recommendation history item")
    void shouldRecordSingleHistory() {
        historyService.recordHistory(
                201L,
                RecommendationCategory.JOBS,
                301L,
                88.0,
                "v1.0-hybrid",
                "trk-123",
                null,
                60
        );

        ArgumentCaptor<RecommendationHistory> captor = ArgumentCaptor.forClass(RecommendationHistory.class);
        verify(historyRepository).save(captor.capture());

        RecommendationHistory saved = captor.getValue();
        assertEquals(201L, saved.getUserId());
        assertEquals(RecommendationCategory.JOBS, saved.getCategory());
        assertEquals(301L, saved.getTargetId());
        assertEquals(88.0, saved.getMatchScore());
        assertEquals("trk-123", saved.getTrackingId());
        assertNotNull(saved.getExpiresAt());
    }

    @Test
    @DisplayName("Should record bulk recommendation history items")
    void shouldRecordBulkHistory() {
        List<RecommendationHistoryService.HistoryItem> items = List.of(
                new RecommendationHistoryService.HistoryItem(401L, 95.0),
                new RecommendationHistoryService.HistoryItem(402L, 89.5),
                new RecommendationHistoryService.HistoryItem(403L, 82.0)
        );

        historyService.recordBulkHistory(
                201L,
                RecommendationCategory.SIMILAR_JOBS,
                items,
                "v2.0-graph",
                "batch-999",
                50L,
                30
        );

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<RecommendationHistory>> captor = ArgumentCaptor.forClass(List.class);
        verify(historyRepository).saveAll(captor.capture());

        List<RecommendationHistory> savedList = captor.getValue();
        assertEquals(3, savedList.size());
        assertEquals(401L, savedList.get(0).getTargetId());
        assertEquals(402L, savedList.get(1).getTargetId());
        assertEquals("batch-999", savedList.get(0).getTrackingId());
        assertEquals(50L, savedList.get(0).getCompanyId());
    }

    @Test
    @DisplayName("Should retrieve paginated user history with category filtering")
    void shouldRetrievePaginatedUserHistory() {
        RecommendationHistory h1 = RecommendationHistory.builder()
                .id(1L)
                .userId(201L)
                .category(RecommendationCategory.JOBS)
                .targetId(501L)
                .matchScore(90.0)
                .algorithmVersion("v1.0")
                .trackingId("trk-1")
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(90))
                .build();

        Page<RecommendationHistory> page = new PageImpl<>(List.of(h1));
        when(historyRepository.findByUserIdAndCategoryOrderByCreatedAtDesc(eq(201L), eq(RecommendationCategory.JOBS), any(Pageable.class)))
                .thenReturn(page);

        Page<RecommendationHistoryDto> result = historyService.getUserHistory(
                regularUser,
                RecommendationCategory.JOBS,
                PageRequest.of(0, 10)
        );

        assertNotNull(result);
        assertEquals(1, result.getContent().size());
        assertEquals(501L, result.getContent().get(0).getTargetId());
        verify(securityValidator).assertUserNotAdmin(regularUser);
        verify(securityValidator).assertCategoryPermittedForRole(RecommendationCategory.JOBS, regularUser);
    }

    @Test
    @DisplayName("Should enforce max page size limit on user history retrieval")
    void shouldEnforceMaxPageSize() {
        Page<RecommendationHistory> emptyPage = new PageImpl<>(List.of());
        when(historyRepository.findByUserIdOrderByCreatedAtDesc(eq(201L), any(Pageable.class)))
                .thenReturn(emptyPage);

        historyService.getUserHistory(regularUser, null, PageRequest.of(0, 500)); // Requests 500

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(historyRepository).findByUserIdOrderByCreatedAtDesc(eq(201L), captor.capture());

        assertEquals(100, captor.getValue().getPageSize()); // Capped at 100
    }

    @Test
    @DisplayName("Should purge expired history records past cutoff date")
    void shouldPurgeExpiredHistory() {
        LocalDateTime cutoff = LocalDateTime.now();
        when(historyRepository.deleteExpiredHistory(cutoff)).thenReturn(15);

        int deleted = historyService.purgeExpiredHistory(cutoff);

        assertEquals(15, deleted);
        verify(historyRepository).deleteExpiredHistory(cutoff);
    }

    @Test
    @DisplayName("Should forbid ADMIN role from inspecting recommendation history")
    void shouldForbidAdminRole() {
        doThrow(new AccessDeniedException("Administrative accounts are excluded"))
                .when(securityValidator).assertUserNotAdmin(adminUser);

        assertThrows(AccessDeniedException.class, () ->
                historyService.getUserHistory(adminUser, null, PageRequest.of(0, 20)));
    }
}
