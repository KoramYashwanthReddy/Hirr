package com.hyrrapp.modules.search.suggestion;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * In-memory canonical skill taxonomy, synonym mapping, and complementary skill graph (Module 76 & Module 66).
 */
@Component
public class CanonicalSkillDictionary {

    public record CanonicalSkill(
            String id,
            String name,
            String category, // "LANGUAGE", "FRAMEWORK", "CLOUD_DEVOPS", "DATABASE", "TESTING", "ARCHITECTURE"
            List<String> synonyms,
            List<String> complementarySkills
    ) {}

    private final List<CanonicalSkill> skills = new ArrayList<>();
    private final Map<String, CanonicalSkill> skillMap = new LinkedHashMap<>();
    private final Map<String, CanonicalSkill> synonymMap = new LinkedHashMap<>();

    public CanonicalSkillDictionary() {
        initDictionary();
    }

    private void addSkill(String name, String category, List<String> synonyms, List<String> complementary) {
        String id = "skill_" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_");
        CanonicalSkill skill = new CanonicalSkill(id, name, category, synonyms, complementary);
        skills.add(skill);
        skillMap.put(name.toLowerCase(Locale.ROOT), skill);
        for (String syn : synonyms) {
            synonymMap.put(syn.toLowerCase(Locale.ROOT), skill);
        }
    }

