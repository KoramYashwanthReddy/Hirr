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

    public void invalidateCompanyDashboard(Long companyId) {
        if (companyId == null) return;
        cacheService.delete(redisKeyService.getCompanyDashboardKey(companyId));
        clearSpringCache("hirr_dashboard");
        log.debug("Invalidated company dashboard cache for companyId {}", companyId);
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
