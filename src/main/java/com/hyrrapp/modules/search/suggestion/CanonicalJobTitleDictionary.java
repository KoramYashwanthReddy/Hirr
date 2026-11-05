package com.hyrrapp.modules.search.suggestion;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Standardized job titles dictionary with seniority distinction (HUSP Module 76).
 */
@Component
public class CanonicalJobTitleDictionary {

    public record CanonicalJobTitle(
            String id,
            String title,
            String seniority, // "ENTRY", "MID", "SENIOR", "LEAD", "STAFF", "PRINCIPAL", "MANAGEMENT"
            String function,  // "SOFTWARE_ENGINEERING", "DATA", "DEVOPS", "QA", "PRODUCT", "DESIGN"
            List<String> variations
    ) {}

    private final List<CanonicalJobTitle> titles = new ArrayList<>();
    private final Map<String, CanonicalJobTitle> titleMap = new LinkedHashMap<>();

    public CanonicalJobTitleDictionary() {
        initDictionary();
    }

    private void addTitle(String title, String seniority, String function, List<String> variations) {
        String id = "title_" + title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_");
        CanonicalJobTitle item = new CanonicalJobTitle(id, title, seniority, function, variations);
        titles.add(item);
        titleMap.put(title.toLowerCase(Locale.ROOT), item);
        for (String v : variations) {
            titleMap.put(v.toLowerCase(Locale.ROOT), item);
        }
    }

    private void initDictionary() {
        // Software Engineering - Generic
        addTitle("Software Engineer", "MID", "SOFTWARE_ENGINEERING", List.of("Software Developer", "Software Programmer", "SWE"));
        addTitle("Senior Software Engineer", "SENIOR", "SOFTWARE_ENGINEERING", List.of("Sr. Software Engineer", "Senior SWE", "Senior Developer"));
        addTitle("Staff Software Engineer", "STAFF", "SOFTWARE_ENGINEERING", List.of("Staff Engineer", "Staff SWE"));
        addTitle("Principal Software Engineer", "PRINCIPAL", "SOFTWARE_ENGINEERING", List.of("Principal Engineer"));
        addTitle("Junior Software Engineer", "ENTRY", "SOFTWARE_ENGINEERING", List.of("Associate Software Engineer", "Entry Level Software Engineer"));

        // Backend
        addTitle("Backend Engineer", "MID", "SOFTWARE_ENGINEERING", List.of("Backend Developer", "Server-Side Developer"));
        addTitle("Senior Backend Engineer", "SENIOR", "SOFTWARE_ENGINEERING", List.of("Sr. Backend Engineer", "Senior Backend Developer"));
        addTitle("Lead Backend Engineer", "LEAD", "SOFTWARE_ENGINEERING", List.of("Lead Backend Developer", "Backend Tech Lead"));
        addTitle("Java Developer", "MID", "SOFTWARE_ENGINEERING", List.of("Java Engineer", "Java Software Developer"));
        addTitle("Senior Java Developer", "SENIOR", "SOFTWARE_ENGINEERING", List.of("Sr. Java Developer", "Senior Java Engineer"));
        addTitle("Python Developer", "MID", "SOFTWARE_ENGINEERING", List.of("Python Engineer", "Python Software Engineer"));
        addTitle("Senior Python Developer", "SENIOR", "SOFTWARE_ENGINEERING", List.of("Sr. Python Developer", "Senior Python Engineer"));
        addTitle("Go Developer", "MID", "SOFTWARE_ENGINEERING", List.of("Golang Developer", "Go Engineer"));

        // Frontend & Full Stack
        addTitle("Frontend Engineer", "MID", "SOFTWARE_ENGINEERING", List.of("Frontend Developer", "UI Developer", "Client-Side Engineer"));
        addTitle("Senior Frontend Engineer", "SENIOR", "SOFTWARE_ENGINEERING", List.of("Sr. Frontend Engineer", "Senior Frontend Developer"));
        addTitle("Full Stack Developer", "MID", "SOFTWARE_ENGINEERING", List.of("Full Stack Engineer", "Fullstack Developer"));
        addTitle("Senior Full Stack Developer", "SENIOR", "SOFTWARE_ENGINEERING", List.of("Sr. Full Stack Developer", "Senior Full Stack Engineer"));
        addTitle("React Developer", "MID", "SOFTWARE_ENGINEERING", List.of("React Engineer", "React.js Developer"));
        addTitle("Angular Developer", "MID", "SOFTWARE_ENGINEERING", List.of("Angular Engineer"));

        // DevOps & Cloud
        addTitle("DevOps Engineer", "MID", "DEVOPS", List.of("Site Reliability Engineer", "SRE", "Cloud DevOps Engineer"));
        addTitle("Senior DevOps Engineer", "SENIOR", "DEVOPS", List.of("Sr. DevOps Engineer", "Senior SRE"));
        addTitle("Cloud Architect", "PRINCIPAL", "DEVOPS", List.of("AWS Cloud Architect", "Azure Cloud Architect", "Solutions Architect"));

        // Data & AI
        addTitle("Data Engineer", "MID", "DATA", List.of("Big Data Engineer", "Data Pipeline Engineer"));
        addTitle("Senior Data Engineer", "SENIOR", "DATA", List.of("Sr. Data Engineer", "Lead Data Engineer"));
        addTitle("Data Scientist", "MID", "DATA", List.of("Applied Scientist"));
        addTitle("Senior Data Scientist", "SENIOR", "DATA", List.of("Sr. Data Scientist", "Lead Data Scientist"));
        addTitle("Machine Learning Engineer", "MID", "DATA", List.of("ML Engineer", "AI/ML Engineer"));

        // QA & Testing
        addTitle("QA Engineer", "MID", "QA", List.of("Quality Assurance Engineer", "Software Test Engineer"));
        addTitle("Automation Test Engineer", "MID", "QA", List.of("SDET", "Software Development Engineer in Test", "QA Automation Engineer"));
        addTitle("Senior QA Automation Engineer", "SENIOR", "QA", List.of("Sr. SDET", "Senior Automation Test Engineer"));

        // Management & Leadership
        addTitle("Technical Lead", "LEAD", "SOFTWARE_ENGINEERING", List.of("Tech Lead", "Team Lead - Engineering"));
        addTitle("Engineering Manager", "MANAGEMENT", "SOFTWARE_ENGINEERING", List.of("Software Engineering Manager", "EM"));
        addTitle("Product Manager", "MID", "PRODUCT", List.of("PM", "Technical Product Manager", "TPM"));
        addTitle("Senior Product Manager", "SENIOR", "PRODUCT", List.of("Sr. Product Manager", "Group Product Manager"));
        addTitle("UI/UX Designer", "MID", "DESIGN", List.of("Product Designer", "User Experience Designer"));
    }