    private void initDictionary() {
        // Languages
        addSkill("Java", "LANGUAGE", List.of("Core Java", "J2EE"), List.of("Spring Boot", "Microservices", "Hibernate", "PostgreSQL", "Docker", "Kafka"));
        addSkill("Python", "LANGUAGE", List.of("Python 3", "Py"), List.of("Django", "FastAPI", "Flask", "Pandas", "PostgreSQL", "Docker", "AWS"));
        addSkill("JavaScript", "LANGUAGE", List.of("JS", "Vanilla JS", "ECMAScript"), List.of("React", "Node.js", "TypeScript", "HTML5", "CSS3"));
        addSkill("TypeScript", "LANGUAGE", List.of("TS"), List.of("React", "Angular", "Node.js", "Next.js", "Express"));
        addSkill("Go", "LANGUAGE", List.of("Golang"), List.of("Kubernetes", "Docker", "Microservices", "gRPC", "PostgreSQL"));
        addSkill("C++", "LANGUAGE", List.of("CPP", "C Plus Plus"), List.of("Data Structures", "Algorithms", "Multithreading", "Linux"));
        addSkill("C#", "LANGUAGE", List.of("CSharp", "C Sharp"), List.of(".NET Core", "ASP.NET Core", "Azure", "SQL Server"));
        addSkill("Kotlin", "LANGUAGE", List.of("KT"), List.of("Android", "Spring Boot", "Coroutines", "Java"));
        addSkill("Swift", "LANGUAGE", List.of("SwiftUI"), List.of("iOS", "UIKit", "Xcode", "Cocoa"));
        addSkill("Rust", "LANGUAGE", List.of("Rustlang"), List.of("WebAssembly", "Systems Programming", "Concurrency"));
        addSkill("C", "LANGUAGE", List.of("ANSI C", "C Language"), List.of("C++", "Embedded Systems", "Linux", "Algorithms"));
        addSkill("SQL", "LANGUAGE", List.of("Structured Query Language"), List.of("PostgreSQL", "MySQL", "Database Design", "Indexing"));
        addSkill("HTML5", "LANGUAGE", List.of("HTML"), List.of("CSS3", "JavaScript", "Responsive Design"));
        addSkill("CSS3", "LANGUAGE", List.of("CSS", "SCSS", "Sass"), List.of("HTML5", "Tailwind CSS", "Responsive Design"));

        // Frameworks & Libraries
        addSkill("Spring Boot", "FRAMEWORK", List.of("SpringBoot", "Spring Framework", "Spring Data"), List.of("Java", "Microservices", "Docker", "Hibernate", "PostgreSQL"));
        addSkill("Spring", "FRAMEWORK", List.of("Spring Core"), List.of("Spring Boot", "Java", "Microservices"));
        addSkill(".NET", "FRAMEWORK", List.of("DotNet", "Microsoft .NET", ".NET Framework"), List.of("C#", "ASP.NET Core", "Azure"));
        addSkill("React", "FRAMEWORK", List.of("React.js", "ReactJS"), List.of("TypeScript", "JavaScript", "Redux", "Next.js", "HTML5"));
        addSkill("React Native", "FRAMEWORK", List.of("ReactNative"), List.of("React", "Mobile Development", "iOS", "Android", "TypeScript"));
        addSkill("Angular", "FRAMEWORK", List.of("Angular 2+", "AngularJS"), List.of("TypeScript", "RxJS", "HTML5", "CSS3"));
        addSkill("Vue.js", "FRAMEWORK", List.of("Vue", "VueJS", "Nuxt"), List.of("JavaScript", "TypeScript", "HTML5", "CSS3"));
        addSkill("Node.js", "FRAMEWORK", List.of("Node", "NodeJS"), List.of("Express", "JavaScript", "TypeScript", "MongoDB"));
        addSkill("Next.js", "FRAMEWORK", List.of("NextJS", "Next"), List.of("React", "TypeScript", "Tailwind CSS"));
        addSkill("Express.js", "FRAMEWORK", List.of("Express", "ExpressJS"), List.of("Node.js", "JavaScript", "MongoDB"));
        addSkill("Django", "FRAMEWORK", List.of("Django REST Framework", "DRF"), List.of("Python", "PostgreSQL", "Docker", "Redis"));
        addSkill("FastAPI", "FRAMEWORK", List.of("Fast API"), List.of("Python", "Pydantic", "Docker", "PostgreSQL"));
        addSkill("ASP.NET Core", "FRAMEWORK", List.of(".NET Core", "DotNet Core"), List.of("C#", "Entity Framework", "Azure", "SQL Server"));
        addSkill("Hibernate", "FRAMEWORK", List.of("JPA", "Hibernate ORM"), List.of("Java", "Spring Boot", "PostgreSQL", "MySQL"));

        // Cloud & DevOps
        addSkill("AWS", "CLOUD_DEVOPS", List.of("Amazon Web Services", "EC2", "S3", "Lambda"), List.of("Docker", "Kubernetes", "Terraform", "CI/CD"));
        addSkill("Kubernetes", "CLOUD_DEVOPS", List.of("K8s", "K8S"), List.of("Docker", "Helm", "AWS", "Terraform", "Microservices"));
        addSkill("Docker", "CLOUD_DEVOPS", List.of("Docker Compose", "Containers"), List.of("Kubernetes", "CI/CD", "Linux", "Microservices"));
        addSkill("Terraform", "CLOUD_DEVOPS", List.of("TF", "Infrastructure as Code", "IaC"), List.of("AWS", "Azure", "GCP", "Kubernetes"));
        addSkill("Google Cloud Platform", "CLOUD_DEVOPS", List.of("GCP", "Google Cloud", "BigQuery"), List.of("Kubernetes", "Terraform", "Docker"));
        addSkill("Microsoft Azure", "CLOUD_DEVOPS", List.of("Azure", "Azure DevOps"), List.of("C#", ".NET Core", "Terraform", "Docker"));
        addSkill("CI/CD", "CLOUD_DEVOPS", List.of("Continuous Integration", "Continuous Delivery", "GitHub Actions", "GitLab CI"), List.of("Docker", "Kubernetes", "Jenkins"));
        addSkill("Jenkins", "CLOUD_DEVOPS", List.of("Jenkins CI"), List.of("CI/CD", "Docker", "Linux", "Git"));
        addSkill("Linux", "CLOUD_DEVOPS", List.of("Ubuntu", "RedHat", "CentOS", "Unix"), List.of("Bash", "Docker", "DevOps"));

        // Databases & Storage
        addSkill("PostgreSQL", "DATABASE", List.of("Postgres", "Postgre"), List.of("SQL", "Spring Boot", "Django", "Database Optimization"));
        addSkill("MySQL", "DATABASE", List.of("My SQL"), List.of("SQL", "Database Design", "PHP", "Java"));
        addSkill("MongoDB", "DATABASE", List.of("Mongo", "NoSQL"), List.of("Node.js", "Express", "TypeScript"));
        addSkill("Redis", "DATABASE", List.of("Redis Cache"), List.of("Spring Boot", "Microservices", "Caching", "Distributed Systems"));
        addSkill("Elasticsearch", "DATABASE", List.of("ES", "Elastic Search"), List.of("Kibana", "Logstash", "Search Relevance"));
        addSkill("OpenSearch", "DATABASE", List.of("AWS OpenSearch"), List.of("Search Relevance", "Elasticsearch", "Docker"));
        addSkill("Kafka", "DATABASE", List.of("Apache Kafka"), List.of("Event-Driven Architecture", "Microservices", "Java", "Spring Boot"));
        addSkill("RabbitMQ", "DATABASE", List.of("Rabbit MQ"), List.of("Message Broker", "Microservices", "Spring Boot"));
        addSkill("Snowflake", "DATABASE", List.of("Snowflake Data Cloud"), List.of("Data Engineering", "SQL", "ETL", "Python"));

        // Architecture & Practices
        addSkill("Microservices", "ARCHITECTURE", List.of("Microservices Architecture", "Micro-services"), List.of("Spring Boot", "Docker", "Kubernetes", "Kafka", "REST API"));
        addSkill("REST API", "ARCHITECTURE", List.of("RESTful Services", "REST APIs", "REST"), List.of("JSON", "Spring Boot", "HTTP", "FastAPI"));
        addSkill("GraphQL", "ARCHITECTURE", List.of("Graph QL"), List.of("React", "TypeScript", "Node.js", "Apollo"));
        addSkill("Event-Driven Architecture", "ARCHITECTURE", List.of("EDA", "Event Sourcing"), List.of("Kafka", "RabbitMQ", "Microservices"));
        addSkill("Distributed Systems", "ARCHITECTURE", List.of("Distributed Computing"), List.of("Consensus", "Microservices", "Scalability"));

        // Testing & Quality
        addSkill("JUnit", "TESTING", List.of("JUnit 5", "JUnit 4"), List.of("Java", "Mockito", "Test-Driven Development"));
        addSkill("Mockito", "TESTING", List.of("Mocking"), List.of("JUnit", "Java", "Spring Boot Test"));
        addSkill("Selenium", "TESTING", List.of("Selenium WebDriver"), List.of("Automation Testing", "Java", "Python"));
        addSkill("Cypress", "TESTING", List.of("Cypress.io"), List.of("End-to-End Testing", "JavaScript", "TypeScript"));
        addSkill("Jest", "TESTING", List.of("Jest JS"), List.of("React", "Unit Testing", "JavaScript"));
    }

