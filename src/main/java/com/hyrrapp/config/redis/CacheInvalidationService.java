package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Enterprise Cache Invalidation Service (Module 14).
 * Enforces transaction-aware cache evictions (PostgreSQL commit boundary synchronization)
 * so that failed/rolled back database transactions never corrupt or prematurely evict cache entries,
 * while failed Redis invalidations are reliably recorded for observability and reconciliation.
 */
@Slf4j
@Service
public class CacheInvalidationService {

    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final CacheManager cacheManager;
    private final InvalidationFailureTracker failureTracker;
    private final RedisCacheObservabilityMetrics observabilityMetrics;
    private final ObjectProvider<com.hyrrapp.modules.search.service.JobSearchService> jobSearchServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired
    public CacheInvalidationService(CacheService cacheService,
                                    RedisKeyService redisKeyService,
                                    ObjectProvider<CacheManager> cacheManagerProvider,
                                    ObjectProvider<InvalidationFailureTracker> failureTrackerProvider,
                                    ObjectProvider<RedisCacheObservabilityMetrics> observabilityMetricsProvider,
                                    ObjectProvider<com.hyrrapp.modules.search.service.JobSearchService> jobSearchServiceProvider) {
        this.cacheService = cacheService;
        this.redisKeyService = redisKeyService;
        this.cacheManager = cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
        this.failureTracker = failureTrackerProvider != null ? failureTrackerProvider.getIfAvailable() : null;
        this.observabilityMetrics = observabilityMetricsProvider != null ? observabilityMetricsProvider.getIfAvailable() : null;
        this.jobSearchServiceProvider = jobSearchServiceProvider;
    }

    public CacheInvalidationService(CacheService cacheService,
                                    RedisKeyService redisKeyService,
                                    ObjectProvider<CacheManager> cacheManagerProvider,
                                    ObjectProvider<InvalidationFailureTracker> failureTrackerProvider,
                                    ObjectProvider<RedisCacheObservabilityMetrics> observabilityMetricsProvider) {
        this(cacheService, redisKeyService, cacheManagerProvider, failureTrackerProvider, observabilityMetricsProvider, null);
    }

    public CacheInvalidationService(CacheService cacheService,
                                    RedisKeyService redisKeyService,
                                    ObjectProvider<CacheManager> cacheManagerProvider) {
        this(cacheService, redisKeyService, cacheManagerProvider, null, null, null);
    }

