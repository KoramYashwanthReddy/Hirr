package com.hyrrapp.modules.jobs.seo.service;

import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.jobs.seo.dto.JobSeoMetadataDto;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

/**
 * Service for technical SEO, canonical metadata, Schema.org JobPosting structured data,
 * XML sitemaps, and robots.txt.
 */
public interface JobSeoService {

    /**
     * Resolves the configured canonical base URL (e.g. "http://localhost:8080" in dev or "https://hyrrapp.com" in prod).
     * Guaranteed to have no trailing slash.
     */
    String getCanonicalBaseUrl();

    /**
     * Builds complete SEO metadata and Open Graph / Twitter Card tags for a public job.
     */
    JobSeoMetadataDto generateJobSeoMetadata(JobPosting job);

    /**
     * Generates Schema.org JobPosting JSON-LD string with strict injection immunity.
     * Escapes </script> to \u003c/script\u003e and neutralizes HTML/script injection vectors.
     */
    String generateJobPostingJsonLd(JobPosting job);

    /**
     * Generates standard XML sitemap for all active, public, eligible jobs.
     */
    String generateJobsSitemapXml();

    /**
     * Generates standard robots.txt content referencing the canonical sitemap.
     */
    String generateRobotsTxt();
}
