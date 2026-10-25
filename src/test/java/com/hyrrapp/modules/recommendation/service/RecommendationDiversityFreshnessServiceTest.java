package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.diversity.*;
import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankedResult;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.SuppressionReason;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationDiversityFreshnessServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationDiversityFreshnessServiceTest {

    @Mock
    private RecommendationImpressionRepository impressionRepository;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UnifiedRecommendationRankingService rankingService;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheService cacheService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator securityValidator;

    private RecommendationConfigProperties configProperties;
    private RecommendationDiversityFreshnessServiceImpl diversityFreshnessService;

    @BeforeEach
    void setUp() {
        configProperties = new RecommendationConfigProperties();
        configProperties.setDiversityEnabled(true);
        configProperties.setMaxPerCompany(2);
        configProperties.setMaxPerCategory(3);
        configProperties.setFreshnessDecayDays(30);
        configProperties.setFreshnessMaxBoost(15.0);
        configProperties.setImpressionCooldownDays(7);
        configProperties.setImpressionFatiguePenalty(10.0);
        configProperties.setNearDuplicateThreshold(0.85);

        diversityFreshnessService = new RecommendationDiversityFreshnessServiceImpl(
                configProperties,
                impressionRepository,
                feedbackRepository,
                jobPostingRepository,
                rankingService,
                redisKeyService,
                cacheService,
                cacheInvalidationService,
                securityValidator
        );
    }

    @Test
    @DisplayName("Should detect and suppress exact canonical duplicate recommendations by targetId")
    void testExactDuplicateSuppression() {
        RankableItem<Object> item1 = RankableItem.builder()
                .id("job:101")
                .targetId(101L)
                .category(RecommendationCategory.JOBS)
                .rawScore(85.0)
                .build();

        RankableItem<Object> item2 = RankableItem.builder()
                .id("job:101:alt")
                .targetId(101L)
                .category(RecommendationCategory.JOBS)
                .rawScore(82.0)
                .build();

        RankableItem<Object> item3 = RankableItem.builder()
                .id("job:102")
                .targetId(102L)
                .category(RecommendationCategory.JOBS)
                .rawScore(90.0)
                .build();

        List<SuppressedItemDto> audit = new ArrayList<>();
        List<RankableItem<Object>> deduplicated = diversityFreshnessService.suppressDuplicates(
                List.of(item1, item2, item3),
                null,
                audit
        );

        assertThat(deduplicated).hasSize(2);
        assertThat(deduplicated).extracting(RankableItem::getTargetId).containsExactly(101L, 102L);

        assertThat(audit).hasSize(1);
        assertThat(audit.get(0).getReason()).isEqualTo(SuppressionReason.EXACT_DUPLICATE);
        assertThat(audit.get(0).getTargetId()).isEqualTo(101L);
    }

    @Test
    @DisplayName("Should detect and suppress near-duplicate clusters from same company, role, and location")
    void testNearDuplicateClusterSuppression() {
        Map<String, Object> signals1 = new HashMap<>();
        signals1.put("companyName", "TechCorp");
        signals1.put("roleCategory", "Backend Engineer");
        signals1.put("location", "London");

        RankableItem<Object> item1 = RankableItem.builder()
                .id("job:201")
                .targetId(201L)
                .category(RecommendationCategory.JOBS)
                .rawScore(92.0)
                .contextualSignals(signals1)
                .build();

        Map<String, Object> signals2 = new HashMap<>();
        signals2.put("companyName", "TechCorp");
        signals2.put("roleCategory", "Backend Engineer");
        signals2.put("location", "London");

        RankableItem<Object> item2 = RankableItem.builder()
                .id("job:202")
                .targetId(202L)
                .category(RecommendationCategory.JOBS)
                .rawScore(88.0)
                .contextualSignals(signals2)
                .build();

        List<SuppressedItemDto> audit = new ArrayList<>();
        List<RankableItem<Object>> deduplicated = diversityFreshnessService.suppressDuplicates(
                List.of(item1, item2),
                null,
                audit
        );

        assertThat(deduplicated).hasSize(1);
        assertThat(deduplicated.get(0).getTargetId()).isEqualTo(201L);

        assertThat(audit).hasSize(1);
        assertThat(audit.get(0).getReason()).isEqualTo(SuppressionReason.NEAR_DUPLICATE_CLUSTER);
        assertThat(audit.get(0).getTargetId()).isEqualTo(202L);
    }

    @Test
    @DisplayName("Should exclude stale, closed, or expired job postings and past deadlines")
    void testStaleAndClosedExclusion() {
        JobPosting activeJob = JobPosting.builder().id(301L).status("ACTIVE").company("Google").build();
        JobPosting closedJob = JobPosting.builder().id(302L).status("CLOSED").company("Meta").build();

        RankableItem<Object> item1 = RankableItem.builder()
                .id("job:301")
                .targetId(301L)
                .category(RecommendationCategory.JOBS)
                .payload(activeJob)
                .build();

        RankableItem<Object> item2 = RankableItem.builder()
                .id("job:302")
                .targetId(302L)
                .category(RecommendationCategory.JOBS)
                .payload(closedJob)
                .build();

        RankableItem<Object> item3 = RankableItem.builder()
                .id("job:303")
                .targetId(303L)
                .category(RecommendationCategory.JOBS)
                .deadline(LocalDateTime.now().minusDays(2))
                .build();

        List<SuppressedItemDto> audit = new ArrayList<>();
        List<RankableItem<Object>> active = diversityFreshnessService.excludeStaleOrClosed(
                List.of(item1, item2, item3),
                audit
        );

        assertThat(active).hasSize(1);
        assertThat(active.get(0).getTargetId()).isEqualTo(301L);

        assertThat(audit).hasSize(2);
        assertThat(audit).allMatch(a -> a.getReason() == SuppressionReason.STALE_CLOSED_OR_EXPIRED);
    }

    @Test
    @DisplayName("Should apply impression fatigue penalty but strictly exempt urgent SLA actions")
    void testImpressionFatigueAndUrgentActionExemption() {
        Long userId = 99L;
        RecommendationCategory category = RecommendationCategory.JOBS;

        when(impressionRepository.findRecentTargetIds(eq(userId), eq(category), any(LocalDateTime.class)))
                .thenReturn(List.of(401L, 401L, 402L));

        RankableItem<Object> regularJob = RankableItem.builder()
                .id("job:401")
                .targetId(401L)
                .category(category)
                .rawScore(80.0)
                .build();

        RankableItem<Object> urgentAction = RankableItem.builder()
                .id("act:402")
                .targetId(402L)
                .category(category)
                .priority(HiringActionPriority.CRITICAL)
                .rawScore(95.0)
                .build();

        List<SuppressedItemDto> audit = new ArrayList<>();
        List<RankableItem<Object>> result = diversityFreshnessService.applyImpressionFatigue(
                userId,
                category,
                List.of(regularJob, urgentAction),
                null,
                audit
        );

        // Regular job rendered twice has fatigue penalty: 80.0 - 20.0 = 60.0
        assertThat(regularJob.getRawScore()).isEqualTo(60.0);
        assertThat(audit).hasSize(1);
        assertThat(audit.get(0).getReason()).isEqualTo(SuppressionReason.IMPRESSION_FATIGUE);

        // CRITICAL priority urgent action must NEVER be penalized or audited as fatigue
        assertThat(urgentAction.getRawScore()).isEqualTo(95.0);
    }

    @Test
    @DisplayName("Should apply freshness boost decaying linearly with source age")
    void testFreshnessDecayCalculation() {
        LocalDateTime now = LocalDateTime.now();

        RankableItem<Object> ultraFresh = RankableItem.builder()
                .id("job:501")
                .targetId(501L)
                .category(RecommendationCategory.JOBS)
                .rawScore(70.0)
                .itemDate(now.minusHours(2))
                .build();

        RankableItem<Object> midAge = RankableItem.builder()
                .id("job:502")
                .targetId(502L)
                .category(RecommendationCategory.JOBS)
                .rawScore(70.0)
                .itemDate(now.minusDays(15))
                .build();

        RankableItem<Object> oldItem = RankableItem.builder()
                .id("job:503")
                .targetId(503L)
                .category(RecommendationCategory.JOBS)
                .rawScore(70.0)
                .itemDate(now.minusDays(45))
                .build();

        // Through full pipeline filterAndRank
        when(rankingService.rankAll(anyList(), any())).thenAnswer(invocation -> {
            List<RankableItem<Object>> items = invocation.getArgument(0);
            return items.stream()
                    .map(it -> RankedResult.builder()
                            .id(it.getId())
                            .targetId(it.getTargetId())
                            .category(it.getCategory())
                            .finalRankScore(it.getRawScore())
                            .build())
                    .toList();
        });

        DiversityFilterResponse<Object> response = diversityFreshnessService.filterAndRank(
                List.of(ultraFresh, midAge, oldItem),
                RankingContext.builder().build(),
                null,
                0,
                10
        );

        assertThat(response.getItems()).isNotEmpty();
        // Ultra fresh received maximum boost (+15.0)
        assertThat(ultraFresh.getRawScore()).isGreaterThanOrEqualTo(84.0);
        // Mid age received approx half boost (+7.5)
        assertThat(midAge.getRawScore()).isGreaterThan(75.0);
        // Old item > 30 days received 0 boost
        assertThat(oldItem.getRawScore()).isEqualTo(70.0);
    }

    @Test
    @DisplayName("Should enforce attribute concentration caps while preserving explicit user preferences")
    void testDiversitySelectionAndPreferencePreservation() {
        JobPosting jobA1 = JobPosting.builder().id(601L).company("Acme").title("Dev1").status("ACTIVE").build();
        JobPosting jobA2 = JobPosting.builder().id(602L).company("Acme").title("Dev2").status("ACTIVE").build();
        JobPosting jobA3 = JobPosting.builder().id(603L).company("Acme").title("Dev3").status("ACTIVE").build();
        JobPosting jobB1 = JobPosting.builder().id(604L).company("Beta").title("Dev4").status("ACTIVE").build();

        RankableItem<Object> item1 = RankableItem.builder().id("j:601").targetId(601L).category(RecommendationCategory.JOBS).payload(jobA1).rawScore(95.0).build();
        RankableItem<Object> item2 = RankableItem.builder().id("j:602").targetId(602L).category(RecommendationCategory.JOBS).payload(jobA2).rawScore(94.0).build();
        RankableItem<Object> item3 = RankableItem.builder().id("j:603").targetId(603L).category(RecommendationCategory.JOBS).payload(jobA3).rawScore(93.0).build();
        RankableItem<Object> item4 = RankableItem.builder().id("j:604").targetId(604L).category(RecommendationCategory.JOBS).payload(jobB1).rawScore(90.0).build();

        // User preference: exclude SKILLS category
        UserRecommendationPreference userPref = UserRecommendationPreference.builder()
                .userId(10L)
                .excludedCategories("SKILLS")
                .build();

        when(rankingService.rankAll(anyList(), any())).thenReturn(List.of(
                RankedResult.builder().id("j:601").targetId(601L).category(RecommendationCategory.JOBS).payload(jobA1).finalRankScore(95.0).build(),
                RankedResult.builder().id("j:602").targetId(602L).category(RecommendationCategory.JOBS).payload(jobA2).finalRankScore(94.0).build(),
                RankedResult.builder().id("j:603").targetId(603L).category(RecommendationCategory.JOBS).payload(jobA3).finalRankScore(93.0).build(),
                RankedResult.builder().id("j:604").targetId(604L).category(RecommendationCategory.JOBS).payload(jobB1).finalRankScore(90.0).build()
        ));

        DiversityConfigDto config = DiversityConfigDto.builder()
                .maxPerCompany(2)
                .maxPerCategory(5)
                .build();

        DiversityFilterResponse<Object> response = diversityFreshnessService.filterAndRank(
                List.of(item1, item2, item3, item4),
                RankingContext.builder().userPreferences(userPref).build(),
                config,
                0,
                10
        );

        // Acme had 3 items; maxPerCompany is 2 -> jobA3 was capped, allowing Beta (jobB1) to be chosen
        assertThat(response.getSuppressedItems())
                .anyMatch(s -> s.getReason() == SuppressionReason.ATTRIBUTE_CONCENTRATION_CAP && s.getTargetId().equals(603L));

        assertThat(response.getMetrics().getAttributeCappedExcluded()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Should update diversity config when user has ADMIN role and invalidate cache")
    void testUpdateDiversityConfigAuthorized() {
        UserPrincipal admin = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + Role.COMPANY_ADMIN.name())))
                .build();

        DiversityConfigDto newConfig = DiversityConfigDto.builder()
                .maxPerCompany(3)
                .maxPerCategory(4)
                .freshnessDecayDays(45)
                .build();

        DiversityConfigDto updated = diversityFreshnessService.updateDiversityConfig(admin, 100L, newConfig);

        assertThat(updated.getMaxPerCompany()).isEqualTo(3);
        assertThat(updated.getMaxPerCategory()).isEqualTo(4);
        assertThat(updated.getFreshnessDecayDays()).isEqualTo(45);

        verify(cacheInvalidationService).invalidateDiversityCache(100L);
    }

    @Test
    @DisplayName("Should reject config update with AccessDeniedException for unauthorized users")
    void testUpdateDiversityConfigUnauthorized() {
        UserPrincipal jobSeeker = UserPrincipal.builder()
                .id(2L)
                .email("user@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + Role.USER.name())))
                .build();

        DiversityConfigDto newConfig = DiversityConfigDto.builder().maxPerCompany(5).build();
        doThrow(new AccessDeniedException("Access denied for company tenant"))
                .when(securityValidator).assertCompanyTenantAccess(jobSeeker, 100L);

        assertThatThrownBy(() -> diversityFreshnessService.updateDiversityConfig(jobSeeker, 100L, newConfig))
                .isInstanceOf(AccessDeniedException.class);
    }
}
