package com.hyrrapp.search.naturallanguage;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Governed canonical entity dictionary for deterministic natural language entity and attribute extraction (Module 62).
 */
@Component
public class NaturalLanguageEntityDictionary {

    // Canonical Skills (sorted descending by length during matching to prioritize multi-word matches like "Spring Boot" over "Spring")
    private final List<String> canonicalSkills;
    private final Map<String, String> skillAliases;

    // Canonical Job Titles
    private final List<String> canonicalJobTitles;
    private final Map<String, String> titleAliases;

    // Canonical Locations
    private final List<String> canonicalLocations;
    private final Map<String, String> locationAliases;

    // Canonical Work Modes
    private final Map<String, String> workModeAliases;

    // Canonical Seniority
    private final List<String> canonicalSeniority;

    // Canonical Education
    private final List<String> canonicalEducation;

    public NaturalLanguageEntityDictionary() {
        // 1. Skills
        this.canonicalSkills = List.of(
                "Spring Boot", "Microservices", "Elasticsearch", "OpenSearch", "Kubernetes",
                "PostgreSQL", "TypeScript", "JavaScript", "Terraform", "Node.js",
                "Angular", "React", "Python", "Docker", "Kotlin", "Android", "Kafka",
                "MySQL", "Redis", "Linux", "GraphQL", "CI/CD", "MongoDB", "Spring",
                "Java", "AWS", "SQL", "Git", "C++", "C#", ".NET", "Go", "PHP", "Ruby"
        );
        this.skillAliases = new HashMap<>();
        skillAliases.put("postgres", "PostgreSQL");
        skillAliases.put("k8s", "Kubernetes");
        skillAliases.put("golang", "Go");
        skillAliases.put("node", "Node.js");
        skillAliases.put("js", "JavaScript");
        skillAliases.put("ts", "TypeScript");

        // 2. Titles
        this.canonicalJobTitles = List.of(
                "Full Stack Developer", "Software Engineer", "Backend Developer",
                "Frontend Developer", "Java Developer", "Python Developer",
                "DevOps Engineer", "Technical Recruiter", "Lead Architect",
                "Solutions Architect", "Engineering Manager", "Data Engineer",
                "Senior Developer", "QA Engineer", "Developer", "Recruiter"
        );
        this.titleAliases = new HashMap<>();
        titleAliases.put("fullstack developer", "Full Stack Developer");
        titleAliases.put("software developer", "Software Engineer");
        titleAliases.put("sde", "Software Engineer");
        titleAliases.put("architect", "Lead Architect");

        // 3. Locations
        this.canonicalLocations = List.of(
                "Secunderabad", "Hyderabad", "Bengaluru", "Chennai",
                "Mumbai", "Pune", "Delhi", "Noida", "Gurgaon",
                "Kolkata", "Ahmedabad", "Kochi"
        );
        this.locationAliases = new HashMap<>();
        locationAliases.put("bangalore", "Bengaluru");
        locationAliases.put("gurugram", "Gurgaon");
        locationAliases.put("bombay", "Mumbai");
        locationAliases.put("madras", "Chennai");

        // 4. Work Modes
        this.workModeAliases = new LinkedHashMap<>();
        workModeAliases.put("remote", "REMOTE");
        workModeAliases.put("work from home", "REMOTE");
        workModeAliases.put("wfh", "REMOTE");
        workModeAliases.put("hybrid", "HYBRID");
        workModeAliases.put("onsite", "ONSITE");
        workModeAliases.put("on-site", "ONSITE");
        workModeAliases.put("in office", "ONSITE");
        workModeAliases.put("in-office", "ONSITE");

        // 5. Seniority
        this.canonicalSeniority = List.of(
                "Principal", "Lead", "Staff", "Senior", "Junior", "Entry Level", "Intern"
        );

        // 6. Education
        this.canonicalEducation = List.of(
                "Bachelor's", "Master's", "B.Tech", "M.Tech", "MCA", "B.Sc", "M.Sc", "PhD", "MBA"
        );
    }

    public List<String> getCanonicalSkills() {
        return canonicalSkills;
    }

    public Map<String, String> getSkillAliases() {
        return skillAliases;
    }

    public List<String> getCanonicalJobTitles() {
        return canonicalJobTitles;
    }

    public Map<String, String> getTitleAliases() {
        return titleAliases;
    }

    public List<String> getCanonicalLocations() {
        return canonicalLocations;
    }

    public Map<String, String> getLocationAliases() {
        return locationAliases;
    }

    public Map<String, String> getWorkModeAliases() {
        return workModeAliases;
    }

    public List<String> getCanonicalSeniority() {
        return canonicalSeniority;
    }

    public List<String> getCanonicalEducation() {
        return canonicalEducation;
    }
}

