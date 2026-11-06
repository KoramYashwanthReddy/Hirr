package com.hyrrapp.modules.resumeintelligence.experience.engine;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Deterministic employer organization name extractor using corporate markers,
 * contextual proximity, and lexical exclusions.
 */
@Component
public class EmployerExtractor {

    private static final Set<String> CORPORATE_SUFFIXES = Set.of(
            "inc", "inc.", "llc", "ltd", "ltd.", "corp", "corp.", "corporation",
            "company", "co.", "co", "gmbh", "pvt", "pvt.", "private limited",
            "technologies", "technology", "tech", "systems", "solutions",
            "labs", "laboratories", "group", "holdings", "enterprises",
            "consulting", "services", "global", "media", "health", "pharma"
    );

    private static final Set<String> DISQUALIFIED_TERMS = Set.of(
            "experience", "work experience", "professional experience",
            "employment", "education", "skills", "projects", "certifications",
            "bachelor", "master", "phd", "university", "college", "institute"
    );

    private final JobTitleExtractor jobTitleExtractor;

    public EmployerExtractor(JobTitleExtractor jobTitleExtractor) {
        this.jobTitleExtractor = jobTitleExtractor;
    }

    public Optional<String> extractEmployerFromLine(String line) {
        if (line == null || line.isBlank()) return Optional.empty();
        line = line.trim();

        // Disqualify if contains email, URL, or date ranges
        String lower = line.toLowerCase(Locale.ROOT);
        if (lower.contains("@") || lower.contains("http") || lower.contains(".com/")
                || lower.matches(".*\\b(?:19|20)\\d{2}\\s*[-–—]\\s*(?:(?:19|20)\\d{2}|present)\\b.*")) {
            return Optional.empty();
        }

        // Clean out pipe, comma, or location suffixes if present (e.g. "Google LLC | Mountain View, CA")
        String candidate = line;
        if (line.contains("|")) {
            candidate = line.split("\\|")[0].trim();
        } else if (line.contains("•")) {
            candidate = line.split("•")[0].trim();
        }

        if (isValidEmployerCandidate(candidate)) {
            return Optional.of(candidate);
        }

        return Optional.empty();
    }

    public boolean isValidEmployerCandidate(String candidate) {
        if (candidate == null || candidate.length() < 2 || candidate.length() > 100) return false;
        String lower = candidate.toLowerCase(Locale.ROOT).trim();

        for (String dis : DISQUALIFIED_TERMS) {
            if (lower.equals(dis) || lower.startsWith(dis + " ") || lower.endsWith(" " + dis)) {
                return false;
            }
        }

        // If it looks purely like a job title without any company indicators, it's not an employer
        if (jobTitleExtractor != null && jobTitleExtractor.isLikelyJobTitle(candidate) && !hasCorporateSuffix(lower)) {
            return false;
        }

        // Must start with a letter or digit
        return Character.isLetterOrDigit(candidate.charAt(0));
    }

    public boolean hasCorporateSuffix(String lower) {
        String[] words = lower.split("\\s+");
        if (words.length == 0) return false;
        String lastWord = words[words.length - 1].replaceAll("[.,]", "");
        return CORPORATE_SUFFIXES.contains(lastWord);
    }
}

