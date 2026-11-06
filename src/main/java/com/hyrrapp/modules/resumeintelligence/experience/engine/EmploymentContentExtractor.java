package com.hyrrapp.modules.resumeintelligence.experience.engine;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Deterministically disaggregates employment descriptions into bullet points,
 * responsibilities, and key achievements based on quantifiable metrics and action markers.
 */
@Component
public class EmploymentContentExtractor {

    // Matches bullet points at start of line: •, -, *, ▪, ▫, –, —, or numbered lists 1., 2.
    private static final Pattern BULLET_PATTERN = Pattern.compile("^[•\\-*▪▫–—\\s]*\\s*|^\\d+\\.\\s*");

    // Achievement markers: quantifiable numbers, percentages, currency, or high-impact accomplishment verbs
    private static final Pattern ACHIEVEMENT_METRIC_PATTERN = Pattern.compile(
            "(?:\\b\\d+%(?:\\s*[-–]\\s*\\d+%)?|\\$\\d+(?:[.,]\\d+)?\\s*[KMBkmb]?|\\b\\d+x\\b|\\breduced\\b.*?\\bby\\b|\\bincreased\\b.*?\\bby\\b|\\bimproved\\b.*?\\bby\\b|\\bscaled\\s+to\\b|\\bsaved\\s*\\$|\\bawarded\\b|\\brecognized\\b)",
            Pattern.CASE_INSENSITIVE
    );

    public static class ContentExtractionResult {
        private final String description;
        private final List<String> responsibilities;
        private final List<String> achievements;

        public ContentExtractionResult(String description, List<String> responsibilities, List<String> achievements) {
            this.description = description;
            this.responsibilities = responsibilities != null ? responsibilities : new ArrayList<>();
            this.achievements = achievements != null ? achievements : new ArrayList<>();
        }

        public String getDescription() { return description; }
        public List<String> getResponsibilities() { return responsibilities; }
        public List<String> getAchievements() { return achievements; }
    }

    public ContentExtractionResult extractContent(List<String> bodyLines) {
        if (bodyLines == null || bodyLines.isEmpty()) {
            return new ContentExtractionResult(null, Collections.emptyList(), Collections.emptyList());
        }

        List<String> rawBullets = new ArrayList<>();
        StringBuilder overview = new StringBuilder();

        for (String line : bodyLines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            // Check if line begins with a bullet marker
            if (isBulletLine(trimmed)) {
                String cleanBullet = BULLET_PATTERN.matcher(trimmed).replaceFirst("").trim();
                if (!cleanBullet.isEmpty()) {
                    rawBullets.add(cleanBullet);
                }
            } else if (rawBullets.isEmpty() && overview.length() < 300) {
                // Narrative overview paragraph prior to bullet list
                if (overview.length() > 0) overview.append(" ");
                overview.append(trimmed);
            } else if (!rawBullets.isEmpty()) {
                // Continuation of previous bullet point (wrapped line)
                int lastIdx = rawBullets.size() - 1;
                String updated = rawBullets.get(lastIdx) + " " + trimmed;
                rawBullets.set(lastIdx, updated);
            } else {
                rawBullets.add(trimmed);
            }
        }

        List<String> responsibilities = new ArrayList<>();
        List<String> achievements = new ArrayList<>();

        for (String bullet : rawBullets) {
            if (isAchievement(bullet)) {
                achievements.add(bullet);
            } else {
                responsibilities.add(bullet);
            }
        }

        String desc = overview.length() > 0 ? overview.toString() : null;
        return new ContentExtractionResult(desc, responsibilities, achievements);
    }

    private boolean isBulletLine(String line) {
        return line.startsWith("•") || line.startsWith("-") || line.startsWith("*")
                || line.startsWith("▪") || line.startsWith("▫") || line.startsWith("–")
                || line.matches("^\\d+\\.\\s+.*");
    }

    private boolean isAchievement(String bullet) {
        return ACHIEVEMENT_METRIC_PATTERN.matcher(bullet).find();
    }
}

