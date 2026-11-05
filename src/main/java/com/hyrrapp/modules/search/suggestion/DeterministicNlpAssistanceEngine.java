package com.hyrrapp.modules.search.suggestion;

import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.NlpAssistanceRequest;
import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.NlpAssistanceResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic Natural Language Search Assistance Engine (HUSP Module 76 & Module 62).
 * Recognizes recruitment NL queries and converts them to structured search previews.
 */
@Component
@RequiredArgsConstructor
public class DeterministicNlpAssistanceEngine {

    private final CanonicalSkillDictionary skillDictionary;
    private final CanonicalJobTitleDictionary jobTitleDictionary;
    private final CanonicalLocationDictionary locationDictionary;

    private static final Pattern EXP_RANGE_PATTERN = Pattern.compile("(?i)(\\d+)\\s*(?:to|-|and)\\s*(\\d+)\\s*(?:\\+?\\s*)?(?:years?|yrs?)");
    private static final Pattern EXP_MIN_PLUS_PATTERN = Pattern.compile("(?i)(\\d+)\\s*\\+\\s*(?:years?|yrs?)");
    private static final Pattern EXP_MIN_PATTERN = Pattern.compile("(?i)(?:with|minimum|at least)?\\s*(\\d+)\\s*(?:years?|yrs?)\\s*(?:of)?\\s*(?:experience|exp)?");

    private static final List<String> NL_MARKERS = List.of(
            "with", "in", "years", "yrs", "experience", "exp", "looking for", "need", "hire", "hiring", "developer", "developers", "engineer", "engineers", "candidates"
    );

    public NlpAssistanceResponse evaluate(NlpAssistanceRequest request) {
        String query = request != null && request.getQuery() != null ? request.getQuery().trim() : "";
        if (query.isEmpty() || query.length() < 5) {
            return NlpAssistanceResponse.builder()
                    .rawQuery(query)
                    .isNaturalLanguage(false)
                    .confidence(0.0)
                    .build();
        }

        String lower = query.toLowerCase(Locale.ROOT);
        long markerCount = NL_MARKERS.stream().filter(m -> lower.contains(m)).count();
        boolean isNL = markerCount >= 2 || (markerCount >= 1 && (lower.contains("years") || lower.contains("yrs") || lower.contains("experience")));

        if (!isNL) {
            return NlpAssistanceResponse.builder()
                    .rawQuery(query)
                    .isNaturalLanguage(false)
                    .confidence(0.1)
                    .build();
        }

        // 1. Detect Intent
        String detectedIntent = "FIND_CANDIDATES";
        if (lower.contains("jobs") || lower.contains("job openings") || lower.contains("vacancies") || lower.contains("roles")) {
            detectedIntent = "FIND_JOBS";
        }

        // 2. Extract Experience Range
        Integer minExp = null;
        Integer maxExp = null;

        Matcher rangeMatcher = EXP_RANGE_PATTERN.matcher(query);
        if (rangeMatcher.find()) {
            minExp = Integer.parseInt(rangeMatcher.group(1));
            maxExp = Integer.parseInt(rangeMatcher.group(2));
            if (minExp > maxExp) {
                int temp = minExp;
                minExp = maxExp;
                maxExp = temp;
            }
        } else {
            Matcher plusMatcher = EXP_MIN_PLUS_PATTERN.matcher(query);
            if (plusMatcher.find()) {
                minExp = Integer.parseInt(plusMatcher.group(1));
            } else {
                Matcher minMatcher = EXP_MIN_PATTERN.matcher(query);
                if (minMatcher.find()) {
                    minExp = Integer.parseInt(minMatcher.group(1));
                }
            }
        }

        // 3. Extract Location
        String extractedLocation = null;
        for (var loc : locationDictionary.getAllLocations()) {
            if (lower.contains(loc.city().toLowerCase(Locale.ROOT))) {
                extractedLocation = loc.city();
                break;
            }
        }
        if (extractedLocation == null && lower.contains("remote")) {
            extractedLocation = "Remote";
        }

        // 4. Extract Job Title
        String extractedTitle = null;
        for (var titleItem : jobTitleDictionary.getAllTitles()) {
            if (lower.contains(titleItem.title().toLowerCase(Locale.ROOT))) {
                extractedTitle = titleItem.title();
                break;
            }
        }
        if (extractedTitle == null) {
            if (lower.contains("java developer") || lower.contains("java engineer")) {
                extractedTitle = "Java Developer";
            } else if (lower.contains("backend developer") || lower.contains("backend engineer")) {
                extractedTitle = "Backend Engineer";
            } else if (lower.contains("frontend developer") || lower.contains("frontend engineer")) {
                extractedTitle = "Frontend Engineer";
            } else if (lower.contains("full stack") || lower.contains("fullstack")) {
                extractedTitle = "Full Stack Developer";
            } else if (lower.contains("devops")) {
                extractedTitle = "DevOps Engineer";
            } else if (lower.contains("software engineer")) {
                extractedTitle = "Software Engineer";
            }
        }

        // 5. Extract Skills
        List<String> extractedSkills = new ArrayList<>();
        List<String> candidateSkillTerms = List.of(
                "Java", "Python", "React", "Angular", "Vue", "Spring Boot", "Node.js", "TypeScript",
                "AWS", "Kubernetes", "Docker", "PostgreSQL", "Kafka", "Redis", "Terraform", "Go"
        );
        for (String skillName : candidateSkillTerms) {
            if (lower.contains(skillName.toLowerCase(Locale.ROOT))) {
                extractedSkills.add(skillName);
            }
        }

        // 6. Employment type
        String employmentType = null;
        if (lower.contains("full-time") || lower.contains("full time")) {
            employmentType = "Full-Time";
        } else if (lower.contains("contract")) {
            employmentType = "Contract";
        } else if (lower.contains("part-time") || lower.contains("part time")) {
            employmentType = "Part-Time";
        }

        // Build Suggested Structured Query
        StringBuilder structured = new StringBuilder();
        if (extractedTitle != null) {
            structured.append("title:\"").append(extractedTitle).append("\"");
        }
        for (String skill : extractedSkills) {
            if (structured.length() > 0) structured.append(" AND ");
            structured.append("skill:\"").append(skill).append("\"");
        }
        if (minExp != null) {
            if (structured.length() > 0) structured.append(" AND ");
            if (maxExp != null) {
                structured.append("experience:").append(minExp).append("-").append(maxExp);
            } else {
                structured.append("experience>=").append(minExp);
            }
        }
        if (extractedLocation != null) {
            if (structured.length() > 0) structured.append(" AND ");
            structured.append("location:\"").append(extractedLocation).append("\"");
        }
        if (employmentType != null) {
            if (structured.length() > 0) structured.append(" AND ");
            structured.append("employmentType:\"").append(employmentType).append("\"");
        }

        double confidence = Math.min(0.98, 0.65 + (markerCount * 0.05) + (extractedTitle != null ? 0.1 : 0) + (!extractedSkills.isEmpty() ? 0.1 : 0));

        return NlpAssistanceResponse.builder()
                .rawQuery(query)
                .isNaturalLanguage(true)
                .detectedIntent(detectedIntent)
                .extractedTitle(extractedTitle)
                .extractedSkills(extractedSkills)
                .minExperience(minExp)
                .maxExperience(maxExp)
                .extractedLocation(extractedLocation)
                .extractedEmploymentType(employmentType)
                .suggestedStructuredQuery(structured.toString())
                .confidence(confidence)
                .build();
    }
}