    /**
     * Executes the invalidation action synchronized with PostgreSQL transaction commit if active.
     */
    public void executeTransactionAware(Runnable action, String context) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        action.run();
                        if (observabilityMetrics != null) {
                            observabilityMetrics.recordInvalidation(context, "success");
                        }
                    } catch (Exception ex) {
                        log.error("Redis post-commit invalidation failed for [{}]: {}", context, ex.getMessage());
                        if (observabilityMetrics != null) {
                            observabilityMetrics.recordInvalidation(context, "failure");
                        }
                        if (failureTracker != null) {
                            failureTracker.recordFailure(context, ex.getMessage());
                        }
                    }
                }
            });
            log.debug("Registered post-commit transaction synchronization for invalidation: {}", context);
        } else {
            try {
                action.run();
                if (observabilityMetrics != null) {
                    observabilityMetrics.recordInvalidation(context, "success");
                }
            } catch (Exception ex) {
                log.error("Immediate Redis invalidation failed for [{}]: {}", context, ex.getMessage());
                if (observabilityMetrics != null) {
                    observabilityMetrics.recordInvalidation(context, "failure");
                }
                if (failureTracker != null) {
                    failureTracker.recordFailure(context, ex.getMessage());
                }
            }
        }
    }

    public void invalidateUserDashboard(Long userId) {
        if (userId == null) return;
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getUserDashboardKey(userId));
            cacheService.delete(redisKeyService.getRecruiterDashboardKey(userId));
            cacheService.delete(redisKeyService.getInterviewerDashboardKey(userId));
            cacheService.delete(redisKeyService.getHiringManagerDashboardKey(userId));
            clearSpringCache("hirr_dashboard");
            log.debug("Invalidated user dashboard cache for userId {}", userId);
        }, "user_dashboard:" + userId);
    }

    public void invalidateUserProfile(Long userId) {
        if (userId == null) return;
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getPublicProfileKey(userId));
            invalidateUserDashboard(userId);
            invalidateCandidateCache(null, userId);
            invalidateCandidateDiscovery(null);
            clearSpringCache("hirr_candidates");
            clearSpringCache("hirr_dashboard");
            log.debug("Invalidated personal profile and candidate discovery caches for userId {}", userId);
        }, "user_profile:" + userId);
    }

    public void invalidateCompanyDashboard(Long companyId) {
        if (companyId == null) return;
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getCompanyDashboardKey(companyId));
            cacheService.delete(redisKeyService.getPublicCompanyKey(companyId));
            clearSpringCache("hirr_dashboard");
            invalidateCompanyRecommendations(null);
            log.debug("Invalidated company dashboard cache for companyId {}", companyId);
        }, "company_dashboard:" + companyId);
    }

    public void invalidateCompanyVerification(Long companyId) {
        if (companyId == null) return;
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getCompanyVerificationKey(companyId));
            cacheService.delete(redisKeyService.getCompanyDashboardKey(companyId));
            cacheService.delete(redisKeyService.getPublicCompanyKey(companyId));
            clearSpringCache("hirr_company_verification");
            clearSpringCache("hirr_dashboard");
            clearSpringCache("hirr_jobs");
            invalidateCompanyRecommendations(null);
            log.debug("Invalidated company verification cache for companyId {}", companyId);
        }, "company_verification:" + companyId);
    }

    public void invalidateSuperAdminDashboard() {
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getSuperAdminDashboardKey());
            clearSpringCache("hirr_dashboard");
            log.debug("Invalidated superadmin dashboard cache");
        }, "superadmin_dashboard");
    }

    public void invalidateJobCache(Long companyId, Long jobId) {
        executeTransactionAware(() -> {
            if (jobId != null) {
                cacheService.delete(redisKeyService.getPublicJobKey(jobId));
                cacheService.delete("hirr:jobs:public:html:" + jobId);
                cacheService.delete("hirr:jobs:public:seo:" + jobId);
                invalidateSimilarJobs(jobId);
                invalidateCandidateJobMatch(null, jobId);
            }
            if (companyId != null && jobId != null) {
                cacheService.delete(redisKeyService.getCompanyJobKey(companyId, jobId));
                cacheService.delete(redisKeyService.getTenantScopedKey(companyId, "job", "detail", jobId));
            }
            if (companyId != null) {
                cacheService.delete(redisKeyService.getJobSearchFiltersKey(companyId));
                invalidateCandidateDiscovery(companyId);
            }
            cacheService.delete(redisKeyService.getJobSearchFiltersKey(null));
            cacheService.deletePattern("hirr:jobs:search:*");
            clearSpringCache("hirr_jobs");
            clearSpringCache("job_search_filters");
            clearSpringCache("hirr_dashboard");

            if (jobSearchServiceProvider != null) {
                com.hyrrapp.modules.search.service.JobSearchService searchService = jobSearchServiceProvider.getIfAvailable();
                if (searchService != null) {
                    try {
                        searchService.evictSearchCache();
                    } catch (Exception ex) {
                        log.debug("Failed to evict in-memory search filter cache: {}", ex.getMessage());
                    }
                }
            }

            log.debug("Invalidated job cache, public job DTO, search filters, and discovery for jobId {} under company {}", jobId, companyId);
        }, "job:" + (companyId != null ? companyId + ":" : "") + jobId);
    }

    public void invalidateCandidateCache(Long companyId, Long candidateId) {
        executeTransactionAware(() -> {
            if (companyId != null && candidateId != null) {
                cacheService.delete(redisKeyService.getCompanyCandidateKey(companyId, candidateId));
                cacheService.delete(redisKeyService.getTenantScopedKey(companyId, "candidate", "detail", candidateId));
            }
            clearSpringCache("hirr_candidates");
            clearSpringCache("hirr_dashboard");
            log.debug("Invalidated candidate cache for candidateId {}", candidateId);
        }, "candidate:" + candidateId);
    }

    public void invalidateApplicationCache(Long companyId, Long applicationId) {
        executeTransactionAware(() -> {
            if (companyId != null && applicationId != null) {
                cacheService.delete(redisKeyService.getCompanyApplicationKey(companyId, applicationId));
                cacheService.delete(redisKeyService.getTenantScopedKey(companyId, "application", "detail", applicationId));
            }
            clearSpringCache("hirr_applications");
            clearSpringCache("hirr_dashboard");
            log.debug("Invalidated application cache for applicationId {}", applicationId);
        }, "application:" + applicationId);
    }

    public void invalidateInterviewCache(Long interviewerId, Long interviewId) {
        executeTransactionAware(() -> {
            if (interviewerId != null) {
                cacheService.delete(redisKeyService.getInterviewerAvailabilityKey(interviewerId));
                cacheService.delete(redisKeyService.getInterviewerDashboardKey(interviewerId));
            }
            clearSpringCache("hirr_interviews");
            clearSpringCache("hirr_availability");
            clearSpringCache("hirr_dashboard");
            log.debug("Invalidated interview cache for interviewId {}", interviewId);
        }, "interview:" + interviewId);
    }

    public void invalidateNotificationCache(Long userId) {
        if (userId == null) return;
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getNotificationUnreadKey(userId));
            clearSpringCache("hirr_notifications");
            log.debug("Invalidated notification cache for userId {}", userId);
        }, "notification:" + userId);
    }

    public void invalidateSubscriptionCatalog() {
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getSubscriptionCatalogKey("all"));
            cacheService.delete(redisKeyService.getSubscriptionCatalogKey("individual"));
            cacheService.delete(redisKeyService.getSubscriptionCatalogKey("company"));
            cacheService.deletePattern("hirr:subscription:catalog:*");
            cacheService.deletePattern("hirr:billing:plan_catalog:*");
            clearSpringCache("hirr_subscription_plans");
            log.debug("Invalidated subscription plan catalog cache");
        }, "subscription:catalog");
    }

    public void invalidateSubscriptionPlan(Long planId) {
        if (planId == null) return;
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getSubscriptionPlanKey(planId));
            invalidateSubscriptionCatalog();
            log.debug("Invalidated subscription plan cache for planId {}", planId);
        }, "subscription:plan:" + planId);
    }

    public void invalidateTenantEntitlements(Long tenantId) {
        if (tenantId == null) return;
        executeTransactionAware(() -> {
            cacheService.deletePattern("hirr:entitlement:t:" + tenantId + ":*");
            cacheService.deletePattern("hirr:billing:entitlements:" + tenantId + ":*");
            clearSpringCache("hirr_entitlements");
            log.debug("Invalidated tenant entitlements cache for tenantId {}", tenantId);
        }, "entitlements:tenant:" + tenantId);
    }

    public void invalidateUserInterestProfile(Long userId) {
        if (userId == null) return;
        executeTransactionAware(() -> {
            cacheService.delete(redisKeyService.getUserInterestProfileKey(userId));
            clearSpringCache("hirr_recommendation_profiles");
            log.debug("Invalidated user interest profile cache for userId {}", userId);
        }, "user_interest_profile:" + userId);
    }

    public void invalidateRecommendationFeedback(Long userId, String category) {
        if (userId == null) return;
        executeTransactionAware(() -> {
            if (category != null) {
                cacheService.delete(redisKeyService.getRecommendationSuppressedKey(userId, category));
            } else {
                cacheService.deletePattern("hirr:rec:suppressed:" + userId + ":*");
            }
            invalidateUserDashboard(userId);
            invalidateJobRecommendations(userId);
            invalidateAlternativeOpportunities(userId);
            invalidateCompanyRecommendations(userId);
            invalidatePeopleRecommendations(userId);
            invalidateSkillRecommendations(userId);
            if (category == null || category.equalsIgnoreCase("CANDIDATES")) {
                invalidateCandidateDiscovery(null);
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated recommendation feedback cache for userId {} category {}", userId, category);
        }, "recommendation_feedback:" + userId);
    }

    public void invalidateCandidateDiscovery(Long companyId) {
        executeTransactionAware(() -> {
            if (companyId != null) {
                cacheService.deletePattern("hirr:rec:cand:disc:c:" + companyId + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:cand:disc:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated candidate discovery cache for companyId {}", companyId);
        }, "candidate_discovery:" + companyId);
    }

    public void invalidateSimilarCandidates(Long candidateId) {
        executeTransactionAware(() -> {
            if (candidateId != null) {
                cacheService.deletePattern("hirr:rec:cand:sim:*:ref:" + candidateId + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:cand:sim:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated similar candidates cache for candidateId {}", candidateId);
        }, "similar_candidates:" + candidateId);
    }

    public void invalidateTalentPools(Long companyId) {
        executeTransactionAware(() -> {
            if (companyId != null) {
                cacheService.deletePattern("hirr:rec:pool:c:" + companyId + ":*");
                cacheService.delete(redisKeyService.getTalentPoolArchetypesKey(companyId));
            } else {
                cacheService.deletePattern("hirr:rec:pool:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated talent pools cache for companyId {}", companyId);
        }, "talent_pools:" + companyId);
    }

    public void invalidateHiringActions(Long recruiterId, Long companyId) {
        executeTransactionAware(() -> {
            if (companyId != null) {
                cacheService.deletePattern("hirr:rec:act:c:" + companyId + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:act:*");
            }
            clearSpringCache("hirr_dashboard");
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated hiring actions cache for recruiterId {} companyId {}", recruiterId, companyId);
        }, "hiring_actions:" + companyId);
    }

    public void invalidateInterviewPrep(Long userId, Long companyId) {
        executeTransactionAware(() -> {
            if (userId != null) {
                cacheService.deletePattern("hirr:rec:iprep:*u:" + userId + ":*");
            }
            if (companyId != null) {
                cacheService.deletePattern("hirr:rec:iprep:c:" + companyId + ":*");
            }
            if (userId == null && companyId == null) {
                cacheService.deletePattern("hirr:rec:iprep:*");
            }
            clearSpringCache("hirr_dashboard");
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated interview preparation recommendations cache for userId {} companyId {}", userId, companyId);
        }, "interview_prep:" + userId);
    }

    public void invalidateInterviewDossier(Long interviewId) {
        if (interviewId == null) return;
        executeTransactionAware(() -> {
            cacheService.deletePattern("hirr:rec:iprep:dossier:i:" + interviewId + ":*");
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated interview preparation dossier cache for interviewId {}", interviewId);
        }, "interview_dossier:" + interviewId);
    }

    public void invalidateSkillRecommendations(Long userId) {
        executeTransactionAware(() -> {
            if (userId != null) {
                cacheService.deletePattern("hirr:rec:skills:" + userId + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:skills:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated skill recommendations cache for userId {}", userId);
        }, "skill_recommendations:" + userId);
    }

    public void invalidateJobRecommendations(Long userId) {
        executeTransactionAware(() -> {
            if (userId != null) {
                cacheService.deletePattern("hirr:rec:jobs:" + userId + ":*");
                invalidateAlternativeOpportunities(userId);
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated job recommendations cache for userId {}", userId);
        }, "job_recommendations:" + userId);
    }

    public void invalidateCompanyRecommendations(Long userId) {
        executeTransactionAware(() -> {
            if (userId != null) {
                cacheService.deletePattern("hirr:rec:companies:" + userId + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:companies:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated company recommendations cache for userId {}", userId);
        }, "company_recommendations:" + userId);
    }

    public void invalidatePeopleRecommendations(Long userId) {
        executeTransactionAware(() -> {
            if (userId != null) {
                cacheService.deletePattern("hirr:rec:people:" + userId + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:people:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated people recommendations cache for userId {}", userId);
        }, "people_recommendations:" + userId);
    }

    public void invalidateSimilarJobs(Long jobId) {
        executeTransactionAware(() -> {
            if (jobId != null) {
                cacheService.deletePattern("hirr:rec:similar:job:" + jobId + ":*");
                cacheService.deletePattern("hirr:rec:alt:j:" + jobId + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:similar:*");
                cacheService.deletePattern("hirr:rec:alt:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated similar jobs cache for jobId {}", jobId);
        }, "similar_jobs:" + jobId);
    }

    public void invalidateAlternativeOpportunities(Long userId) {
        if (userId == null) return;
        executeTransactionAware(() -> {
            cacheService.deletePattern("hirr:rec:alt:*:u:" + userId + ":*");
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated alternative opportunities cache for userId {}", userId);
        }, "alt_opportunities:" + userId);
    }

    public void invalidateCandidateJobMatch(Long userId, Long jobId) {
        executeTransactionAware(() -> {
            if (userId != null && jobId != null) {
                cacheService.delete(redisKeyService.getCandidateJobCompatibilityKey(userId, jobId));
                cacheService.delete("rec:explainable_match:cand_" + userId + ":job_" + jobId);
            } else if (userId != null) {
                cacheService.deletePattern("hirr:rec:match:u:" + userId + ":*");
                cacheService.deletePattern("rec:explainable_match:cand_" + userId + ":*");
            } else if (jobId != null) {
                cacheService.deletePattern("hirr:rec:match:*:j:" + jobId + "*");
                cacheService.deletePattern("hirr:rec:match:j:" + jobId + ":*");
                cacheService.deletePattern("rec:explainable_match:*:job_" + jobId);
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated candidate job match and explainability cache for userId {} jobId {}", userId, jobId);
        }, "candidate_job_match:" + userId + ":" + jobId);
    }

    public void invalidateRankingCache(Long companyId) {
        executeTransactionAware(() -> {
            if (companyId != null) {
                cacheService.delete(redisKeyService.getRankingConfigKey(companyId));
                cacheService.deletePattern("hirr:rec:ranking:*");
            } else {
                cacheService.deletePattern("hirr:rec:ranking:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated recommendation ranking cache for companyId {}", companyId);
        }, "ranking_cache:" + companyId);
    }

    public void invalidateDiversityCache(Long companyId) {
        executeTransactionAware(() -> {
            if (companyId != null) {
                cacheService.delete(redisKeyService.getDiversityConfigKey(companyId));
                cacheService.deletePattern("hirr:rec:div:*");
            } else {
                cacheService.deletePattern("hirr:rec:div:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated recommendation diversity cache for companyId {}", companyId);
        }, "diversity_cache:" + companyId);
    }

    public void invalidateExplanationCache(Long targetId, String category) {
        executeTransactionAware(() -> {
            if (targetId != null && category != null) {
                cacheService.deletePattern("hirr:rec:expl:*cat:" + category.toLowerCase() + ":t:" + targetId);
            } else if (targetId != null) {
                cacheService.deletePattern("hirr:rec:expl:*:t:" + targetId);
            } else {
                cacheService.deletePattern("hirr:rec:expl:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated recommendation explanation cache for targetId {} category {}", targetId, category);
        }, "explanation_cache:" + targetId);
    }

    public void invalidateRecommendationAnalyticsCache(String scope) {
        executeTransactionAware(() -> {
            if (scope != null && !scope.isBlank()) {
                cacheService.deletePattern("hirr:rec:analytics:" + scope.toLowerCase() + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:analytics:*");
            }
            log.debug("Invalidated recommendation analytics cache for scope: {}", scope);
        }, "recommendation_analytics:" + scope);
    }

    public void invalidateExperiment(Long experimentId) {
        executeTransactionAware(() -> {
            if (experimentId != null) {
                cacheService.delete(redisKeyService.getExperimentKey(experimentId));
                cacheService.deletePattern("hirr:rec:exp:asgn:e:" + experimentId + ":*");
            }
            cacheService.deletePattern("hirr:rec:exp:active:*");
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated experiment cache for experimentId: {}", experimentId);
        }, "experiment:" + experimentId);
    }

    public void invalidateAllExperiments() {
        executeTransactionAware(() -> {
            cacheService.deletePattern("hirr:rec:exp:*");
            clearSpringCache("hirr_recommendations");
            log.info("Invalidated all recommendation experiment caches");
        }, "all_experiments");
    }

    public void invalidateUnifiedFeed(Long userId) {
        executeTransactionAware(() -> {
            if (userId != null) {
                cacheService.deletePattern("hirr:rec:unified:*:u:" + userId + ":*");
            } else {
                cacheService.deletePattern("hirr:rec:unified:*");
            }
            clearSpringCache("hirr_recommendations");
            log.debug("Invalidated unified recommendation feed cache for userId: {}", userId);
        }, "unified_feed:" + userId);
    }

    public void clearAllCaches() {
        executeTransactionAware(() -> {
            cacheService.deletePattern("hirr:cache:*");
            cacheService.deletePattern("hirr:dashboard:*");
            cacheService.deletePattern("hirr:subscription:*");
            cacheService.deletePattern("hirr:entitlement:*");
            cacheService.deletePattern("hirr:tenant:*");
            log.info("Cleared all application caches");
        }, "clear_all");
    }

    public void clearSpringCache(String cacheName) {
        if (cacheManager == null) return;
        try {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.clear();
            }
        } catch (Exception ex) {
            log.warn("Failed to clear Spring Cache [{}]: {}", cacheName, ex.getMessage());
        }
    }
}
