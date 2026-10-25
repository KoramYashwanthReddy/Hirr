package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.ranking.*;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.*;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.UnifiedRecommendationRankingServiceImpl;
import com.hyrrapp.modules.recommendation.service.ranking.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 21: Unified Recommendation Ranking & Scoring Service Tests")
class UnifiedRecommendationRankingServiceTest {

    private UnifiedRecommendationRankingServiceImpl rankingService;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private UserRecommendationPreferenceRepository preferenceRepository;
    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheService cacheService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationConfigProperties configProperties;
    private OpportunityMatchingRankingStrategy opportunityStrategy;
    private TalentAcquisitionRankingStrategy talentStrategy;
    private WorkflowProductivityRankingStrategy workflowStrategy;
    private ProfessionalGraphRankingStrategy graphStrategy;
    private CareerDevelopmentRankingStrategy careerStrategy;
    private UnifiedCrossFamilyRankingStrategy crossFamilyStrategy;

    private UserPrincipal jobSeekerPrincipal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        configProperties = new RecommendationConfigProperties();
        configProperties.setRankingEnabled(true);
        configProperties.setRankingStrategy("UNIFIED_HYBRID");
        configProperties.setRankingFreshnessWeight(0.15);
        configProperties.setRankingPreferenceWeight(0.20);
        configProperties.setRankingMinScoreThreshold(0.0);
        configProperties.setRankingCandidatePoolLimit(200);

        opportunityStrategy = new OpportunityMatchingRankingStrategy();
        talentStrategy = new TalentAcquisitionRankingStrategy();
        workflowStrategy = new WorkflowProductivityRankingStrategy();
        graphStrategy = new ProfessionalGraphRankingStrategy();
        careerStrategy = new CareerDevelopmentRankingStrategy();
        crossFamilyStrategy = new UnifiedCrossFamilyRankingStrategy();

        List<RecommendationRankingStrategy> strategies = List.of(
                opportunityStrategy,
                talentStrategy,
                workflowStrategy,
                graphStrategy,
                careerStrategy,
                crossFamilyStrategy
        );

        rankingService = new UnifiedRecommendationRankingServiceImpl(
                strategies,
                crossFamilyStrategy,
                configProperties,
                securityValidator,
                feedbackRepository,
                preferenceRepository,
                redisKeyService,
                cacheService,
                cacheInvalidationService
        );

        jobSeekerPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.ADMIN)
                .build();
    }

    @Test
    @DisplayName("Should rank Opportunity Matching (Jobs) with preference and freshness boost")
    void testRankOpportunityMatchingJobs() {
        LocalDateTime now = LocalDateTime.now();

        RankableItem<String> freshJobWithPref = RankableItem.<String>builder()
                .id("job:101")
                .targetId(101L)
                .category(RecommendationCategory.JOBS)
                .scoreSemantics(ScoreSemantics.JOB_RELEVANCE_SCORE)
                .rawScore(80.0)
                .itemDate(now.minusDays(1))
                .matchHighlights(List.of("Java", "Spring Boot", "Remote"))
                .contextualSignals(Map.of("preferenceMatch", true, "locationMatch", true))
                .payload("Backend Engineer")
                .build();

        RankableItem<String> olderJobWithoutPref = RankableItem.<String>builder()
                .id("job:102")
                .targetId(102L)
                .category(RecommendationCategory.JOBS)
                .scoreSemantics(ScoreSemantics.JOB_RELEVANCE_SCORE)
                .rawScore(82.0)
                .itemDate(now.minusDays(25))
                .matchHighlights(List.of("Java"))
                .contextualSignals(Map.of("preferenceMatch", false))
                .payload("Java Developer")
                .build();

        RankingContext context = RankingContext.builder()
                .principal(jobSeekerPrincipal)
                .freshnessWeight(0.15)
                .preferenceWeight(0.20)
                .build();

        List<RankedResult<String>> results = rankingService.rankAll(List.of(olderJobWithoutPref, freshJobWithPref), context);

        assertThat(results).hasSize(2);
        // job:101 received preference boost (+15.0) and high freshness boost (+14.5), overtaking older job:102
        assertThat(results.get(0).getId()).isEqualTo("job:101");
        assertThat(results.get(0).getRank()).isEqualTo(1);
        assertThat(results.get(0).getScoreSemantics()).isEqualTo(ScoreSemantics.JOB_RELEVANCE_SCORE);
        assertThat(results.get(0).getScoreBreakdown()).containsKey("preference_boost");
        assertThat(results.get(0).getScoreBreakdown()).containsKey("freshness_boost");

        assertThat(results.get(1).getId()).isEqualTo("job:102");
        assertThat(results.get(1).getRank()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should rank Talent Acquisition (Candidates) with applicant and availability bonuses")
    void testRankTalentAcquisitionCandidates() {
        RankableItem<String> candidateActiveApplicant = RankableItem.<String>builder()
                .id("cand:201")
                .targetId(201L)
                .category(RecommendationCategory.CANDIDATES)
                .scoreSemantics(ScoreSemantics.CANDIDATE_COMPATIBILITY_SCORE)
                .rawScore(85.0)
                .matchHighlights(List.of("7/7 Skills", "Senior"))
                .contextualSignals(Map.of("hasApplied", true, "availabilityStatus", "ACTIVELY_LOOKING", "verifiedSkillsCount", 4))
                .payload("Sarah Chen")
                .build();

        RankableItem<String> candidatePassive = RankableItem.<String>builder()
                .id("cand:202")
                .targetId(202L)
                .category(RecommendationCategory.CANDIDATES)
                .scoreSemantics(ScoreSemantics.CANDIDATE_COMPATIBILITY_SCORE)
                .rawScore(87.0)
                .matchHighlights(List.of("6/7 Skills"))
                .contextualSignals(Map.of("hasApplied", false, "availabilityStatus", "OPEN_TO_OFFERS"))
                .payload("John Smith")
                .build();

        RankingContext context = RankingContext.builder().build();
        List<RankedResult<String>> results = rankingService.rankAll(List.of(candidatePassive, candidateActiveApplicant), context);

        assertThat(results).hasSize(2);
        // cand:201 (85 + 5 applied + 3 verified + 3 active looking = 96.0) overtakes passive candidate (87.0)
        assertThat(results.get(0).getId()).isEqualTo("cand:201");
        assertThat(results.get(0).getRank()).isEqualTo(1);
        assertThat(results.get(0).getRankingExplanation()).contains("Active Applicant");
        assertThat(results.get(0).getRankingExplanation()).contains("Actively Looking");

        assertThat(results.get(1).getId()).isEqualTo("cand:202");
        assertThat(results.get(1).getRank()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should rank Workflow Productivity by Priority weight and SLA deadline urgency")
    void testRankWorkflowProductivity() {
        LocalDateTime now = LocalDateTime.now();

        RankableItem<String> criticalTask = RankableItem.<String>builder()
                .id("act:eval:301")
                .targetId(301L)
                .category(RecommendationCategory.HIRING_ACTIONS)
                .scoreSemantics(ScoreSemantics.ACTION_PRIORITY)
                .priority(HiringActionPriority.CRITICAL)
                .deadline(now.plusHours(2))
                .initialExplanation("Urgent interview evaluation")
                .contextualSignals(Map.of("overdueHours", 28.0, "isBlocker", true))
                .payload("Submit Round 2 Feedback")
                .build();

        RankableItem<String> highTask = RankableItem.<String>builder()
                .id("act:sched:302")
                .targetId(302L)
                .category(RecommendationCategory.HIRING_ACTIONS)
                .scoreSemantics(ScoreSemantics.ACTION_PRIORITY)
                .priority(HiringActionPriority.HIGH)
                .deadline(now.plusHours(12))
                .initialExplanation("Schedule shortlisted candidate")
                .payload("Schedule Interview")
                .build();

        RankableItem<String> mediumTask = RankableItem.<String>builder()
                .id("act:rev:303")
                .targetId(303L)
                .category(RecommendationCategory.HIRING_ACTIONS)
                .scoreSemantics(ScoreSemantics.ACTION_PRIORITY)
                .priority(HiringActionPriority.MEDIUM)
                .deadline(now.plusDays(2))
                .payload("Review application")
                .build();

        RankingContext context = RankingContext.builder().build();
        List<RankedResult<String>> results = rankingService.rankAll(List.of(mediumTask, highTask, criticalTask), context);

        assertThat(results).hasSize(3);
        assertThat(results.get(0).getId()).isEqualTo("act:eval:301");
        assertThat(results.get(0).getPriority()).isEqualTo(HiringActionPriority.CRITICAL);
        assertThat(results.get(0).getScoreBreakdown().get("priority_weight")).isEqualTo(4.0);

        assertThat(results.get(1).getId()).isEqualTo("act:sched:302");
        assertThat(results.get(1).getPriority()).isEqualTo(HiringActionPriority.HIGH);

        assertThat(results.get(2).getId()).isEqualTo("act:rev:303");
        assertThat(results.get(2).getPriority()).isEqualTo(HiringActionPriority.MEDIUM);
    }

    @Test
    @DisplayName("Should suppress dismissed recommendations from ranking pool")
    void testDismissalSuppression() {
        RankableItem<String> item1 = RankableItem.<String>builder()
                .id("job:501")
                .targetId(501L)
                .category(RecommendationCategory.JOBS)
                .rawScore(90.0)
                .build();

        RankableItem<String> item2 = RankableItem.<String>builder()
                .id("job:502")
                .targetId(502L)
                .category(RecommendationCategory.JOBS)
                .rawScore(75.0)
                .build();

        // 501 is dismissed in context
        RankingContext context = RankingContext.builder()
                .suppressedTargetIds(Set.of(501L))
                .build();

        List<RankedResult<String>> results = rankingService.rankAll(List.of(item1, item2), context);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getId()).isEqualTo("job:502");
    }

    @Test
    @DisplayName("Should filter out recommendations below minimum score threshold")
    void testMinScoreThresholdFiltering() {
        RankableItem<String> itemHigh = RankableItem.<String>builder()
                .id("job:601")
                .targetId(601L)
                .category(RecommendationCategory.JOBS)
                .rawScore(85.0)
                .build();

        RankableItem<String> itemLow = RankableItem.<String>builder()
                .id("job:602")
                .targetId(602L)
                .category(RecommendationCategory.JOBS)
                .rawScore(40.0)
                .build();

        RankingContext context = RankingContext.builder()
                .minScoreThreshold(70.0)
                .build();

        List<RankedResult<String>> results = rankingService.rankAll(List.of(itemHigh, itemLow), context);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getId()).isEqualTo("job:601");
        assertThat(results.get(0).getRank()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should rank multi-family composite feeds using calibrated cross-family policy")
    void testCrossFamilyRanking() {
        RankableItem<String> workflowItem = RankableItem.<String>builder()
                .id("act:401")
                .targetId(401L)
                .category(RecommendationCategory.HIRING_ACTIONS)
                .rankingFamily(RankingFamily.WORKFLOW_PRODUCTIVITY)
                .scoreSemantics(ScoreSemantics.ACTION_PRIORITY)
                .rawScore(80.0)
                .build();

        RankableItem<String> jobItem = RankableItem.<String>builder()
                .id("job:402")
                .targetId(402L)
                .category(RecommendationCategory.JOBS)
                .rankingFamily(RankingFamily.OPPORTUNITY_MATCHING)
                .scoreSemantics(ScoreSemantics.JOB_RELEVANCE_SCORE)
                .rawScore(80.0)
                .build();

        RankableItem<String> companyItem = RankableItem.<String>builder()
                .id("comp:403")
                .targetId(403L)
                .category(RecommendationCategory.COMPANIES)
                .rankingFamily(RankingFamily.PROFESSIONAL_GRAPH)
                .scoreSemantics(ScoreSemantics.COMPANY_AFFINITY_SCORE)
                .rawScore(80.0)
                .build();

        RankingContext context = RankingContext.builder().allowCrossFamily(true).build();
        List<RankedResult<String>> results = rankingService.rankAll(List.of(companyItem, jobItem, workflowItem), context);

        assertThat(results).hasSize(3);
        // Workflow Productivity gets 1.2x calibration, Opportunity gets 1.0x, Company gets 0.85x
        assertThat(results.get(0).getId()).isEqualTo("act:401");
        assertThat(results.get(1).getId()).isEqualTo("job:402");
        assertThat(results.get(2).getId()).isEqualTo("comp:403");
    }

    @Test
    @DisplayName("Should execute bounded pre-pagination correctly")
    void testRankPagination() {
        List<RankableItem<String>> pool = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            pool.add(RankableItem.<String>builder()
                    .id("job:" + i)
                    .targetId((long) i)
                    .category(RecommendationCategory.JOBS)
                    .rawScore((double) (50 + i))
                    .build());
        }

        RankingContext context = RankingContext.builder().build();
        PageResponse<RankedResult<String>> pageResponse = rankingService.rank(pool, context, 0, 10);

        assertThat(pageResponse.getTotalElements()).isEqualTo(25);
        assertThat(pageResponse.getContent()).hasSize(10);
        assertThat(pageResponse.getContent().get(0).getRank()).isEqualTo(1);
        assertThat(pageResponse.getContent().get(0).getId()).isEqualTo("job:25"); // highest score 75.0 first
    }

    @Test
    @DisplayName("Should reject unauthorized user from updating ranking configuration")
    void testRejectUnauthorizedConfigUpdate() {
        RankingConfigDto newConfig = RankingConfigDto.builder().rankingEnabled(false).build();
        doThrow(new AccessDeniedException("Administrative privileges required"))
                .when(securityValidator).assertCompanyTenantAccess(jobSeekerPrincipal, 10L);

        assertThatThrownBy(() -> rankingService.updateRankingConfig(jobSeekerPrincipal, 10L, newConfig))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrative privileges required");
    }

    @Test
    @DisplayName("Should allow administrator to update ranking configuration and trigger cache invalidation")
    void testAdminUpdateConfigSuccess() {
        when(redisKeyService.getRankingConfigKey(any())).thenReturn("hirr:rec:ranking:config:global");
        when(cacheService.get(anyString(), eq(RankingConfigDto.class))).thenReturn(Optional.empty());

        RankingConfigDto newConfig = RankingConfigDto.builder()
                .rankingEnabled(true)
                .defaultStrategy("TALENT_ACQUISITION_STRATEGY")
                .freshnessWeight(0.25)
                .preferenceWeight(0.30)
                .minScoreThreshold(60.0)
                .candidatePoolLimit(150)
                .build();

        RankingConfigDto result = rankingService.updateRankingConfig(adminPrincipal, null, newConfig);

        assertThat(result).isNotNull();
        assertThat(configProperties.getRankingFreshnessWeight()).isEqualTo(0.25);
        assertThat(configProperties.getRankingPreferenceWeight()).isEqualTo(0.30);
        assertThat(configProperties.getRankingMinScoreThreshold()).isEqualTo(60.0);
        verify(cacheInvalidationService).invalidateRankingCache(null);
    }
}
