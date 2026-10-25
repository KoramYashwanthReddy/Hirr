package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.enums.SkillCategory;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Map;

@Service
public class CandidateSkillNormalizationService {

    private static final Map<String, String> CANONICAL_MAPPINGS = Map.ofEntries(
            Map.entry("k8s", "Kubernetes"),
            Map.entry("kubernetes", "Kubernetes"),
            Map.entry("docker", "Docker"),
            Map.entry("kafka", "Apache Kafka"),
            Map.entry("apache kafka", "Apache Kafka"),
            Map.entry("aws", "AWS"),
            Map.entry("amazon web services", "AWS"),
            Map.entry("gcp", "Google Cloud"),
            Map.entry("google cloud platform", "Google Cloud"),
            Map.entry("azure", "Microsoft Azure"),
            Map.entry("react", "React"),
            Map.entry("reactjs", "React"),
            Map.entry("react.js", "React"),
            Map.entry("vue", "Vue.js"),
            Map.entry("vuejs", "Vue.js"),
            Map.entry("angular", "Angular"),
            Map.entry("angularjs", "Angular"),
            Map.entry("ts", "TypeScript"),
            Map.entry("typescript", "TypeScript"),
            Map.entry("js", "JavaScript"),
            Map.entry("javascript", "JavaScript"),
            Map.entry("py", "Python"),
            Map.entry("python", "Python"),
            Map.entry("java", "Java"),
            Map.entry("spring", "Spring Boot"),
            Map.entry("spring boot", "Spring Boot"),
            Map.entry("springboot", "Spring Boot"),
            Map.entry("postgres", "PostgreSQL"),
            Map.entry("postgresql", "PostgreSQL"),
            Map.entry("sql", "SQL"),
            Map.entry("nosql", "NoSQL"),
            Map.entry("mongodb", "MongoDB"),
            Map.entry("redis", "Redis"),
            Map.entry("git", "Git"),
            Map.entry("github", "GitHub"),
            Map.entry("ci/cd", "CI/CD"),
            Map.entry("cicd", "CI/CD"),
            Map.entry("rest", "REST APIs"),
            Map.entry("rest api", "REST APIs"),
            Map.entry("rest apis", "REST APIs"),
            Map.entry("graphql", "GraphQL"),
            Map.entry("microservices", "Microservices Architecture"),
            Map.entry("distributed systems", "Distributed Systems")
    );

    public String normalize(String rawSkill) {
        if (rawSkill == null || rawSkill.isBlank()) {
            return "";
        }
        String cleaned = rawSkill.trim().toLowerCase(Locale.ROOT);
        // Replace punctuation variations like hyphens or slashes for key matching
        String lookupKey = cleaned.replaceAll("[._\\-]+", " ").trim();
        if (CANONICAL_MAPPINGS.containsKey(lookupKey)) {
            return CANONICAL_MAPPINGS.get(lookupKey).toLowerCase(Locale.ROOT);
        }
        if (CANONICAL_MAPPINGS.containsKey(cleaned)) {
            return CANONICAL_MAPPINGS.get(cleaned).toLowerCase(Locale.ROOT);
        }
        return cleaned;
    }

    public String toCanonicalDisplayName(String rawSkill) {
        if (rawSkill == null || rawSkill.isBlank()) {
            return "";
        }
        String cleaned = rawSkill.trim().toLowerCase(Locale.ROOT);
        String lookupKey = cleaned.replaceAll("[._\\-]+", " ").trim();
        if (CANONICAL_MAPPINGS.containsKey(lookupKey)) {
            return CANONICAL_MAPPINGS.get(lookupKey);
        }
        if (CANONICAL_MAPPINGS.containsKey(cleaned)) {
            return CANONICAL_MAPPINGS.get(cleaned);
        }
        // Capitalize words
        String[] words = rawSkill.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!w.isEmpty()) {
                if (sb.length() > 0) sb.append(" ");
                sb.append(Character.toUpperCase(w.charAt(0)));
                if (w.length() > 1) sb.append(w.substring(1));
            }
        }
        return sb.toString();
    }

    public SkillCategory inferCategory(String rawSkill) {
        String norm = normalize(rawSkill);
        if (norm.contains("cloud") || norm.contains("aws") || norm.contains("azure") || norm.contains("gcp")
                || norm.contains("docker") || norm.contains("kubernetes") || norm.contains("ci/cd") || norm.contains("terraform")) {
            return SkillCategory.CLOUD_DEVOPS;
        }
        if (norm.contains("sql") || norm.contains("postgres") || norm.contains("mongo") || norm.contains("redis")
                || norm.contains("database") || norm.contains("nosql")) {
            return SkillCategory.DATABASE;
        }
        if (norm.contains("spring") || norm.contains("react") || norm.contains("angular") || norm.contains("vue")
                || norm.contains("django") || norm.contains("flask") || norm.contains("express")) {
            return SkillCategory.FRAMEWORK;
        }
        if (norm.contains("architecture") || norm.contains("microservices") || norm.contains("distributed")) {
            return SkillCategory.ARCHITECTURE;
        }
        if (norm.contains("agile") || norm.contains("scrum") || norm.contains("kanban")) {
            return SkillCategory.METHODOLOGY;
        }
        if (norm.contains("communication") || norm.contains("leadership") || norm.contains("mentoring")) {
            return SkillCategory.SOFT_SKILL;
        }
        return SkillCategory.TECHNICAL;
    }
}
