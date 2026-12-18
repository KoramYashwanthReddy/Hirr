package com.hyrrapp.modules.jobs.transparency;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.jobs.compensation.JobCompensationDto;
import com.hyrrapp.modules.jobs.compensation.JobCompensationService;
import com.hyrrapp.modules.jobs.information.JobInformationHandlingDto;
import com.hyrrapp.modules.jobs.information.JobInformationHandlingService;
import com.hyrrapp.modules.jobs.requirements.JobRequirementsDto;
import com.hyrrapp.modules.jobs.requirements.JobRequirementsService;
import com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto;
import com.hyrrapp.modules.jobs.workplace.JobWorkplaceService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * Enterprise implementation of JobTransparencyConsolidationService for Module 20.
 * Harmonizes salary transparency, employment arrangement, and quality data across
 * Search Cards, Recommendations, and Job Detail views.
 */
@Slf4j
@Service
public class JobTransparencyConsolidationServiceImpl implements JobTransparencyConsolidationService {

    public static final String POLICY_VERSION = "v20.0-transparency";

    private final ObjectProvider<JobCompensationService> compensationServiceProvider;
    private final ObjectProvider<JobWorkplaceService> workplaceServiceProvider;
    private final ObjectProvider<JobRequirementsService> requirementsServiceProvider;
    private final ObjectProvider<JobInformationHandlingService> informationHandlingServiceProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final ObjectProvider<RedisKeyService> redisKeyServiceProvider;

    public JobTransparencyConsolidationServiceImpl(
            ObjectProvider<JobCompensationService> compensationServiceProvider,
            ObjectProvider<JobWorkplaceService> workplaceServiceProvider,
            ObjectProvider<JobRequirementsService> requirementsServiceProvider,
            ObjectProvider<JobInformationHandlingService> informationHandlingServiceProvider,
            ObjectProvider<CacheService> cacheServiceProvider,
            ObjectProvider<RedisKeyService> redisKeyServiceProvider) {
        this.compensationServiceProvider = compensationServiceProvider;
        this.workplaceServiceProvider = workplaceServiceProvider;
        this.requirementsServiceProvider = requirementsServiceProvider;
        this.informationHandlingServiceProvider = informationHandlingServiceProvider;
        this.cacheServiceProvider = cacheServiceProvider;
        this.redisKeyServiceProvider = redisKeyServiceProvider;
    }

