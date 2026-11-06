package com.hyrrapp.modules.resumeintelligence.contact.engine;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldStatus;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldType;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic URL extractor for LinkedIn, GitHub, portfolios, and personal websites.
 * ZERO external network calls (strictly avoids SSRF vulnerabilities).
 */
@Component
public class ProfessionalUrlExtractor {

    // Matches standard URLs or domain-relative links
    private static final Pattern URL_PATTERN = Pattern.compile(
            "\\b(?:https?://)?(?:www\\.)?([a-zA-Z0-9-]+\\.[a-zA-Z0-9.-]+(?:/[a-zA-Z0-9._~:/?#\\[\\]@!$&'()*+,;=-]*)?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[.,;:)>]+$");

    public static class UrlExtractionResult {
        private final String linkedinUrl;
        private final String githubUrl;
        private final String portfolioUrl;
        private final String websiteUrl;
        private final List<String> additionalLinks;
        private final List<ExtractedContactField> evidence;

        public UrlExtractionResult(String linkedinUrl, String githubUrl, String portfolioUrl,
                                   String websiteUrl, List<String> additionalLinks, List<ExtractedContactField> evidence) {
            this.linkedinUrl = linkedinUrl;
            this.githubUrl = githubUrl;
            this.portfolioUrl = portfolioUrl;
            this.websiteUrl = websiteUrl;
            this.additionalLinks = additionalLinks != null ? additionalLinks : new ArrayList<>();
            this.evidence = evidence != null ? evidence : new ArrayList<>();
        }

        public String getLinkedinUrl() { return linkedinUrl; }
        public String getGithubUrl() { return githubUrl; }
        public String getPortfolioUrl() { return portfolioUrl; }
        public String getWebsiteUrl() { return websiteUrl; }
        public List<String> getAdditionalLinks() { return additionalLinks; }
        public List<ExtractedContactField> getEvidence() { return evidence; }
    }

    public UrlExtractionResult extractUrls(String text, String sourceSection, int lineOffset) {
        if (text == null || text.isBlank()) {
            return new UrlExtractionResult(null, null, null, null, Collections.emptyList(), Collections.emptyList());
        }

        List<ExtractedContactField> evidence = new ArrayList<>();
        String linkedin = null;
        String github = null;
        String portfolio = null;
        String website = null;
        List<String> additional = new ArrayList<>();
        Set<String> seenNormalized = new HashSet<>();

        String[] lines = text.split("\r?\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int currentLineNumber = lineOffset + i + 1;

            Matcher matcher = URL_PATTERN.matcher(line);
            while (matcher.find()) {
                String raw = matcher.group();
                String cleaned = TRAILING_PUNCTUATION.matcher(raw).replaceAll("").trim();

                // Skip email addresses captured erroneously by domain regex
                if (cleaned.contains("@") || line.contains("@" + cleaned)) {
                    continue;
                }
                if (matcher.end() < line.length() && line.charAt(matcher.end()) == '@') {
                    continue;
                }
                if (matcher.start() > 0 && line.charAt(matcher.start() - 1) == '@') {
                    continue;
                }

                String normalizedUrl = ensureHttpsScheme(cleaned);
                String lower = normalizedUrl.toLowerCase(Locale.ROOT);

                // Skip obvious non-URL strings or common false positives
                if (lower.contains("schemas.openxmlformats.org") || lower.contains("w3.org") || lower.endsWith(".png") || lower.endsWith(".jpg")) {
                    continue;
                }

                if (!seenNormalized.add(lower)) {
                    continue;
                }

                if (lower.contains("linkedin.com/")) {
                    if (linkedin == null) {
                        linkedin = normalizedUrl;
                        evidence.add(buildEvidence(ContactFieldType.LINKEDIN, raw, normalizedUrl, sourceSection,
                                currentLineNumber, "LINKEDIN_DOMAIN_MATCH", "Matched LinkedIn profile URL"));
                    } else {
                        additional.add(normalizedUrl);
                    }
                } else if (lower.contains("github.com/")) {
                    if (github == null) {
                        github = normalizedUrl;
                        evidence.add(buildEvidence(ContactFieldType.GITHUB, raw, normalizedUrl, sourceSection,
                                currentLineNumber, "GITHUB_DOMAIN_MATCH", "Matched GitHub profile URL"));
                    } else {
                        additional.add(normalizedUrl);
                    }
                } else if (lower.contains("behance.net/") || lower.contains("dribbble.com/") || lower.contains("artstation.com/") || lower.contains("portfolio")) {
                    if (portfolio == null) {
                        portfolio = normalizedUrl;
                        evidence.add(buildEvidence(ContactFieldType.PORTFOLIO, raw, normalizedUrl, sourceSection,
                                currentLineNumber, "PORTFOLIO_DOMAIN_MATCH", "Matched portfolio showcase link"));
                    } else {
                        additional.add(normalizedUrl);
                    }
                } else if (website == null) {
                    website = normalizedUrl;
                    evidence.add(buildEvidence(ContactFieldType.WEBSITE, raw, normalizedUrl, sourceSection,
                            currentLineNumber, "PERSONAL_WEBSITE_MATCH", "Matched personal website link"));
                } else {
                    additional.add(normalizedUrl);
                    evidence.add(buildEvidence(ContactFieldType.OTHER_LINK, raw, normalizedUrl, sourceSection,
                            currentLineNumber, "GENERIC_URL_MATCH", "Extracted professional web link"));
                }
            }
        }

        return new UrlExtractionResult(linkedin, github, portfolio, website, additional, evidence);
    }

    private String ensureHttpsScheme(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return "https://" + url;
        }
        return url;
    }

    private ExtractedContactField buildEvidence(ContactFieldType type, String raw, String normalized,
                                                String section, int line, String ruleId, String reason) {
        return ExtractedContactField.builder()
                .fieldType(type)
                .rawValue(raw)
                .normalizedValue(normalized)
                .status(ContactFieldStatus.EXTRACTED)
                .sourceSection(section)
                .startLine(line)
                .endLine(line)
                .ruleId(ruleId)
                .confidenceReason(reason)
                .isAmbiguous(false)
                .requiresConfirmation(false)
                .build();
    }
}
