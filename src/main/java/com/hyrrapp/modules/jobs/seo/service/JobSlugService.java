package com.hyrrapp.modules.jobs.seo.service;

import java.util.Optional;

/**
 * Service for deterministic, SEO-friendly job URL slug generation, parsing, and canonicalization.
 * URL pattern: /jobs/{slug}-{id} (e.g., /jobs/senior-java-engineer-google-bangalore-12).
 */
public interface JobSlugService {

    /**
     * Generates a clean, normalized, URL-safe slug from title, company name, and location.
     * Special characters are stripped, spaces turned to hyphens, lowercase normalized.
     */
    String generateSlug(String title, String company, String location);

    /**
     * Builds the full public relative path including the canonical slug and ID: /jobs/{slug}-{id}.
     */
    String buildPublicJobPath(Long jobId, String title, String company, String location);

    /**
     * Extracts the authoritative numeric job ID from a public slug-or-id path parameter.
     * Handles:
     * - "12" -> 12
     * - "senior-java-engineer-google-bangalore-12" -> 12
     * - "senior-software-engineer-12" -> 12
     * Returns Optional.empty() if no valid numeric ID can be resolved.
     */
    Optional<Long> extractJobId(String slugOrId);

    /**
     * Checks if the given path segment matches the canonical slug-id format.
     */
    boolean isCanonicalSlug(String slugOrId, Long jobId, String title, String company, String location);
}