    @Override
    public JobTransparencySnapshotDto consolidateTransparency(JobPosting job, boolean isPrivilegedViewer) {
        if (job == null) {
            return JobTransparencySnapshotDto.builder()
                    .isCrossSurfaceConsistent(true)
                    .policyVersion(POLICY_VERSION)
                    .build();
        }

        // 1. Resolve Compensation
        JobCompensationDto compDto = null;
        if (compensationServiceProvider != null && compensationServiceProvider.getIfAvailable() != null) {
            try {
                compDto = compensationServiceProvider.getIfAvailable().resolveCompensation(job, isPrivilegedViewer);
            } catch (Exception ex) {
                log.debug("Failed to resolve compensation for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // 2. Resolve Workplace
        JobWorkplaceArrangementDto wpDto = null;
        if (workplaceServiceProvider != null && workplaceServiceProvider.getIfAvailable() != null) {
            try {
                wpDto = workplaceServiceProvider.getIfAvailable().resolveWorkplaceArrangement(job);
            } catch (Exception ex) {
                log.debug("Failed to resolve workplace arrangement for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // 3. Resolve Requirements
        JobRequirementsDto reqDto = null;
        if (requirementsServiceProvider != null && requirementsServiceProvider.getIfAvailable() != null) {
            try {
                reqDto = requirementsServiceProvider.getIfAvailable().resolveRequirements(job);
            } catch (Exception ex) {
                log.debug("Failed to resolve requirements for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // 4. Resolve Information Quality & Handling
        JobInformationHandlingDto infoDto = null;
        if (informationHandlingServiceProvider != null && informationHandlingServiceProvider.getIfAvailable() != null) {
            try {
                infoDto = informationHandlingServiceProvider.getIfAvailable().evaluateInformationHandling(job, isPrivilegedViewer);
            } catch (Exception ex) {
                log.debug("Failed to resolve information handling for job id={}: {}", job.getId(), ex.getMessage());
            }
        }

        // 5. Build Unified Presentation Labels
        String publicSalary = (compDto != null && compDto.getDisplayLabel() != null)
                ? compDto.getDisplayLabel()
                : (Boolean.FALSE.equals(job.getIsSalaryDisclosed()) ? "Salary not disclosed" : "Competitive");

        String publicWorkMode = (wpDto != null && wpDto.getWorkModeDisplay() != null)
                ? wpDto.getWorkModeDisplay()
                : (job.getWorkplaceType() != null ? job.getWorkplaceType() : "On-site");

        String publicEmployment = (wpDto != null && wpDto.getEmploymentTypeDisplay() != null)
                ? wpDto.getEmploymentTypeDisplay()
                : (job.getEmploymentType() != null ? job.getEmploymentType() : "Full-time");

        String publicExp = (reqDto != null && reqDto.getExperienceRangeFormatted() != null)
                ? reqDto.getExperienceRangeFormatted()
                : (job.getFormattedExperienceRange() != null ? job.getFormattedExperienceRange() : "Experience not specified");

        return JobTransparencySnapshotDto.builder()
                .jobId(job.getId())
                .title(job.getTitle())
                .company(job.getCompany())
                .compensation(compDto)
                .workplaceArrangement(wpDto)
                .requirementsSummary(reqDto)
                .informationHandling(infoDto)
                .publicSalaryLabel(publicSalary)
                .publicWorkplaceLabel(publicWorkMode)
                .publicEmploymentTypeLabel(publicEmployment)
                .publicExperienceLabel(publicExp)
                .isCrossSurfaceConsistent(true)
                .policyVersion(POLICY_VERSION)
                .build();
    }

    @Override
    public boolean verifyCrossSurfaceConsistency(JobPosting job, String searchSalary, String recommendationSalary, String detailSalary) {
        if (job == null) return false;

        // If salary is confidential, no surface should display a fabricated range
        if (Boolean.FALSE.equals(job.getIsSalaryDisclosed())) {
            boolean searchSafe = searchSalary == null || searchSalary.toLowerCase().contains("not disclosed") || searchSalary.toLowerCase().contains("confidential") || searchSalary.equalsIgnoreCase("Competitive");
            boolean recSafe = recommendationSalary == null || recommendationSalary.toLowerCase().contains("not disclosed") || recommendationSalary.toLowerCase().contains("confidential") || recommendationSalary.equalsIgnoreCase("Competitive");
            boolean detailSafe = detailSalary == null || detailSalary.toLowerCase().contains("not disclosed") || detailSalary.toLowerCase().contains("confidential");
            return searchSafe && recSafe && detailSafe;
        }

        // For disclosed salaries, check semantic compatibility
        if (searchSalary != null && recommendationSalary != null) {
            return searchSalary.equalsIgnoreCase(recommendationSalary);
        }
        return true;
    }

    @Override
    public void invalidateJobTransparencyCaches(Long jobId) {
        if (jobId == null) return;
        try {
            CacheService cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
            RedisKeyService redisKeyService = redisKeyServiceProvider != null ? redisKeyServiceProvider.getIfAvailable() : null;
            if (cacheService != null && cacheService.isAvailable()) {
                String publicJobKey = (redisKeyService != null) ? redisKeyService.getPublicJobKey(jobId) : "hirr:jobs:detail:" + jobId;
                cacheService.delete(publicJobKey);
                // Evict recommendation feeds and paged search caches
                cacheService.deletePattern("hirr:recs:jobs:*");
                cacheService.deletePattern("hirr:search:*");
                log.info("Invalidated transparency caches for job id={}", jobId);
            }
        } catch (Exception ex) {
            log.warn("Failed to evict transparency caches for job id={}: {}", jobId, ex.getMessage());
        }
    }
}

