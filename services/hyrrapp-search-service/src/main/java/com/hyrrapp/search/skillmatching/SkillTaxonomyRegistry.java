package com.hyrrapp.search.skillmatching;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Server-governed canonical Skill Taxonomy and Synonym Registry (Module 66).
 * <p>
 * Provides deterministic skill normalization, canonical mapping, synonym resolution,
 * and explicit negative matching rules to prevent false positives (e.g. Java != JavaScript).
 */
@Slf4j
@Component
public class SkillTaxonomyRegistry {

    private final Map<String, SkillSynonymEntryDto> canonicalRegistry = new LinkedHashMap<>();
    private final Map<String, String> lookupIndex = new HashMap<>();
    private final Map<String, Set<String>> negativeMatchRules = new HashMap<>();

    public SkillTaxonomyRegistry() {
        initTaxonomy();
    }

    private void initTaxonomy() {
        // 1. Programming Languages
        registerEntry("Java", "Programming Languages",
                List.of("java", "core java", "java se", "java ee", "java programming", "jdk"),
                List.of("javascript", "js"));

        registerEntry("JavaScript", "Programming Languages",
                List.of("javascript", "js", "ecmascript", "es6", "vanilla js"),
                List.of("java"));

        registerEntry("TypeScript", "Programming Languages",
                List.of("typescript", "ts"),
                List.of("javascript", "typeorm"));

        registerEntry("Python", "Programming Languages",
                List.of("python", "python 3", "py", "python3"),
                List.of("php", "perl"));

        registerEntry("C++", "Programming Languages",
                List.of("c++", "cpp", "c plus plus"),
                List.of("c#", "c"));

        registerEntry("C#", "Programming Languages",
                List.of("c#", "c-sharp", "csharp"),
                List.of("c++", "c"));

        registerEntry("Go", "Programming Languages",
                List.of("go", "golang"),
                Collections.emptyList());

        registerEntry("Kotlin", "Programming Languages",
                List.of("kotlin"),
                List.of("java"));

        // 2. Frameworks & Backend
        registerEntry("Spring Boot", "Backend Frameworks",
                List.of("spring boot", "springboot", "spring boot development", "spring-boot", "spring framework 6"),
                List.of("spring batch", "spring cloud"));

        registerEntry("Spring Framework", "Backend Frameworks",
                List.of("spring framework", "spring", "spring core"),
                List.of("spring boot"));

        registerEntry("Node.js", "Backend Frameworks",
                List.of("node.js", "nodejs", "node js", "node"),
                Collections.emptyList());

        registerEntry("Django", "Backend Frameworks",
                List.of("django", "django rest framework", "drf"),
                Collections.emptyList());

        registerEntry("FastAPI", "Backend Frameworks",
                List.of("fastapi", "fast api"),
                Collections.emptyList());

        // 3. Frontend Frameworks
        registerEntry("React", "Frontend Technologies",
                List.of("react", "react.js", "reactjs", "react js"),
                List.of("react native", "angular", "vue.js"));

        registerEntry("Angular", "Frontend Technologies",
                List.of("angular", "angularjs", "angular 2+", "angular framework"),
                List.of("react", "vue.js"));

        registerEntry("Vue.js", "Frontend Technologies",
                List.of("vue.js", "vuejs", "vue js", "vue"),
                List.of("react", "angular"));

        registerEntry("HTML5", "Frontend Technologies",
                List.of("html", "html5", "xhtml"),
                List.of("css3", "css"));

        registerEntry("CSS3", "Frontend Technologies",
                List.of("css", "css3", "cascading style sheets"),
                List.of("html5", "html"));

        // 4. Databases & Storage
        registerEntry("PostgreSQL", "Databases & Storage",
                List.of("postgresql", "postgres", "postgre sql", "psql", "pg"),
                List.of("mysql", "sqlite", "oracle"));

        registerEntry("MySQL", "Databases & Storage",
                List.of("mysql", "my sql"),
                List.of("postgresql", "microsoft sql server"));

        registerEntry("MongoDB", "Databases & Storage",
                List.of("mongodb", "mongo db", "mongo"),
                List.of("redis", "couchbase"));

        registerEntry("Redis", "Databases & Storage",
                List.of("redis", "redis cache", "redis-cache"),
                List.of("memcached", "mongodb"));

        registerEntry("SQL", "Databases & Storage",
                List.of("sql", "structured query language", "rdbms"),
                List.of("nosql"));

        // 5. Cloud & DevOps
        registerEntry("AWS", "Cloud Platforms",
                List.of("aws", "amazon web services", "amazon aws"),
                List.of("google cloud", "microsoft azure"));

        registerEntry("Google Cloud", "Cloud Platforms",
                List.of("gcp", "google cloud", "google cloud platform"),
                List.of("aws", "microsoft azure"));

        registerEntry("Microsoft Azure", "Cloud Platforms",
                List.of("azure", "microsoft azure", "ms azure"),
                List.of("aws", "google cloud"));

        registerEntry("Docker", "DevOps & Containers",
                List.of("docker", "docker container", "docker containers", "containerization"),
                List.of("kubernetes", "podman"));

        registerEntry("Kubernetes", "DevOps & Containers",
                List.of("kubernetes", "k8s", "k8", "kube"),
                List.of("docker", "swarm"));

        registerEntry("Apache Kafka", "Messaging & Streaming",
                List.of("kafka", "apache kafka", "event streaming"),
                List.of("rabbitmq", "activemq"));

        registerEntry("CI/CD", "DevOps & Containers",
                List.of("ci/cd", "cicd", "continuous integration", "continuous deployment"),
                Collections.emptyList());

        // 6. Architecture & Protocols
        registerEntry("REST API", "Architecture & Protocols",
                List.of("rest", "rest api", "restful api", "restful apis", "rest apis", "restful web services"),
                List.of("graphql", "grpc", "soap"));

        registerEntry("GraphQL", "Architecture & Protocols",
                List.of("graphql", "graph ql"),
                List.of("rest api", "grpc"));

        registerEntry("Microservices", "Architecture & Protocols",
                List.of("microservices", "microservice", "microservices architecture"),
                List.of("monolith"));
    }