    public List<CanonicalSkill> getAllSkills() {
        return Collections.unmodifiableList(skills);
    }

    public List<CanonicalSkill> findMatches(String prefix, int limit) {
        if (prefix == null || prefix.trim().length() < 1) {
            return skills.stream().limit(limit).toList();
        }
        String clean = prefix.trim().toLowerCase(Locale.ROOT);
        Map<String, CanonicalSkill> results = new LinkedHashMap<>();

        // 1. Exact match on canonical name
        CanonicalSkill exact = skillMap.get(clean);
        if (exact != null) {
            results.put(exact.name(), exact);
        }

        // 2. Exact match on synonym
        CanonicalSkill exactSyn = synonymMap.get(clean);
        if (exactSyn != null && !results.containsKey(exactSyn.name())) {
            results.put(exactSyn.name(), exactSyn);
        }

        // 3. Prefix match on canonical name
        for (CanonicalSkill skill : skills) {
            if (skill.name().toLowerCase(Locale.ROOT).startsWith(clean) && !results.containsKey(skill.name())) {
                results.put(skill.name(), skill);
                if (results.size() >= limit) break;
            }
        }

        // 4. Prefix match on synonyms
        if (results.size() < limit) {
            for (Map.Entry<String, CanonicalSkill> entry : synonymMap.entrySet()) {
                if (entry.getKey().startsWith(clean) && !results.containsKey(entry.getValue().name())) {
                    results.put(entry.getValue().name(), entry.getValue());
                    if (results.size() >= limit) break;
                }
            }
        }

        // 5. Substring / contains match
        if (results.size() < limit && clean.length() >= 3) {
            for (CanonicalSkill skill : skills) {
                if (skill.name().toLowerCase(Locale.ROOT).contains(clean) && !results.containsKey(skill.name())) {
                    results.put(skill.name(), skill);
                    if (results.size() >= limit) break;
                }
            }
        }

        return new ArrayList<>(results.values());
    }

    public List<CanonicalSkill> getComplementarySkills(List<String> currentSkills, int limit) {
        if (currentSkills == null || currentSkills.isEmpty()) {
            return skills.stream().limit(limit).collect(Collectors.toList());
        }
        Set<String> normalizedSelected = currentSkills.stream()
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        Map<String, Integer> frequencyMap = new LinkedHashMap<>();

        for (String selected : currentSkills) {
            String clean = selected.trim().toLowerCase(Locale.ROOT);
            CanonicalSkill skill = skillMap.getOrDefault(clean, synonymMap.get(clean));
            if (skill != null && skill.complementarySkills() != null) {
                for (String compName : skill.complementarySkills()) {
                    if (!normalizedSelected.contains(compName.toLowerCase(Locale.ROOT))) {
                        frequencyMap.put(compName, frequencyMap.getOrDefault(compName, 0) + 1);
                    }
                }
            }
        }

        return frequencyMap.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(e -> skillMap.get(e.getKey().toLowerCase(Locale.ROOT)))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    public Optional<CanonicalSkill> findByNameOrSynonym(String term) {
        if (term == null) return Optional.empty();
        String clean = term.trim().toLowerCase(Locale.ROOT);
        CanonicalSkill skill = skillMap.get(clean);
        if (skill != null) return Optional.of(skill);
        return Optional.ofNullable(synonymMap.get(clean));
    }
}

