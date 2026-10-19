package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationSignalSummaryDto;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationActivitySignalServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 07: Recommendation Activity Signal Service Tests")
class RecommendationActivitySignalServiceTest {

    @Mock
    private RecommendationActivityRepository activityRepository;

    @Mock
    private RecommendationImpressionRepository impressionRepository;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    private RecommendationActivitySignalServiceImpl signalService;

    private UserPrincipal testUser;
    private UserPrincipal adminUser;

    @BeforeEach
    void setUp() {
        signalService = new RecommendationActivitySignalServiceImpl(
                activityRepository,
                impressionRepository,
                feedbackRepository,
                securityValidator
        );

        testUser = UserPrincipal.builder()
                .id(101L)
                .email("user101@example.com")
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
    @DisplayName("Should retrieve positive signal target IDs")
    void shouldRetrievePositiveSignalTargetIds() {
        LocalDateTime since = LocalDateTime.now().minusDays(14);
        when(activityRepository.findDistinctTargetIds(eq(101L), eq(RecommendationCategory.JOBS), any(), any()))
                .thenReturn(List.of(201L, 202L));

        List<Long> targets = signalService.getPositiveSignalTargetIds(101L, RecommendationCategory.JOBS, since);

        assertNotNull(targets);
        assertEquals(2, targets.size());
        assertTrue(targets.contains(201L));
        assertTrue(targets.contains(202L));
    }

    @Test
    @DisplayName("Should union activity dismissals with feedback dismissals for negative signals")
    void shouldUnionNegativeSignalsWithFeedback() {
        LocalDateTime since = LocalDateTime.now().minusDays(30);

        // Activity negative signal: 301L
        when(activityRepository.findDistinctTargetIds(eq(101L), eq(RecommendationCategory.JOBS), any(), any()))
                .thenReturn(List.of(301L));

        // Feedback negative signals: 302L
        when(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(101L, RecommendationCategory.JOBS, FeedbackType.DISMISS))
                .thenReturn(List.of(302L));
        when(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(101L, RecommendationCategory.JOBS, FeedbackType.NOT_RELEVANT))
                .thenReturn(Collections.emptyList());
        when(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(101L, RecommendationCategory.JOBS, FeedbackType.NOT_INTERESTED))
                .thenReturn(Collections.emptyList());

        List<Long> suppressed = signalService.getNegativeSignalTargetIds(101L, RecommendationCategory.JOBS, since);

        assertNotNull(suppressed);
        assertEquals(2, suppressed.size());
        assertTrue(suppressed.contains(301L));
        assertTrue(suppressed.contains(302L));
    }

    @Test
    @DisplayName("Should aggregate category interaction counts")
    void shouldAggregateCategoryInteractionCounts() {
        List<Object[]> rows = List.of(
                new Object[]{RecommendationCategory.JOBS, 25L},
                new Object[]{RecommendationCategory.COMPANIES, 8L}
        );
        when(activityRepository.countActivitiesGroupedByCategory(eq(101L), any()))
                .thenReturn(rows);

        Map<String, Long> counts = signalService.getCategoryInteractionCounts(101L, LocalDateTime.now().minusDays(30));

        assertNotNull(counts);
        assertEquals(25L, counts.get("JOBS"));
        assertEquals(8L, counts.get("COMPANIES"));
    }

    @Test
    @DisplayName("Should build full signal summary profile")
    void shouldBuildFullSignalSummary() {
        when(impressionRepository.countByUserId(101L)).thenReturn(150L);
        when(activityRepository.countByUserId(101L)).thenReturn(40L);

        RecommendationSignalSummaryDto summary = signalService.getSignalSummary(testUser);

        assertNotNull(summary);
        assertEquals(101L, summary.getUserId());
        assertEquals(150L, summary.getTotalImpressions());
        assertEquals(40L, summary.getTotalActivities());
        verify(securityValidator).assertUserNotAdmin(testUser);
    }

    @Test
    @DisplayName("Should forbid ADMIN from retrieving signal summary")
    void shouldForbidAdminRole() {
        doThrow(new AccessDeniedException("Administrative accounts excluded"))
                .when(securityValidator).assertUserNotAdmin(adminUser);

        assertThrows(AccessDeniedException.class, () ->
                signalService.getSignalSummary(adminUser));
    }
}
