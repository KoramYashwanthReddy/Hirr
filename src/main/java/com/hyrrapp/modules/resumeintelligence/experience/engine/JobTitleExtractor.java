package com.hyrrapp.modules.resumeintelligence.experience.engine;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic job title extractor supporting varied seniority, technical specializations,
 * and contextual pairing patterns with employer names.
 */
@Component
public class JobTitleExtractor {

    private static final Set<String> SENIORITY_PREFIXES = Set.of(
            "senior", "sr.", "sr", "junior", "jr.", "jr", "lead", "principal", "staff",
            "chief", "head of", "director", "vp", "vice president", "associate", "manager",
            "specialist", "intern", "internship", "consultant", "co-op", "trainee", "fellow",
            "coordinator", "officer", "executive", "assistant"
    );

    private static final Set<String> CORE_TITLE_TERMS = Set.of(
            "software engineer", "software developer", "developer", "engineer", "architect",
            "full stack engineer", "full stack developer", "backend engineer", "backend developer",
            "frontend engineer", "frontend developer", "mobile developer", "devops engineer",
            "cloud engineer", "cloud architect", "solutions architect", "data engineer",
            "data scientist", "data analyst", "systems engineer", "system administrator",
            "database administrator", "qa engineer", "quality assurance engineer", "test engineer",
            "product manager", "project manager", "program manager", "scrum master", "technical lead",
            "tech lead", "ui/ux designer", "ui designer", "ux designer", "web developer",
            "security engineer", "network engineer", "site reliability engineer", "sre",
            "business analyst", "analyst", "consultant", "researcher", "scientist",
            "technical support specialist", "technical support engineer", "support engineer"
    );

    private static final Pattern AT_SEPARATOR = Pattern.compile("^(.*?)\\s+(?:at|@)\\s+(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern HYPHEN_SEPARATOR = Pattern.compile("^(.*?)\\s+[-–—|]\\s+(.*)$");

    public static class JobTitleExtractionResult {
        private final String jobTitle;
        private final String companionEmployer;
        private final boolean isExtracted;

        public JobTitleExtractionResult(String jobTitle, String companionEmployer, boolean isExtracted) {
            this.jobTitle = jobTitle;
            this.companionEmployer = companionEmployer;
            this.isExtracted = isExtracted;
        }

        public String getJobTitle() { return jobTitle; }
        public String getCompanionEmployer() { return companionEmployer; }
        public boolean isExtracted() { return isExtracted; }
    }

    public Optional<JobTitleExtractionResult> extractJobTitleFromLine(String line) {
        if (line == null || line.isBlank()) return Optional.empty();
        line = line.trim();

        // 1. Check for "[Title] at [Company]" or "[Title] @ [Company]"
        Matcher atMatcher = AT_SEPARATOR.matcher(line);
        if (atMatcher.find()) {
            String left = atMatcher.group(1).trim();
            String right = atMatcher.group(2).trim();
            if (isLikelyJobTitle(left)) {
                return Optional.of(new JobTitleExtractionResult(left, right, true));
            }
        }

        // 2. Check for "[Title] - [Company]" or "[Company] - [Title]"
        Matcher hyphenMatcher = HYPHEN_SEPARATOR.matcher(line);
        if (hyphenMatcher.find()) {
            String p1 = hyphenMatcher.group(1).trim();
            String p2 = hyphenMatcher.group(2).trim();

            if (isLikelyJobTitle(p1)) {
                return Optional.of(new JobTitleExtractionResult(p1, p2, true));
            } else if (isLikelyJobTitle(p2)) {
                return Optional.of(new JobTitleExtractionResult(p2, p1, true));
            }
        }

        // 3. Check if whole line is a job title
        if (isLikelyJobTitle(line)) {
            return Optional.of(new JobTitleExtractionResult(line, null, true));
        }

        return Optional.empty();
    }

    public boolean isLikelyJobTitle(String candidate) {
        if (candidate == null || candidate.length() < 3 || candidate.length() > 80) return false;
        String lower = candidate.toLowerCase(Locale.ROOT).trim();

        // Must not contain email, date digits (e.g. 2021), bullet points, or URLs
        if (lower.contains("@") || lower.contains(".com") || lower.contains("http") || lower.matches(".*\\b(?:19|20)\\d{2}\\b.*")) {
            return false;
        }

        // Check if starts with a known seniority prefix
        for (String prefix : SENIORITY_PREFIXES) {
            if (lower.equals(prefix) || lower.startsWith(prefix + " ")) {
                return true;
            }
        }

        // Check if contains any core title term
        for (String term : CORE_TITLE_TERMS) {
            if (lower.equals(term) || lower.contains(term)) {
                return true;
            }
        }

        // Pattern matching for typical title patterns ending with "Engineer", "Developer", "Specialist", etc.
        return lower.endsWith("engineer") || lower.endsWith("developer") || lower.endsWith("architect")
                || lower.endsWith("manager") || lower.endsWith("lead") || lower.endsWith("consultant")
                || lower.endsWith("analyst") || lower.endsWith("director") || lower.endsWith("specialist")
                || lower.endsWith("administrator") || lower.endsWith("officer") || lower.endsWith("intern");
    }
}

