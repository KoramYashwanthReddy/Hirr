package com.hyrrapp.modules.jobs.transparency;

import com.hyrrapp.modules.superadmin.entity.JobPosting;

public interface JobTransparencyConsolidationService {

    /**
     * Consolidates salary, employment conditions, requirements, and information quality
     * into a single authoritative snapshot for cross-surface rendering.
     */
    JobTransparencySnapshotDto consolidateTransparency(JobPosting job, boolean isPrivilegedViewer);

    /**
     * Verifies that candidate search, recommendation feeds, and detail pages display
     * semantically identical salary, workplace, and employment terms.
     */
    boolean verifyCrossSurfaceConsistency(JobPosting job, String searchSalary, String recommendationSalary, String detailSalary);

    /**
     * Invalidates search and recommendation caches when job transparency terms are modified.
     */
    void invalidateJobTransparencyCaches(Long jobId);
}

