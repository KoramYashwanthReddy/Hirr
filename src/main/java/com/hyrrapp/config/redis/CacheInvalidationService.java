package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class CacheInvalidationService {

    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final CacheManager cacheManager;

    public CacheInvalidationService(CacheService cacheService,
                                    RedisKeyService redisKeyService,
                                    ObjectProvider<CacheManager> cacheManagerProvider) {
        this.cacheService = cacheService;
        this.redisKeyService = redisKeyService;
        this.cacheManager = cacheManagerProvider.getIfAvailable();
    }

    public void invalidateUserDashboard(Long userId) {
        if (userId == null) return;
        cacheService.delete(redisKeyService.getUserDashboardKey(userId));
        cacheService.delete(redisKeyService.getRecruiterDashboardKey(userId));
        cacheService.delete(redisKeyService.getInterviewerDashboardKey(userId));
        cacheService.delete(redisKeyService.getHiringManagerDashboardKey(userId));
        clearSpringCache("hirr_dashboard");
        log.debug("Invalidated user dashboard cache for userId {}", userId);
    }

    public void invalidateUserProfile(Long userId) {
        if (userId == null) return;
        invalidateUserDashboard(userId);
        invalidateCandidateCache(null, userId);
        invalidateCandidateDiscovery(null);
        clearSpringCache("hirr_candidates");
        clearSpringCache("hirr_dashboard");
        log.debug("Invalidated personal profile and candidate discovery caches for userId {}", userId);
    }

    public void invalidateCompanyDashboard(Long companyId) {
        if (companyId == null) return;
        cacheService.delete(redisKeyService.getCompanyDashboardKey(companyId));
        clearSpringCache("hirr_dashboard");
        invalidateCompanyRecommendations(null);
        log.debug("Invalidated company dashboard cache for companyId {}", companyId);
    }

    public void invalidateCompanyVerification(Long companyId) {
        if (companyId == null) return;
        cacheService.delete(redisKeyService.getCompanyVerificationKey(companyId));
        cacheService.delete(redisKeyService.getCompanyDashboardKey(companyId));
        clearSpringCache("hirr_company_verification");
        clearSpringCache("hirr_dashboard");
        clearSpringCache("hirr_jobs");
        invalidateCompanyRecommendations(null);
        log.debug("Invalidated company verification cache for companyId {}", companyId);
    }

    public void invalidateSuperAdminDashboard() {
        cacheService.delete(redisKeyService.getSuperAdminDashboardKey());
        clearSpringCache("hirr_dashboard");
        log.debug("Invalidated superadmin dashboard cache");
    }

    public void invalidateJobCache(Long companyId, Long jobId) {
        if (companyId != null && jobId != null) {
            cacheService.delete(redisKeyService.getCompanyJobKey(companyId, jobId));
        }
        if (jobId != null) {
            invalidateSimilarJobs(jobId);
            invalidateCandidateJobMatch(null, jobId);
        }
        if (companyId != null) {
            invalidateCandidateDiscovery(companyId);
        }
        clearSpringCache("hirr_jobs");
        clearSpringCache("hirr_dashboard");
        log.debug("Invalidated job cache for jobId {} under company {}", jobId, companyId);
    }

    public void invalidateCandidateCache(Long companyId, Long candidateId) {
        if (companyId != null && candidateId != null) {
            cacheService.delete(redisKeyService.getCompanyCandidateKey(companyId, candidateId));
        }
        clearSpringCache("hirr_candidates");
        clearSpringCache("hirr_dashboard");
        log.debug("Invalidated candidate cache for candidateId {}", candidateId);
    }

    public void invalidateApplicationCache(Long companyId, Long applicationId) {
        if (companyId != null && applicationId != null) {
            cacheService.delete(redisKeyService.getCompanyApplicationKey(companyId, applicationId));
        }
        clearSpringCache("hirr_applications");
        clearSpringCache("hirr_dashboard");
        log.debug("Invalidated application cache for applicationId {}", applicationId);
    }

    public void invalidateInterviewCache(Long interviewerId, Long interviewId) {
        if (interviewerId != null) {
            cacheService.delete(redisKeyService.getInterviewerAvailabilityKey(interviewerId));
            cacheService.delete(redisKeyService.getInterviewerDashboardKey(interviewerId));
        }
        clearSpringCache("hirr_interviews");
        clearSpringCache("hirr_availability");
        clearSpringCache("hirr_dashboard");
        log.debug("Invalidated interview cache for interviewId {}", interviewId);
    }

    public void invalidateNotificationCache(Long userId) {
        if (userId != null) {
            cacheService.delete(redisKeyService.getNotificationUnreadKey(userId));
        }
        clearSpringCache("hirr_notifications");
        log.debug("Invalidated notification cache for userId {}", userId);
    }

    public void invalidateUserInterestProfile(Long userId) {
        if (userId != null) {
            cacheService.delete(redisKeyService.getUserInterestProfileKey(userId));
        }
        clearSpringCache("hirr_recommendation_profiles");
        log.debug("Invalidated user interest profile cache for userId {}", userId);
    }

    public void invalidateRecommendationFeedback(Long userId, String category) {
        if (userId != null) {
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
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated recommendation feedback cache for userId {} category {}", userId, category);
    }

    public void invalidateCandidateDiscovery(Long companyId) {
        if (companyId != null) {
            cacheService.deletePattern("hirr:rec:cand:disc:c:" + companyId + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:cand:disc:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated candidate discovery cache for companyId {}", companyId);
    }

    public void invalidateSimilarCandidates(Long candidateId) {
        if (candidateId != null) {
            cacheService.deletePattern("hirr:rec:cand:sim:*:ref:" + candidateId + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:cand:sim:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated similar candidates cache for candidateId {}", candidateId);
    }

    public void invalidateTalentPools(Long companyId) {
        if (companyId != null) {
            cacheService.deletePattern("hirr:rec:pool:c:" + companyId + ":*");
            cacheService.delete(redisKeyService.getTalentPoolArchetypesKey(companyId));
        } else {
            cacheService.deletePattern("hirr:rec:pool:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated talent pools cache for companyId {}", companyId);
    }

    public void invalidateHiringActions(Long recruiterId, Long companyId) {
        if (companyId != null) {
            cacheService.deletePattern("hirr:rec:act:c:" + companyId + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:act:*");
        }
        clearSpringCache("hirr_dashboard");
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated hiring actions cache for recruiterId {} companyId {}", recruiterId, companyId);
    }

    public void invalidateInterviewPrep(Long userId, Long companyId) {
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
    }

    public void invalidateInterviewDossier(Long interviewId) {
        if (interviewId != null) {
            cacheService.deletePattern("hirr:rec:iprep:dossier:i:" + interviewId + ":*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated interview preparation dossier cache for interviewId {}", interviewId);
    }

    public void invalidateSkillRecommendations(Long userId) {
        if (userId != null) {
            cacheService.deletePattern("hirr:rec:skills:" + userId + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:skills:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated skill recommendations cache for userId {}", userId);
    }

    public void invalidateJobRecommendations(Long userId) {
        if (userId != null) {
            cacheService.deletePattern("hirr:rec:jobs:" + userId + ":*");
            invalidateAlternativeOpportunities(userId);
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated job recommendations cache for userId {}", userId);
    }

    public void invalidateCompanyRecommendations(Long userId) {
        if (userId != null) {
            cacheService.deletePattern("hirr:rec:companies:" + userId + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:companies:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated company recommendations cache for userId {}", userId);
    }

    public void invalidatePeopleRecommendations(Long userId) {
        if (userId != null) {
            cacheService.deletePattern("hirr:rec:people:" + userId + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:people:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated people recommendations cache for userId {}", userId);
    }

    public void invalidateSimilarJobs(Long jobId) {
        if (jobId != null) {
            cacheService.deletePattern("hirr:rec:similar:job:" + jobId + ":*");
            cacheService.deletePattern("hirr:rec:alt:j:" + jobId + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:similar:*");
            cacheService.deletePattern("hirr:rec:alt:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated similar jobs cache for jobId {}", jobId);
    }

    public void invalidateAlternativeOpportunities(Long userId) {
        if (userId != null) {
            cacheService.deletePattern("hirr:rec:alt:*:u:" + userId + ":*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated alternative opportunities cache for userId {}", userId);
    }

    public void invalidateCandidateJobMatch(Long userId, Long jobId) {
        if (userId != null && jobId != null) {
            cacheService.delete(redisKeyService.getCandidateJobCompatibilityKey(userId, jobId));
        } else if (userId != null) {
            cacheService.deletePattern("hirr:rec:match:u:" + userId + ":*");
        } else if (jobId != null) {
            cacheService.deletePattern("hirr:rec:match:*:j:" + jobId + "*");
            cacheService.deletePattern("hirr:rec:match:j:" + jobId + ":*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated candidate job match cache for userId {} jobId {}", userId, jobId);
    }

    public void invalidateRankingCache(Long companyId) {
        if (companyId != null) {
            cacheService.delete(redisKeyService.getRankingConfigKey(companyId));
            cacheService.deletePattern("hirr:rec:ranking:*");
        } else {
            cacheService.deletePattern("hirr:rec:ranking:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated recommendation ranking cache for companyId {}", companyId);
    }

    public void invalidateDiversityCache(Long companyId) {
        if (companyId != null) {
            cacheService.delete(redisKeyService.getDiversityConfigKey(companyId));
            cacheService.deletePattern("hirr:rec:div:*");
        } else {
            cacheService.deletePattern("hirr:rec:div:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated recommendation diversity cache for companyId {}", companyId);
    }

    public void invalidateExplanationCache(Long targetId, String category) {
        if (targetId != null && category != null) {
            cacheService.deletePattern("hirr:rec:expl:*cat:" + category.toLowerCase() + ":t:" + targetId);
        } else if (targetId != null) {
            cacheService.deletePattern("hirr:rec:expl:*:t:" + targetId);
        } else {
            cacheService.deletePattern("hirr:rec:expl:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated recommendation explanation cache for targetId {} category {}", targetId, category);
    }

    public void invalidateRecommendationAnalyticsCache(String scope) {
        if (scope != null && !scope.isBlank()) {
            cacheService.deletePattern("hirr:rec:analytics:" + scope.toLowerCase() + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:analytics:*");
        }
        log.debug("Invalidated recommendation analytics cache for scope: {}", scope);
    }

    public void invalidateExperiment(Long experimentId) {
        if (experimentId != null) {
            cacheService.delete(redisKeyService.getExperimentKey(experimentId));
            cacheService.deletePattern("hirr:rec:exp:asgn:e:" + experimentId + ":*");
        }
        cacheService.deletePattern("hirr:rec:exp:active:*");
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated experiment cache for experimentId: {}", experimentId);
    }

    public void invalidateAllExperiments() {
        cacheService.deletePattern("hirr:rec:exp:*");
        clearSpringCache("hirr_recommendations");
        log.info("Invalidated all recommendation experiment caches");
    }

    public void invalidateUnifiedFeed(Long userId) {
        if (userId != null) {
            cacheService.deletePattern("hirr:rec:unified:*:u:" + userId + ":*");
        } else {
            cacheService.deletePattern("hirr:rec:unified:*");
        }
        clearSpringCache("hirr_recommendations");
        log.debug("Invalidated unified recommendation feed cache for userId: {}", userId);
    }

    public void clearAllCaches() {
        cacheService.deletePattern("hirr:cache:*");
        cacheService.deletePattern("hirr:dashboard:*");
        log.info("Cleared all application caches");
    }

    private void clearSpringCache(String cacheName) {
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