    public List<CanonicalJobTitle> getAllTitles() {
        return Collections.unmodifiableList(titles);
    }

    public List<CanonicalJobTitle> findMatches(String prefix, int limit) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return titles.stream().limit(limit).toList();
        }
        String clean = prefix.trim().toLowerCase(Locale.ROOT);
        Map<String, CanonicalJobTitle> results = new LinkedHashMap<>();

        // Exact match
        CanonicalJobTitle exact = titleMap.get(clean);
        if (exact != null) {
            results.put(exact.title(), exact);
        }

        // Prefix match on canonical title
        for (CanonicalJobTitle item : titles) {
            if (item.title().toLowerCase(Locale.ROOT).startsWith(clean) && !results.containsKey(item.title())) {
                results.put(item.title(), item);
                if (results.size() >= limit) break;
            }
        }

        // Prefix match on variations
        if (results.size() < limit) {
            for (CanonicalJobTitle item : titles) {
                for (String v : item.variations()) {
                    if (v.toLowerCase(Locale.ROOT).startsWith(clean) && !results.containsKey(item.title())) {
                        results.put(item.title(), item);
                        break;
                    }
                }
                if (results.size() >= limit) break;
            }
        }

        // Substring match
        if (results.size() < limit && clean.length() >= 3) {
            for (CanonicalJobTitle item : titles) {
                if (item.title().toLowerCase(Locale.ROOT).contains(clean) && !results.containsKey(item.title())) {
                    results.put(item.title(), item);
                    if (results.size() >= limit) break;
                }
            }
        }

        return new ArrayList<>(results.values());
    }

    public Optional<CanonicalJobTitle> findByTitle(String text) {
        if (text == null) return Optional.empty();
        return Optional.ofNullable(titleMap.get(text.trim().toLowerCase(Locale.ROOT)));
    }
}

