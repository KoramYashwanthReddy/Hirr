package com.hyrrapp.modules.jobs.syndication.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.syndication.dto.JobSyndicationStatusDto;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

import java.util.List;

/**
 * Service managing external job distribution, XML/JSON feeds, and partner integrations.
 */
public interface JobSyndicationService {

    /**
     * Retrieves syndication publication statuses for a specific job.
     */
    List<JobSyndicationStatusDto> getJobSyndicationStatuses(Long jobId, UserPrincipal principal);

    /**
     * Initiates external syndication of a job to a specific provider.
     */
    JobSyndicationStatusDto syndicateJob(Long jobId, String provider, UserPrincipal principal);

    /**
     * Retries failed syndication for a job to a provider.
     */
    JobSyndicationStatusDto retrySyndication(Long jobId, String provider, UserPrincipal principal);

    /**
     * Removes or closes an external publication for a closed or expired job.
     */
    JobSyndicationStatusDto removeSyndication(Long jobId, String provider, UserPrincipal principal);

    /**
     * Generates a standard XML syndication feed (Google Jobs / RSS 2.0 compatible)
     * containing only active, eligible, published jobs.
     */
    String generateSyndicationFeedXml();

    /**
     * Generates a JSON syndication feed for integration partners.
     */
    List<JobSyndicationStatusDto.SyndicationJobItemDto> generateSyndicationFeedJson();

    /**
     * Validates if a job is eligible for external publication according to business,
     * lifecycle, verification, and moderation rules.
     */
    boolean isEligibleForSyndication(JobPosting job);
}
