package com.hyrrapp.modules.jobs.seo.service.impl;

import com.hyrrapp.modules.jobs.seo.service.JobSlugService;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class JobSlugServiceImpl implements JobSlugService {

    private static final Pattern NON_LATIN = Pattern.compile("[^\\w-]");
    private static final Pattern WHITESPACE = Pattern.compile("[\\s_]+");
    private static final Pattern MULTI_HYPHEN = Pattern.compile("-+");
    private static final Pattern TRAILING_ID_PATTERN = Pattern.compile("(?:^|.*?)-?(\\d+)$");

    @Override
    public String generateSlug(String title, String company, String location) {
        StringBuilder sb = new StringBuilder();
        if (title != null && !title.isBlank()) {
            sb.append(title.trim());
        }
        if (company != null && !company.isBlank()) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(company.trim());
        }
        if (location != null && !location.isBlank()) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(location.trim());
        }

        String raw = sb.length() > 0 ? sb.toString() : "job-opening";
        String normalized = Normalizer.normalize(raw, Normalizer.Form.NFD);
        String slug = NON_LATIN.matcher(WHITESPACE.matcher(normalized).replaceAll("-")).replaceAll("");
        slug = MULTI_HYPHEN.matcher(slug).replaceAll("-").toLowerCase(Locale.ENGLISH);

        if (slug.startsWith("-")) {
            slug = slug.substring(1);
        }
        if (slug.endsWith("-")) {
            slug = slug.substring(0, slug.length() - 1);
        }
        if (slug.isBlank()) {
            slug = "job-opening";
        }
        if (slug.length() > 80) {
            slug = slug.substring(0, 80);
            if (slug.endsWith("-")) {
                slug = slug.substring(0, slug.length() - 1);
            }
        }
        return slug;
    }

    @Override
    public String buildPublicJobPath(Long jobId, String title, String company, String location) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null");
        }
        String slug = generateSlug(title, company, location);
        return "/jobs/" + slug + "-" + jobId;
    }

    @Override
    public Optional<Long> extractJobId(String slugOrId) {
        if (slugOrId == null || slugOrId.isBlank()) {
            return Optional.empty();
        }
        String clean = slugOrId.trim();
        if (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }

        // Direct pure numeric ID check
        try {
            long parsed = Long.parseLong(clean);
            if (parsed > 0) {
                return Optional.of(parsed);
            }
        } catch (NumberFormatException ignored) {
            // Not purely numeric, try extracting suffix ID
        }

        Matcher matcher = TRAILING_ID_PATTERN.matcher(clean);
        if (matcher.find()) {
            try {
                long parsed = Long.parseLong(matcher.group(1));
                if (parsed > 0) {
                    return Optional.of(parsed);
                }
            } catch (NumberFormatException ignored) {
            }
        }

        return Optional.empty();
    }

    @Override
    public boolean isCanonicalSlug(String slugOrId, Long jobId, String title, String company, String location) {
        if (slugOrId == null || jobId == null) return false;
        String clean = slugOrId.trim();
        if (clean.endsWith("/")) clean = clean.substring(0, clean.length() - 1);
        String expectedSlugAndId = generateSlug(title, company, location) + "-" + jobId;
        return expectedSlugAndId.equalsIgnoreCase(clean);
    }
}
