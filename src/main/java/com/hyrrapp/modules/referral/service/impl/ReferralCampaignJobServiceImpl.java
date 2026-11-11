package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralCampaignJobService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralCampaignJobServiceImpl implements ReferralCampaignJobService {

    private final ReferralCampaignRepository campaignRepository;
    private final ReferralCampaignJobRepository campaignJobRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralAuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public List<ReferralCampaignJobDto> getAssociatedJobs(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            ReferralCampaignJobStatus statusFilter) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        List<ReferralCampaignJobEntity> associations;
        if (statusFilter != null) {
            associations = campaignJobRepository.findByCampaignIdAndCompanyIdAndStatusOrderByDisplayPriorityDescCreatedAtDesc(
                    campaign.getId(), effectiveCompanyId, statusFilter);
        } else {
            associations = campaignJobRepository.findByCampaignIdAndCompanyIdOrderByDisplayPriorityDescCreatedAtDesc(
                    campaign.getId(), effectiveCompanyId);
        }

        return associations.stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional
    public ReferralCampaignJobDto associateJob(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            AssociateJobToCampaignRequest request) {

        if (request == null || request.getJobId() == null) {
            throw new ReferralValidationException(
                    "Job ID is mandatory for campaign association",
                    Map.of("jobId", "Must provide a valid job ID")
            );
        }

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        assertCampaignModifiable(campaign);

        JobPosting job = findAndValidateJob(effectiveCompanyId, request.getJobId());

        Optional<ReferralCampaignJobEntity> existingOpt = campaignJobRepository.findByCampaignIdAndJobId(campaignId, job.getId());
        ReferralCampaignJobEntity entity;
        Map<String, Object> previousState = null;

        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            if (entity.getStatus() == ReferralCampaignJobStatus.ACTIVE) {
                throw new ReferralDomainException(
                        "REF-CAMP-JOB-001",
                        ReferralErrorCode.DUPLICATE_CANDIDATE_REFERRAL,
                        "Job posting id=" + job.getId() + " is already actively associated with campaign id=" + campaignId
                );
            }
            previousState = Map.of(
                    "status", entity.getStatus().name(),
                    "displayPriority", entity.getDisplayPriority() != null ? entity.getDisplayPriority() : 0,
                    "customNotes", entity.getCustomNotes() != null ? entity.getCustomNotes() : ""
            );
            entity.setStatus(ReferralCampaignJobStatus.ACTIVE);
            if (request.getDisplayPriority() != null) {
                entity.setDisplayPriority(request.getDisplayPriority());
            }
            if (request.getCustomNotes() != null) {
                entity.setCustomNotes(request.getCustomNotes());
            }
        } else {
            entity = ReferralCampaignJobEntity.builder()
                    .campaignId(campaign.getId())
                    .jobId(job.getId())
                    .companyId(effectiveCompanyId)
                    .status(ReferralCampaignJobStatus.ACTIVE)
                    .displayPriority(request.getDisplayPriority() != null ? request.getDisplayPriority() : 0)
                    .customNotes(request.getCustomNotes())
                    .build();
        }

        ReferralCampaignJobEntity saved = campaignJobRepository.save(entity);

        Map<String, Object> resultingState = Map.of(
                "associationId", saved.getId(),
                "campaignId", saved.getCampaignId(),
                "jobId", saved.getJobId(),
                "companyId", saved.getCompanyId(),
                "status", saved.getStatus().name(),
                "displayPriority", saved.getDisplayPriority(),
                "jobTitle", job.getTitle()
        );

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_CAMPAIGN_JOB",
                saved.getId(),
                null,
                campaignId,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Associated job '" + job.getTitle() + "' (ID: " + job.getId() + ") to campaign '" + campaign.getName() + "'",
                previousState,
                resultingState,
                null,
                null,
                "WEB_ADMIN",
                Map.of("jobId", job.getId(), "jobStatus", job.getStatus())
        );

        return toDto(saved, job);
    }

    @Override
    @Transactional
    public ReferralCampaignJobDto updateJobAssociation(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId,
            UpdateCampaignJobRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        assertCampaignModifiable(campaign);

        ReferralCampaignJobEntity entity = campaignJobRepository.findByCompanyIdAndCampaignIdAndJobId(effectiveCompanyId, campaignId, jobId)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Job association not found for campaign id=" + campaignId + " and job id=" + jobId
                ));

        Map<String, Object> previousState = Map.of(
                "status", entity.getStatus().name(),
                "displayPriority", entity.getDisplayPriority() != null ? entity.getDisplayPriority() : 0,
                "customNotes", entity.getCustomNotes() != null ? entity.getCustomNotes() : ""
        );

        if (request != null) {
            if (request.getStatus() != null) {
                entity.setStatus(request.getStatus());
            }
            if (request.getDisplayPriority() != null) {
                entity.setDisplayPriority(request.getDisplayPriority());
            }
            if (request.getCustomNotes() != null) {
                entity.setCustomNotes(request.getCustomNotes());
            }
        }

        ReferralCampaignJobEntity updated = campaignJobRepository.save(entity);

        Map<String, Object> resultingState = Map.of(
                "status", updated.getStatus().name(),
                "displayPriority", updated.getDisplayPriority(),
                "customNotes", updated.getCustomNotes() != null ? updated.getCustomNotes() : ""
        );

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_CAMPAIGN_JOB",
                updated.getId(),
                null,
                campaignId,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Updated association configuration for job id=" + jobId + " in campaign id=" + campaignId,
                previousState,
                resultingState,
                null,
                null,
                "WEB_ADMIN",
                Map.of("jobId", jobId)
        );

        return toDto(updated);
    }

    @Override
    @Transactional
    public ReferralCampaignJobDto removeJobAssociation(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);

        assertCampaignModifiable(campaign);

        ReferralCampaignJobEntity entity = campaignJobRepository.findByCompanyIdAndCampaignIdAndJobId(effectiveCompanyId, campaignId, jobId)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Job association not found for campaign id=" + campaignId + " and job id=" + jobId
                ));

        Map<String, Object> previousState = Map.of(
                "status", entity.getStatus().name()
        );

        entity.setStatus(ReferralCampaignJobStatus.REMOVED);
        ReferralCampaignJobEntity updated = campaignJobRepository.save(entity);

        Map<String, Object> resultingState = Map.of(
                "status", ReferralCampaignJobStatus.REMOVED.name()
        );

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_CAMPAIGN_JOB",
                updated.getId(),
                null,
                campaignId,
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Deactivated association for job id=" + jobId + " from campaign id=" + campaignId,
                previousState,
                resultingState,
                null,
                null,
                "WEB_ADMIN",
                Map.of("jobId", jobId)
        );

        return toDto(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AvailableJobSummaryDto> searchAvailableJobs(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            String query,
            Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        findCampaignOrThrow(campaignId, effectiveCompanyId);

        List<Long> activeAssociatedJobIds = campaignJobRepository.findActiveJobIdsByCampaignAndCompany(campaignId, effectiveCompanyId);
        Set<Long> associatedSet = new HashSet<>(activeAssociatedJobIds);

        Page<JobPosting> jobsPage = jobPostingRepository.searchCompanyJobs(
                effectiveCompanyId, query, null, null, null, pageable);

        List<AvailableJobSummaryDto> items = jobsPage.getContent().stream().map(job -> {
            boolean eligible = isJobEligible(job);
            String ineligibilityReason = null;
            if (!eligible) {
                ineligibilityReason = getIneligibilityReason(job);
            }
            boolean isAssociated = associatedSet.contains(job.getId());

            return AvailableJobSummaryDto.builder()
                    .jobId(job.getId())
                    .title(job.getTitle())
                    .department(job.getDepartment())
                    .location(job.getLocation())
                    .status(job.getStatus())
                    .employmentType(job.getEmploymentType())
                    .openingsCount(job.getOpeningsCount())
                    .publishedAt(job.getPublishedAt())
                    .expiresAt(job.getExpiresAt())
                    .eligibleForReferral(eligible)
                    .ineligibilityReason(ineligibilityReason)
                    .alreadyAssociated(isAssociated)
                    .build();
        }).toList();

        return new PageImpl<>(items, pageable, jobsPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasEligibleActiveJobs(Long companyId, Long campaignId) {
        List<ReferralCampaignJobEntity> activeJobs = campaignJobRepository.findByCampaignIdAndCompanyIdAndStatusOrderByDisplayPriorityDescCreatedAtDesc(
                campaignId, companyId, ReferralCampaignJobStatus.ACTIVE);

        if (activeJobs.isEmpty()) {
            return false;
        }

        for (ReferralCampaignJobEntity association : activeJobs) {
            JobPosting job = association.getJobPosting();
            if (job == null) {
                job = jobPostingRepository.findById(association.getJobId()).orElse(null);
            }
            if (job != null && Objects.equals(job.getCompanyId(), companyId) && isJobEligible(job)) {
                return true;
            }
        }
        return false;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication required");
        }
        return principal;
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null) {
            effectiveCompanyId = TenantContextHolder.getTenantId();
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException(
                        "Company ID is required for platform admin targeting campaign operations",
                        Map.of("companyId", "Must provide target companyId")
                );
            }
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "No active company tenant context found"
            );
        }

        if (!isPlatformAdmin) {
            tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            if (permission != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId
                );
            }
        }

        return effectiveCompanyId;
    }

    private ReferralCampaignEntity findCampaignOrThrow(Long campaignId, Long companyId) {
        return campaignRepository.findById(campaignId)
                .filter(c -> Objects.equals(c.getCompanyId(), companyId))
                .orElseThrow(() -> new ReferralNotFoundException("Referral campaign not found with ID: " + campaignId));
    }

    private JobPosting findAndValidateJob(Long companyId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ReferralNotFoundException("Job posting not found with ID: " + jobId));

        if (!Objects.equals(job.getCompanyId(), companyId)) {
            throw new ReferralAccessDeniedException(
                    "Job posting with ID " + jobId + " does not belong to the authorized company tenant"
            );
        }

        if (!isJobEligible(job)) {
            throw new ReferralValidationException(
                    "Job posting ID " + jobId + " is not eligible for referral campaign targeting: " + getIneligibilityReason(job),
                    Map.of("jobId", "Job must be active and not expired", "status", job.getStatus() != null ? job.getStatus() : "UNKNOWN")
            );
        }

        return job;
    }

    private void assertCampaignModifiable(ReferralCampaignEntity campaign) {
        if (campaign.getStatus() == ReferralCampaignStatus.ARCHIVED || campaign.getStatus() == ReferralCampaignStatus.CANCELLED) {
            throw new ReferralDomainException(
                    "REF-CAMP-JOB-002",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Cannot modify job associations for campaign in status " + campaign.getStatus()
            );
        }
    }

    private boolean isJobEligible(JobPosting job) {
        if (job == null) return false;
        String status = job.getStatus() != null ? job.getStatus().trim().toUpperCase() : "";
        boolean statusOk = "ACTIVE".equals(status) || "PUBLISHED".equals(status) || "OPEN".equals(status);
        if (!statusOk) return false;
        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(LocalDateTime.now())) {
            return false;
        }
        return true;
    }

    private String getIneligibilityReason(JobPosting job) {
        if (job == null) return "Job posting not found";
        String status = job.getStatus() != null ? job.getStatus().trim().toUpperCase() : "UNKNOWN";
        boolean statusOk = "ACTIVE".equals(status) || "PUBLISHED".equals(status) || "OPEN".equals(status);
        if (!statusOk) {
            return "Job status is '" + status + "' (must be ACTIVE or PUBLISHED)";
        }
        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(LocalDateTime.now())) {
            return "Job posting expired on " + job.getExpiresAt();
        }
        return "Unknown ineligibility";
    }

    private ReferralCampaignJobDto toDto(ReferralCampaignJobEntity entity) {
        JobPosting job = entity.getJobPosting();
        if (job == null) {
            job = jobPostingRepository.findById(entity.getJobId()).orElse(null);
        }
        return toDto(entity, job);
    }

    private ReferralCampaignJobDto toDto(ReferralCampaignJobEntity entity, JobPosting job) {
        boolean eligible = isJobEligible(job);
        String ineligibility = eligible ? null : getIneligibilityReason(job);

        return ReferralCampaignJobDto.builder()
                .id(entity.getId())
                .campaignId(entity.getCampaignId())
                .jobId(entity.getJobId())
                .companyId(entity.getCompanyId())
                .jobTitle(job != null ? job.getTitle() : "Job #" + entity.getJobId())
                .jobDepartment(job != null ? job.getDepartment() : null)
                .jobLocation(job != null ? job.getLocation() : null)
                .jobStatus(job != null ? job.getStatus() : null)
                .employmentType(job != null ? job.getEmploymentType() : null)
                .openingsCount(job != null ? job.getOpeningsCount() : null)
                .associationStatus(entity.getStatus())
                .displayPriority(entity.getDisplayPriority())
                .customNotes(entity.getCustomNotes())
                .eligibleForReferral(eligible)
                .eligibilityReason(eligible ? "Active and open for candidate referrals" : ineligibility)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