    private void registerEntry(
            String canonicalName,
            String category,
            List<String> synonyms,
            List<String> negativeMatches
    ) {
        SkillSynonymEntryDto entry = SkillSynonymEntryDto.builder()
                .canonicalName(canonicalName)
                .category(category)
                .synonyms(new ArrayList<>(synonyms))
                .negativeMatches(new ArrayList<>(negativeMatches))
                .build();

        canonicalRegistry.put(canonicalName.toLowerCase(Locale.ROOT), entry);

        // Map canonical name to itself
        lookupIndex.put(normalizeString(canonicalName), canonicalName);

        // Map all synonyms to canonical name
        for (String syn : synonyms) {
            lookupIndex.put(normalizeString(syn), canonicalName);
        }

        // Register negative match rules bidirectionally
        Set<String> negs = negativeMatchRules.computeIfAbsent(normalizeString(canonicalName), k -> new HashSet<>());
        for (String neg : negativeMatches) {
            String normNeg = normalizeString(neg);
            negs.add(normNeg);
            negativeMatchRules.computeIfAbsent(normNeg, k -> new HashSet<>()).add(normalizeString(canonicalName));
        }
    }

    /**
     * Deterministically normalizes a raw skill string for indexing and lookup.
     * Trims whitespace, lowercases, and simplifies common punctuation variants while preserving critical tech symbols.
     */
    public String normalizeString(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String cleaned = raw.trim().toLowerCase(Locale.ROOT);

        // Preserve special symbols like c++, c#, .net, ci/cd, node.js
        if (cleaned.equals("c++") || cleaned.equals("c#") || cleaned.equals(".net") ||
            cleaned.equals("ci/cd") || cleaned.equals("node.js") || cleaned.equals("vue.js")) {
            return cleaned;
        }

        // Normalize dots, dashes, underscores, and extra spaces
        cleaned = cleaned.replaceAll("[._\\-]+", " ");
        cleaned = cleaned.replaceAll("\\s+", " ").trim();

        return cleaned;
    }

    /**
     * Resolves the canonical display name for an input skill string.
     */
    public Optional<String> resolveCanonical(String rawSkill) {
        if (rawSkill == null || rawSkill.isBlank()) {
            return Optional.empty();
        }
        String norm = normalizeString(rawSkill);
        String found = lookupIndex.get(norm);
        if (found != null) {
            return Optional.of(found);
        }
        return Optional.empty();
    }

    /**
     * Checks whether two skills are strictly prevented from matching by negative match rules.
     */
    public boolean isNegativeMatch(String skillA, String skillB) {
        if (skillA == null || skillB == null) return false;

        String normA = normalizeString(skillA);
        String normB = normalizeString(skillB);

        // Resolve canonical representations if available
        String canonA = lookupIndex.getOrDefault(normA, normA);
        String canonB = lookupIndex.getOrDefault(normB, normB);

        String normCanonA = normalizeString(canonA);
        String normCanonB = normalizeString(canonB);

        if (negativeMatchRules.containsKey(normA) && negativeMatchRules.get(normA).contains(normB)) {
            return true;
        }
        if (negativeMatchRules.containsKey(normCanonA) && negativeMatchRules.get(normCanonA).contains(normCanonB)) {
            return true;
        }
        return false;
    }

    /**
     * Returns the full list of canonical skill synonym entries for transparency.
     */
    public List<SkillSynonymEntryDto> getAllEntries() {
        return new ArrayList<>(canonicalRegistry.values());
    }
}
