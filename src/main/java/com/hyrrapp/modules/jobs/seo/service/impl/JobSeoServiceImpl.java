package com.hyrrapp.modules.jobs.seo.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.modules.jobs.seo.dto.JobSeoMetadataDto;
import com.hyrrapp.modules.jobs.seo.service.JobSeoService;
import com.hyrrapp.modules.jobs.seo.service.JobSlugService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobSeoServiceImpl implements JobSeoService {

    private final JobSlugService jobSlugService;
    private final JobPostingRepository jobPostingRepository;
    private final ObjectMapper objectMapper;

    @Value("${hyrrapp.public-base-url:http://localhost:8080}")
    private String configuredPublicBaseUrl;

    @Override
    public String getCanonicalBaseUrl() {
        if (configuredPublicBaseUrl == null || configuredPublicBaseUrl.isBlank()) {
            return "http://localhost:8080";
        }
        String clean = configuredPublicBaseUrl.trim();
        while (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return clean;
    }

    @Override
    public JobSeoMetadataDto generateJobSeoMetadata(JobPosting job) {
        if (job == null) {
            return null;
        }

        String baseUrl = getCanonicalBaseUrl();
        String relativePath = jobSlugService.buildPublicJobPath(job.getId(), job.getTitle(), job.getCompany(), job.getLocation());
        String canonicalUrl = baseUrl + relativePath;

        String companyName = job.getCompany() != null && !job.getCompany().isBlank() ? job.getCompany().trim() : "HirrApp Employer";
        String jobTitle = job.getTitle() != null && !job.getTitle().isBlank() ? job.getTitle().trim() : "Job Opening";
        String location = job.getLocation() != null && !job.getLocation().isBlank() ? job.getLocation().trim() : "Worldwide";

        // Deterministic Title: "Senior Java Engineer at Google in Bangalore | HirrApp"
        String pageTitle = String.format("%s at %s in %s | HirrApp", jobTitle, companyName, location);

        // Meta Description: clean, bounded, normalized
        String rawDesc = job.getDescription();
        String cleanDesc;
        if (rawDesc != null && !rawDesc.isBlank()) {
            String stripped = rawDesc.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
            if (stripped.length() > 155) {
                cleanDesc = stripped.substring(0, 152) + "...";
            } else {
                cleanDesc = stripped;
            }
        } else {
            cleanDesc = String.format("Explore career opportunities for %s at %s. Apply directly on HirrApp today.", jobTitle, companyName);
        }

        boolean isEligible = job.isPubliclyDiscoverable();
        String robotsDirective = isEligible ? "index, follow" : "noindex, follow";

        String jsonLd = isEligible ? generateJobPostingJsonLd(job) : null;
        String logoUrl = job.getCompanyLogoUrl() != null && !job.getCompanyLogoUrl().isBlank()
                ? job.getCompanyLogoUrl()
                : (baseUrl + "/assets/favicon.png");

        return JobSeoMetadataDto.builder()
                .jobId(job.getId())
                .title(jobTitle)
                .pageTitle(pageTitle)
                .metaDescription(cleanDesc)
                .canonicalUrl(canonicalUrl)
                .robotsDirective(robotsDirective)
                .isIndexable(isEligible)
                .ogTitle(pageTitle)
                .ogDescription(cleanDesc)
                .ogType("article")
                .ogUrl(canonicalUrl)
                .ogSiteName("HirrApp")
                .ogImage(logoUrl)
                .twitterCard("summary_large_image")
                .twitterTitle(pageTitle)
                .twitterDescription(cleanDesc)
                .twitterImage(logoUrl)
                .structuredDataJsonLd(jsonLd)
                .companyName(companyName)
                .location(location)
                .employmentType(job.getEmploymentType() != null ? job.getEmploymentType() : "FULL_TIME")
                .salaryDisplay(job.getFormattedSalary(false))
                .status(job.getStatus())
                .build();
    }

    @Override
    public String generateJobPostingJsonLd(JobPosting job) {
        if (job == null || !job.isPubliclyDiscoverable()) {
            return null;
        }

        try {
            ObjectNode root = objectMapper.createObjectNode();
            root.put("@context", "https://schema.org/");
            root.put("@type", "JobPosting");
            root.put("title", job.getTitle() != null ? job.getTitle().trim() : "Job Opening");

            String desc = job.getDescription();
            if (desc == null || desc.isBlank()) {
                desc = "Full details for " + root.get("title").asText() + " at " + (job.getCompany() != null ? job.getCompany() : "HirrApp") + ".";
            }
            root.put("description", desc);

            // Dates in ISO-8601
            DateTimeFormatter iso = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
            if (job.getPublishedAt() != null) {
                root.put("datePosted", job.getPublishedAt().format(iso));
            } else if (job.getCreatedAt() != null) {
                root.put("datePosted", job.getCreatedAt().format(iso));
            } else {
                root.put("datePosted", LocalDateTime.now().format(iso));
            }

            if (job.getExpiresAt() != null) {
                root.put("validThrough", job.getExpiresAt().format(iso));
            }

            // Employment Type mapping to Schema.org standards
            String empType = mapSchemaEmploymentType(job.getEmploymentType());
            root.put("employmentType", empType);

            // Hiring Organization
            ObjectNode org = root.putObject("hiringOrganization");
            org.put("@type", "Organization");
            org.put("name", job.getCompany() != null ? job.getCompany().trim() : "HirrApp Employer");
            if (job.getCompanyWebsite() != null && !job.getCompanyWebsite().isBlank()) {
                org.put("sameAs", job.getCompanyWebsite().trim());
            }
            if (job.getCompanyLogoUrl() != null && !job.getCompanyLogoUrl().isBlank()) {
                org.put("logo", job.getCompanyLogoUrl().trim());
            }

            // Workplace / Location
            String workMode = job.getWorkMode() != null ? job.getWorkMode().toLowerCase() : "on-site";
            if (workMode.contains("remote")) {
                root.put("jobLocationType", "TELECOMMUTE");
            }

            ObjectNode locationNode = root.putObject("jobLocation");
            locationNode.put("@type", "Place");
            ObjectNode addressNode = locationNode.putObject("address");
            addressNode.put("@type", "PostalAddress");
            addressNode.put("addressLocality", job.getLocation() != null ? job.getLocation().trim() : "Remote / Hybrid");

            // Base Salary (Only when disclosed and non-null)
            if (!Boolean.FALSE.equals(job.getIsSalaryDisclosed()) && (job.getSalaryMin() != null || job.getSalaryMax() != null)) {
                ObjectNode salaryNode = root.putObject("baseSalary");
                salaryNode.put("@type", "MonetaryAmount");
                salaryNode.put("currency", job.getCurrency() != null ? job.getCurrency() : "INR");

                ObjectNode valueNode = salaryNode.putObject("value");
                valueNode.put("@type", "QuantitativeValue");
                if (job.getSalaryMin() != null) {
                    valueNode.put("minValue", job.getSalaryMin());
                }
                if (job.getSalaryMax() != null) {
                    valueNode.put("maxValue", job.getSalaryMax());
                }
                String period = job.getPayPeriod() != null ? job.getPayPeriod().toUpperCase() : "ANNUAL";
                valueNode.put("unitText", "MONTHLY".equals(period) ? "MONTH" : ("HOURLY".equals(period) ? "HOUR" : "YEAR"));
            }

            // Direct apply indicator
            root.put("directApply", job.getExternalApplyUrl() == null || job.getExternalApplyUrl().isBlank());

            // Identifier
            ObjectNode identifierNode = root.putObject("identifier");
            identifierNode.put("@type", "PropertyValue");
            identifierNode.put("name", "HirrApp");
            identifierNode.put("value", String.valueOf(job.getId()));

            String serialized = objectMapper.writeValueAsString(root);
            // Critical security escaping: prevent hostile script tags in JSON-LD payload
            return serialized
                    .replace("</script>", "<\\/script>")
                    .replace("</Script>", "<\\/script>")
                    .replace("<!--", "<\\!--");
        } catch (Exception ex) {
            log.error("Failed to generate Schema.org JobPosting JSON-LD for job id {}: {}", job.getId(), ex.getMessage());
            return null;
        }
    }

    private String mapSchemaEmploymentType(String raw) {
        if (raw == null || raw.isBlank()) return "FULL_TIME";
        String lower = raw.trim().toLowerCase();
        if (lower.contains("part")) return "PART_TIME";
        if (lower.contains("contract")) return "CONTRACTOR";
        if (lower.contains("intern")) return "INTERN";
        if (lower.contains("temp")) return "TEMPORARY";
        return "FULL_TIME";
    }

    @Override
    @Transactional(readOnly = true)
    public String generateJobsSitemapXml() {
        String baseUrl = getCanonicalBaseUrl();
        List<JobPosting> activeJobs = jobPostingRepository.findAll().stream()
                .filter(JobPosting::isPubliclyDiscoverable)
                .toList();

        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");

        DateTimeFormatter dateFmt = DateTimeFormatter.ISO_LOCAL_DATE;

        for (JobPosting job : activeJobs) {
            String path = jobSlugService.buildPublicJobPath(job.getId(), job.getTitle(), job.getCompany(), job.getLocation());
            String loc = baseUrl + path;

            String lastMod = (job.getUpdatedAt() != null ? job.getUpdatedAt() : (job.getPublishedAt() != null ? job.getPublishedAt() : LocalDateTime.now()))
                    .format(dateFmt);

            xml.append("  <url>\n");
            xml.append("    <loc>").append(escapeXml(loc)).append("</loc>\n");
            xml.append("    <lastmod>").append(lastMod).append("</lastmod>\n");
            xml.append("    <changefreq>daily</changefreq>\n");
            xml.append("    <priority>0.8</priority>\n");
            xml.append("  </url>\n");
        }

        xml.append("</urlset>\n");
        return xml.toString();
    }

    @Override
    public String generateRobotsTxt() {
        String baseUrl = getCanonicalBaseUrl();
        StringBuilder sb = new StringBuilder();
        sb.append("User-agent: *\n");
        sb.append("Allow: /\n");
        sb.append("Allow: /jobs/\n");
        sb.append("Allow: /api/v1/jobs/syndication/\n");
        sb.append("Disallow: /admin/\n");
        sb.append("Disallow: /app/recruiter/\n");
        sb.append("Disallow: /app/company/\n");
        sb.append("Disallow: /api/company/\n");
        sb.append("Disallow: /api/recruiter/\n");
        sb.append("Disallow: /api/super-admin/\n\n");
        sb.append("Sitemap: ").append(baseUrl).append("/sitemap.xml\n");
        sb.append("Sitemap: ").append(baseUrl).append("/sitemap-jobs.xml\n");
        return sb.toString();
    }

    private String escapeXml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
