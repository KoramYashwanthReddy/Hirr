package com.hyrrapp.modules.jobs.syndication.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.seo.service.JobSeoService;
import com.hyrrapp.modules.jobs.seo.service.JobSlugService;
import com.hyrrapp.modules.jobs.syndication.dto.JobSyndicationStatusDto;
import com.hyrrapp.modules.jobs.syndication.entity.JobSyndicationPublication;
import com.hyrrapp.modules.jobs.syndication.repository.JobSyndicationPublicationRepository;
import com.hyrrapp.modules.jobs.syndication.service.JobSyndicationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobSyndicationServiceImpl implements JobSyndicationService {

    private final JobSyndicationPublicationRepository syndicationRepo;
    private final JobPostingRepository jobPostingRepository;
    private final JobAuthorizationService jobAuthorizationService;
    private final JobSlugService jobSlugService;
    private final JobSeoService jobSeoService;
    private final ObjectMapper objectMapper;

    private static final Set<String> ALLOWED_PROVIDERS = Set.of(
            "GOOGLE_JOBS",
            "LINKEDIN_LIMITED_LISTINGS",
            "INDEED_FEED",
            "CUSTOM_WEBHOOK"
    );

    @Override
    public boolean isEligibleForSyndication(JobPosting job) {
        if (job == null) return false;
        // Must be ACTIVE, APPROVED, unexpired
        return job.isPubliclyDiscoverable();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobSyndicationStatusDto> getJobSyndicationStatuses(Long jobId, UserPrincipal principal) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        // Enforce company / recruiter authorization
        jobAuthorizationService.checkCanEditJob(job, principal);

        List<JobSyndicationPublication> existingPubs = syndicationRepo.findByJobId(jobId);
        Map<String, JobSyndicationPublication> pubMap = new HashMap<>();
        for (JobSyndicationPublication pub : existingPubs) {
            pubMap.put(pub.getProvider(), pub);
        }

        boolean eligible = isEligibleForSyndication(job);
        String reason = eligible ? "Eligible for distribution" : "Job is not publicly active or approved";

        List<JobSyndicationStatusDto> result = new ArrayList<>();
        for (String provider : ALLOWED_PROVIDERS) {
            JobSyndicationPublication pub = pubMap.get(provider);
            if (pub != null) {
                result.add(mapToDto(pub, eligible, reason));
            } else {
                result.add(JobSyndicationStatusDto.builder()
                        .jobId(jobId)
                        .companyId(job.getCompanyId())
                        .provider(provider)
                        .status("NOT_CONFIGURED")
                        .isEligible(eligible)
                        .eligibilityReason(reason)
                        .retryCount(0)
                        .maxRetries(5)
                        .feedExportCount(0)
                        .build());
            }
        }
        return result;
    }

    @Override
    @Transactional
    public JobSyndicationStatusDto syndicateJob(Long jobId, String provider, UserPrincipal principal) {
        String cleanProvider = validateProvider(provider);
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        jobAuthorizationService.checkCanEditJob(job, principal);

        if (!isEligibleForSyndication(job)) {
            throw new BadRequestException("Job is not eligible for syndication. It must be ACTIVE, APPROVED, and not expired.");
        }

        JobSyndicationPublication pub = syndicationRepo.findByJobIdAndProvider(jobId, cleanProvider)
                .orElseGet(() -> JobSyndicationPublication.builder()
                        .jobId(jobId)
                        .companyId(job.getCompanyId())
                        .provider(cleanProvider)
                        .build());

        pub.setStatus("SYNCED");
        pub.setExternalJobId("ext-" + cleanProvider.toLowerCase() + "-" + jobId);
        pub.setExternalUrl(jobSeoService.getCanonicalBaseUrl() + jobSlugService.buildPublicJobPath(job.getId(), job.getTitle(), job.getCompany(), job.getLocation()));
        pub.setLastSyncedAt(LocalDateTime.now());
        pub.setLastAttemptAt(LocalDateTime.now());
        pub.setFeedExportCount(pub.getFeedExportCount() != null ? pub.getFeedExportCount() + 1 : 1);
        pub.setErrorMessage(null);

        try {
            pub.setPayloadSnapshotJson(jobSeoService.generateJobPostingJsonLd(job));
        } catch (Exception ignored) {
        }

        JobSyndicationPublication saved = syndicationRepo.save(pub);
        return mapToDto(saved, true, "Successfully syndicated");
    }

    @Override
    @Transactional
    public JobSyndicationStatusDto retrySyndication(Long jobId, String provider, UserPrincipal principal) {
        String cleanProvider = validateProvider(provider);
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        jobAuthorizationService.checkCanEditJob(job, principal);

        JobSyndicationPublication pub = syndicationRepo.findByJobIdAndProvider(jobId, cleanProvider)
                .orElseThrow(() -> new ResourceNotFoundException("Syndication record not found for provider " + cleanProvider));

        if (!isEligibleForSyndication(job)) {
            pub.setStatus("FAILED");
            pub.setErrorMessage("Job is no longer eligible for syndication");
            pub.setLastAttemptAt(LocalDateTime.now());
            syndicationRepo.save(pub);
            return mapToDto(pub, false, "Job is not eligible for syndication");
        }

        pub.setRetryCount(pub.getRetryCount() != null ? pub.getRetryCount() + 1 : 1);
        pub.setLastAttemptAt(LocalDateTime.now());
        pub.setStatus("SYNCED");
        pub.setLastSyncedAt(LocalDateTime.now());
        pub.setErrorMessage(null);

        JobSyndicationPublication saved = syndicationRepo.save(pub);
        return mapToDto(saved, true, "Retried and synchronized successfully");
    }

    @Override
    @Transactional
    public JobSyndicationStatusDto removeSyndication(Long jobId, String provider, UserPrincipal principal) {
        String cleanProvider = validateProvider(provider);
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        jobAuthorizationService.checkCanEditJob(job, principal);

        JobSyndicationPublication pub = syndicationRepo.findByJobIdAndProvider(jobId, cleanProvider)
                .orElseThrow(() -> new ResourceNotFoundException("Syndication record not found for provider " + cleanProvider));

        pub.setStatus("REMOVED");
        pub.setLastAttemptAt(LocalDateTime.now());
        pub.setErrorMessage("Syndication withdrawn by recruiter");

        JobSyndicationPublication saved = syndicationRepo.save(pub);
        return mapToDto(saved, isEligibleForSyndication(job), "Syndication removed");
    }

    @Override
    @Transactional(readOnly = true)
    public String generateSyndicationFeedXml() {
        String baseUrl = jobSeoService.getCanonicalBaseUrl();
        List<JobPosting> activeJobs = jobPostingRepository.findAll().stream()
                .filter(this::isEligibleForSyndication)
                .toList();

        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<source>\n");
        xml.append("  <publisher>HirrApp</publisher>\n");
        xml.append("  <publisherurl>").append(baseUrl).append("</publisherurl>\n");
        xml.append("  <lastBuildDate>").append(java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC).format(DateTimeFormatter.RFC_1123_DATE_TIME)).append("</lastBuildDate>\n");

        for (JobPosting job : activeJobs) {
            String path = jobSlugService.buildPublicJobPath(job.getId(), job.getTitle(), job.getCompany(), job.getLocation());
            String jobUrl = baseUrl + path;

            xml.append("  <job>\n");
            xml.append("    <title><![CDATA[").append(cleanCdata(job.getTitle())).append("]]></title>\n");
            xml.append("    <date><![CDATA[").append(job.getPublishedAt() != null ? job.getPublishedAt().format(DateTimeFormatter.ISO_LOCAL_DATE) : "").append("]]></date>\n");
            xml.append("    <referencenumber><![CDATA[").append(job.getId()).append("]]></referencenumber>\n");
            xml.append("    <url><![CDATA[").append(jobUrl).append("]]></url>\n");
            xml.append("    <company><![CDATA[").append(cleanCdata(job.getCompany())).append("]]></company>\n");
            xml.append("    <city><![CDATA[").append(cleanCdata(job.getLocation())).append("]]></city>\n");
            xml.append("    <jobtype><![CDATA[").append(cleanCdata(job.getEmploymentType())).append("]]></jobtype>\n");
            xml.append("    <description><![CDATA[").append(cleanCdata(job.getDescription())).append("]]></description>\n");
            if (!Boolean.FALSE.equals(job.getIsSalaryDisclosed())) {
                xml.append("    <salary><![CDATA[").append(cleanCdata(job.getFormattedSalary(false))).append("]]></salary>\n");
            }
            xml.append("  </job>\n");
        }

        xml.append("</source>\n");
        return xml.toString();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobSyndicationStatusDto.SyndicationJobItemDto> generateSyndicationFeedJson() {
        String baseUrl = jobSeoService.getCanonicalBaseUrl();
        return jobPostingRepository.findAll().stream()
                .filter(this::isEligibleForSyndication)
                .map(job -> {
                    String path = jobSlugService.buildPublicJobPath(job.getId(), job.getTitle(), job.getCompany(), job.getLocation());
                    return JobSyndicationStatusDto.SyndicationJobItemDto.builder()
                            .jobId(job.getId())
                            .title(job.getTitle())
                            .company(job.getCompany())
                            .location(job.getLocation())
                            .employmentType(job.getEmploymentType())
                            .description(job.getDescription())
                            .url(baseUrl + path)
                            .salary(job.getFormattedSalary(false))
                            .publishedAt(job.getPublishedAt())
                            .expiresAt(job.getExpiresAt())
                            .build();
                })
                .toList();
    }

    private String validateProvider(String provider) {
        if (provider == null || provider.isBlank()) {
            throw new BadRequestException("Provider must not be empty");
        }
        String clean = provider.trim().toUpperCase();
        if (!ALLOWED_PROVIDERS.contains(clean)) {
            throw new BadRequestException("Unsupported syndication provider: " + provider + ". Allowed: " + ALLOWED_PROVIDERS);
        }
        return clean;
    }

    private JobSyndicationStatusDto mapToDto(JobSyndicationPublication pub, boolean eligible, String reason) {
        return JobSyndicationStatusDto.builder()
                .id(pub.getId())
                .jobId(pub.getJobId())
                .companyId(pub.getCompanyId())
                .provider(pub.getProvider())
                .status(pub.getStatus())
                .externalJobId(pub.getExternalJobId())
                .externalUrl(pub.getExternalUrl())
                .feedExportCount(pub.getFeedExportCount())
                .retryCount(pub.getRetryCount())
                .maxRetries(pub.getMaxRetries())
                .lastSyncedAt(pub.getLastSyncedAt())
                .lastAttemptAt(pub.getLastAttemptAt())
                .errorMessage(pub.getErrorMessage())
                .isEligible(eligible)
                .eligibilityReason(reason)
                .build();
    }

    private String cleanCdata(String str) {
        if (str == null) return "";
        return str.replace("]]>", "]]&gt;");
    }
}
