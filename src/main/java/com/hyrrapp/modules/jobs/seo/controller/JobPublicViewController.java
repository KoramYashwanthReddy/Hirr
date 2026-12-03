package com.hyrrapp.modules.jobs.seo.controller;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.jobs.seo.dto.JobSeoMetadataDto;
import com.hyrrapp.modules.jobs.seo.service.JobSeoService;
import com.hyrrapp.modules.jobs.seo.service.JobSlugService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.net.URI;
import java.util.Optional;

@Slf4j
@Controller
@RequiredArgsConstructor
public class JobPublicViewController {

    private final JobSlugService jobSlugService;
    private final JobSeoService jobSeoService;
    private final JobPostingRepository jobPostingRepository;
    private final ObjectProvider<CacheService> cacheServiceProvider;

    @GetMapping(value = {"/jobs/{slugOrId}", "/jobs/{slugOrId}/"}, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> renderPublicJobPage(@PathVariable String slugOrId) {
        Optional<Long> jobIdOpt = jobSlugService.extractJobId(slugOrId);
        if (jobIdOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(renderNotFoundHtml("Job Not Found", "The requested job identifier is invalid or does not exist."));
        }

        Long jobId = jobIdOpt.get();
        CacheService cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        String htmlCacheKey = "hirr:jobs:public:html:" + jobId;

        Optional<JobPosting> jobOpt = jobPostingRepository.findById(jobId);
        if (jobOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(renderNotFoundHtml("Job Not Found", "This job posting does not exist or may have been removed."));
        }

        JobPosting job = jobOpt.get();

        // 301 Permanent Redirect to canonical URL if slug is outdated or pure numeric ID
        boolean isCanonical = jobSlugService.isCanonicalSlug(slugOrId, job.getId(), job.getTitle(), job.getCompany(), job.getLocation());
        if (!isCanonical) {
            String canonicalRelative = jobSlugService.buildPublicJobPath(job.getId(), job.getTitle(), job.getCompany(), job.getLocation());
            return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                    .location(URI.create(canonicalRelative))
                    .build();
        }

        // Backend visibility check
        boolean isDiscoverable = job.isPubliclyDiscoverable();
        if (!isDiscoverable) {
            // Check why: expired, closed, or draft
            String status = job.getStatus() != null ? job.getStatus().toUpperCase() : "UNKNOWN";
            boolean isApproved = job.getApprovalStatus() == null
                    || "APPROVED".equalsIgnoreCase(job.getApprovalStatus());
            boolean isExpired = job.getExpiresAt() != null
                    && !job.getExpiresAt().isAfter(java.time.LocalDateTime.now());
            boolean isPublishedHistory = job.getPublishedAt() != null;
            boolean isNotScheduledForFuture = job.getScheduledPublishAt() == null
                    || !job.getScheduledPublishAt().isAfter(java.time.LocalDateTime.now());
            if (isApproved && isPublishedHistory && isNotScheduledForFuture
                    && ("CLOSED".equals(status) || "EXPIRED".equals(status) || isExpired)) {
                // Return 200 with clear closed status for candidate transparency & search engines
                JobSeoMetadataDto seo = jobSeoService.generateJobSeoMetadata(job);
                return ResponseEntity.ok(renderPublicJobHtml(job, seo, false));
            }
            // For DRAFT or REJECTED or PENDING approval, return 404 to avoid leaking private postings
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(renderNotFoundHtml("Listing Inactive", "This job posting is not currently available for public viewing."));
        }

        // Check cache for active discoverable public job HTML
        if (cacheService != null && cacheService.isAvailable()) {
            try {
                Optional<String> cachedHtml = cacheService.getString(htmlCacheKey);
                if (cachedHtml.isPresent()) {
                    return ResponseEntity.ok(cachedHtml.get());
                }
            } catch (Exception ex) {
                log.debug("Failed to read public job HTML cache for key {}: {}", htmlCacheKey, ex.getMessage());
            }
        }

        JobSeoMetadataDto seo = jobSeoService.generateJobSeoMetadata(job);
        String html = renderPublicJobHtml(job, seo, true);

        if (cacheService != null && cacheService.isAvailable()) {
            try {
                cacheService.setString(htmlCacheKey, html, 300L); // 5 minutes TTL
            } catch (Exception ex) {
                log.debug("Failed to cache public job HTML for key {}: {}", htmlCacheKey, ex.getMessage());
            }
        }

        return ResponseEntity.ok(html);
    }

    private String renderPublicJobHtml(JobPosting job, JobSeoMetadataDto seo, boolean isActive) {
        String title = escapeHtml(seo.getPageTitle());
        String metaDesc = escapeHtml(seo.getMetaDescription());
        String canonical = escapeHtml(seo.getCanonicalUrl());
        String robots = escapeHtml(seo.getRobotsDirective());
        String ogTitle = escapeHtml(seo.getOgTitle());
        String ogDesc = escapeHtml(seo.getOgDescription());
        String ogUrl = escapeHtml(seo.getOgUrl());
        String ogImage = escapeHtml(seo.getOgImage());
        String twitterTitle = escapeHtml(seo.getTwitterTitle());
        String twitterDesc = escapeHtml(seo.getTwitterDescription());
        String twitterImage = escapeHtml(seo.getTwitterImage());
        String jsonLd = seo.getStructuredDataJsonLd() != null ? seo.getStructuredDataJsonLd() : "";

        String jobTitle = escapeHtml(job.getTitle() != null ? job.getTitle() : "Job Opening");
        String companyName = escapeHtml(job.getCompany() != null ? job.getCompany() : "HirrApp Employer");
        String location = escapeHtml(job.getLocation() != null ? job.getLocation() : "Remote");
        String employmentType = escapeHtml(job.getEmploymentType() != null ? job.getEmploymentType() : "Full-time");
        String workplaceType = escapeHtml(job.getWorkplaceType());
        String salary = escapeHtml(job.getFormattedSalary(false));
        String rawDescription = job.getDescription() != null ? job.getDescription() : "No detailed description provided.";

        // Notice for closed/expired
        String statusBanner = "";
        if (!isActive) {
            statusBanner = """
                <div style="background: #FEF3C7; border: 1px solid #F59E0B; color: #92400E; padding: 14px 20px; border-radius: 8px; margin-bottom: 24px; font-weight: 500; display: flex; align-items: center; gap: 10px;">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                    <span>This position is no longer accepting applications. Feel free to browse our active listings.</span>
                </div>
            """;
        }

        String applyButtonHtml;
        if (isActive) {
            applyButtonHtml = String.format("""
                <a href="/app/user/job-detail/job-detail.html?id=%d" class="btn-apply-main" id="btn-public-apply">
                    Apply Now ⚡
                </a>
            """, job.getId());
        } else {
            applyButtonHtml = """
                <button disabled class="btn-apply-main" style="background:#94A3B8; cursor:not-allowed;">Applications Closed</button>
            """;
        }

        return String.format("""
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>%s</title>
    <meta name="description" content="%s">
    <link rel="canonical" href="%s">
    <meta name="robots" content="%s">

    <!-- Open Graph Metadata -->
    <meta property="og:type" content="article">
    <meta property="og:title" content="%s">
    <meta property="og:description" content="%s">
    <meta property="og:url" content="%s">
    <meta property="og:site_name" content="HirrApp">
    <meta property="og:image" content="%s">

    <!-- Twitter Card Metadata -->
    <meta name="twitter:card" content="summary_large_image">
    <meta name="twitter:title" content="%s">
    <meta name="twitter:description" content="%s">
    <meta name="twitter:image" content="%s">

    <link rel="icon" type="image/png" href="/assets/favicon.png">
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet">

    <!-- Schema.org JobPosting Structured Data -->
    %s

    <style>
        :root {
            --primary: #0A66C2;
            --primary-hover: #004182;
            --bg-page: #F3F4F6;
            --card-bg: #FFFFFF;
            --text-main: #1E293B;
            --text-muted: #64748B;
            --border-color: #E2E8F0;
        }
        * { box-sizing: border-box; margin: 0; padding: 0; }
        body { font-family: 'Inter', system-ui, -apple-system, sans-serif; background-color: var(--bg-page); color: var(--text-main); line-height: 1.6; }
        .public-nav { background: #FFFFFF; border-bottom: 1px solid var(--border-color); padding: 14px 24px; position: sticky; top: 0; z-index: 50; display: flex; align-items: center; justify-content: space-between; }
        .public-brand { display: flex; align-items: center; gap: 8px; text-decoration: none; font-size: 20px; font-weight: 800; color: #0A66C2; }
        .public-container { max-width: 900px; margin: 32px auto; padding: 0 16px; }
        .job-card { background: var(--card-bg); border-radius: 12px; border: 1px solid var(--border-color); padding: 32px; box-shadow: 0 1px 3px rgba(0,0,0,0.05); }
        .job-title-row { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; }
        .job-title { font-size: 26px; font-weight: 800; color: var(--text-main); line-height: 1.25; margin-bottom: 6px; }
        .company-name { font-size: 16px; font-weight: 600; color: var(--primary); margin-bottom: 16px; }
        .meta-pills { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 24px; }
        .pill { background: #F1F5F9; color: #334155; padding: 6px 12px; border-radius: 20px; font-size: 13px; font-weight: 500; }
        .pill-salary { background: #ECFDF5; color: #065F46; font-weight: 600; }
        .action-row { display: flex; align-items: center; gap: 12px; padding: 20px 0; border-top: 1px solid var(--border-color); border-bottom: 1px solid var(--border-color); margin-bottom: 28px; }
        .btn-apply-main { background: var(--primary); color: #FFF; text-decoration: none; padding: 12px 28px; border-radius: 24px; font-weight: 700; font-size: 15px; display: inline-flex; align-items: center; gap: 8px; border: none; cursor: pointer; transition: background 0.2s; }
        .btn-apply-main:hover { background: var(--primary-hover); }
        .btn-share { background: #FFF; color: #334155; border: 1px solid var(--border-color); padding: 11px 20px; border-radius: 24px; font-weight: 600; font-size: 14px; cursor: pointer; display: inline-flex; align-items: center; gap: 8px; transition: all 0.2s; }
        .btn-share:hover { background: #F8FAFC; border-color: #CBD5E1; }
        .section-heading { font-size: 18px; font-weight: 700; margin-bottom: 12px; color: var(--text-main); }
        .job-desc-content { font-size: 15px; color: #334155; white-space: pre-wrap; line-height: 1.7; }
        .share-modal { display: none; position: fixed; inset: 0; background: rgba(0,0,0,0.5); z-index: 100; align-items: center; justify-content: center; }
        .share-modal.open { display: flex; }
        .share-card { background: #FFF; border-radius: 12px; padding: 24px; max-width: 480px; width: 90%%; }
        .share-options { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin: 20px 0; }
        .share-opt-btn { background: #F8FAFC; border: 1px solid var(--border-color); padding: 12px; border-radius: 8px; font-size: 12px; font-weight: 600; text-decoration: none; color: #1E293B; display: flex; flex-direction: column; align-items: center; gap: 6px; cursor: pointer; }
        .share-opt-btn:hover { background: #F1F5F9; }
        .copy-input-row { display: flex; gap: 8px; margin-top: 14px; }
        .copy-input { flex: 1; padding: 10px 14px; border: 1px solid var(--border-color); border-radius: 6px; font-size: 13px; color: #475569; background: #F8FAFC; }
        .toast { position: fixed; bottom: 24px; left: 50%%; transform: translateX(-50%%); background: #1E293B; color: #FFF; padding: 10px 20px; border-radius: 20px; font-size: 14px; z-index: 200; opacity: 0; pointer-events: none; transition: opacity 0.2s; }
        .toast.show { opacity: 1; }
    </style>
</head>
<body>
    <header class="public-nav">
        <a href="/" class="public-brand">
            <svg width="24" height="24" viewBox="0 0 24 24" fill="#0A66C2"><rect x="2" y="2" width="20" height="20" rx="4"/><path d="M7 17V10H9.5V17H7ZM8.25 8.7C7.45 8.7 6.8 8.05 6.8 7.25C6.8 6.45 7.45 5.8 8.25 5.8C9.05 5.8 9.7 6.45 9.7 7.25C9.7 8.05 9.05 8.7 8.25 8.7ZM11 17V10H13.4V11H13.5C13.8 10.4 14.6 9.8 15.8 9.8C18.2 9.8 18.7 11.4 18.7 13.5V17H16.2V14C16.2 13.2 16.2 12.2 15 12.2C13.8 12.2 13.6 13.1 13.6 14V17H11Z" fill="#FFF"/></svg>
            HirrApp
        </a>
        <div>
            <a href="/auth/login/" style="color: #0A66C2; text-decoration: none; font-weight: 600; margin-right: 16px;">Sign In</a>
            <a href="/auth/register/" style="background: #0A66C2; color: #FFF; text-decoration: none; padding: 8px 16px; border-radius: 18px; font-weight: 600;">Join Now</a>
        </div>
    </header>

    <main class="public-container">
        %s
        <div class="job-card">
            <div class="job-title-row">
                <div>
                    <h1 class="job-title">%s</h1>
                    <div class="company-name">%s</div>
                </div>
            </div>

            <div class="meta-pills">
                <span class="pill">%s</span>
                <span class="pill">%s</span>
                <span class="pill">%s</span>
                <span class="pill pill-salary">💰 %s</span>
            </div>

            <div class="action-row">
                %s
                <button class="btn-share" id="btn-open-share">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/></svg>
                    Share Job
                </button>
            </div>

            <h2 class="section-heading">About the Role</h2>
            <div class="job-desc-content">%s</div>
        </div>
    </main>

    <!-- Share Dialog -->
    <div class="share-modal" id="share-modal">
        <div class="share-card">
            <div style="display:flex; justify-content:space-between; align-items:center;">
                <h3 style="font-size: 18px; font-weight: 700;">Share this Job</h3>
                <button id="btn-close-share" style="background:none; border:none; font-size:20px; cursor:pointer;">&times;</button>
            </div>
            <p style="font-size:13px; color:#64748B; margin-top:4px;">Share this opportunity with your professional network.</p>

            <div class="share-options">
                <a id="share-linkedin" class="share-opt-btn" target="_blank" rel="noopener noreferrer">
                    <span>💼</span>
                    <span>LinkedIn</span>
                </a>
                <a id="share-twitter" class="share-opt-btn" target="_blank" rel="noopener noreferrer">
                    <span>🐦</span>
                    <span>X (Twitter)</span>
                </a>
                <a id="share-whatsapp" class="share-opt-btn" target="_blank" rel="noopener noreferrer">
                    <span>💬</span>
                    <span>WhatsApp</span>
                </a>
                <a id="share-email" class="share-opt-btn">
                    <span>✉️</span>
                    <span>Email</span>
                </a>
            </div>

            <div class="copy-input-row">
                <input type="text" class="copy-input" id="share-url-input" readonly value="%s">
                <button class="btn-share" id="btn-copy-link" style="border-radius:6px;">Copy</button>
            </div>
        </div>
    </div>

    <div class="toast" id="toast">Link copied to clipboard!</div>

    <script>
        (function() {
            var shareUrl = '%s';
            var title = '%s';
            var modal = document.getElementById('share-modal');
            var btnOpen = document.getElementById('btn-open-share');
            var btnClose = document.getElementById('btn-close-share');
            var btnCopy = document.getElementById('btn-copy-link');
            var toast = document.getElementById('toast');

            if (btnOpen) {
                btnOpen.addEventListener('click', function() {
                    if (navigator.share) {
                        navigator.share({ title: title, url: shareUrl }).catch(function() {
                            if (modal) modal.classList.add('open');
                        });
                    } else if (modal) {
                        modal.classList.add('open');
                    }
                });
            }
            if (btnClose && modal) {
                btnClose.addEventListener('click', function() { modal.classList.remove('open'); });
            }
            if (modal) {
                modal.addEventListener('click', function(e) { if (e.target === modal) modal.classList.remove('open'); });
            }

            // Share channels
            var li = document.getElementById('share-linkedin');
            if (li) li.href = 'https://www.linkedin.com/sharing/share-offsite/?url=' + encodeURIComponent(shareUrl);

            var tw = document.getElementById('share-twitter');
            if (tw) tw.href = 'https://twitter.com/intent/tweet?text=' + encodeURIComponent('Check out this job opening: ' + title) + '&url=' + encodeURIComponent(shareUrl);

            var wa = document.getElementById('share-whatsapp');
            if (wa) wa.href = 'https://api.whatsapp.com/send?text=' + encodeURIComponent(title + ' - ' + shareUrl);

            var em = document.getElementById('share-email');
            if (em) em.href = 'mailto:?subject=' + encodeURIComponent(title) + '&body=' + encodeURIComponent('Take a look at this job opening on HirrApp: ' + shareUrl);

            function showToast(msg) {
                if (!toast) return;
                toast.textContent = msg;
                toast.classList.add('show');
                setTimeout(function() { toast.classList.remove('show'); }, 2500);
            }

            if (btnCopy) {
                btnCopy.addEventListener('click', function() {
                    if (navigator.clipboard) {
                        navigator.clipboard.writeText(shareUrl).then(function() {
                            showToast('Link copied to clipboard!');
                        }).catch(function() {
                            showToast('Link copied!');
                        });
                    } else {
                        var inp = document.getElementById('share-url-input');
                        if (inp) { inp.select(); document.execCommand('copy'); }
                        showToast('Link copied!');
                    }
                });
            }
        })();
    </script>
</body>
</html>
        """,
                title, metaDesc, canonical, robots,
                ogTitle, ogDesc, ogUrl, ogImage,
                twitterTitle, twitterDesc, twitterImage,
                jsonLd.isBlank() ? "" : "<script type=\"application/ld+json\">\n" + jsonLd + "\n    </script>",
                statusBanner,
                jobTitle, companyName,
                location, employmentType, workplaceType, salary,
                applyButtonHtml,
                rawDescription,
                canonical, canonical, jobTitle
        );
    }

    private String renderNotFoundHtml(String heading, String message) {
        return String.format("""
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>%s | HirrApp</title>
    <meta name="robots" content="noindex, follow">
    <link rel="icon" type="image/png" href="/assets/favicon.png">
    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;600;700&display=swap" rel="stylesheet">
    <style>
        body { font-family: 'Inter', sans-serif; background: #F8FAFC; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; color: #1E293B; }
        .card { background: #FFF; border: 1px solid #E2E8F0; border-radius: 12px; padding: 48px; max-width: 520px; text-align: center; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.05); }
        h1 { font-size: 24px; font-weight: 700; margin-bottom: 8px; color: #0F172A; }
        p { color: #64748B; margin-bottom: 24px; font-size: 15px; }
        a { background: #0A66C2; color: #FFF; text-decoration: none; padding: 10px 24px; border-radius: 20px; font-weight: 600; display: inline-block; }
    </style>
</head>
<body>
    <div class="card">
        <h1>%s</h1>
        <p>%s</p>
        <a href="/">Browse All Jobs &rarr;</a>
    </div>
</body>
</html>
        """, escapeHtml(heading), escapeHtml(heading), escapeHtml(message));
    }

    private String escapeHtml(String str) {
        if (str == null) return "";
        return str.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#039;");
    }
}
