package com.hyrrapp.search.crossprofile;

import com.hyrrapp.search.skillmatching.SkillTaxonomyRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.*;

/**
 * Server-governed Competency Taxonomy and Mapping Registry (Module 69).
 * <p>
 * Provides explicit, deterministic mappings between canonical skills (Module 66)
 * and structured functional competencies without using AI or heuristic guesswork.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompetencyTaxonomyRegistry {

    private final SkillTaxonomyRegistry skillTaxonomyRegistry;

    private final Map<String, CompetencyDefinitionDto> registry = new LinkedHashMap<>();
    private final Map<String, Set<String>> skillToCompetenciesMap = new HashMap<>();

    @PostConstruct
    public void initCompetencies() {
        // 1. Programming & Core Languages
        registerCompetency(CompetencyDefinitionDto.builder()
                .competencyId("COMP_PROG_LANG")
                .name("Core Software Programming")
                .category("Technical Competency")
                .description("Proficiency in core algorithmic and modern programming languages.")
                .mappedCanonicalSkills(List.of("Java", "Python", "TypeScript", "JavaScript", "C++", "C#", "Go", "Kotlin"))
                .minimumSkillsRequired(1)
                .build());

        // 2. Backend Engineering
        registerCompetency(CompetencyDefinitionDto.builder()
                .competencyId("COMP_BACKEND_ENG")
                .name("Backend System Engineering")
                .category("Engineering Competency")
                .description("Designing and constructing robust server-side applications and services.")
                .mappedCanonicalSkills(List.of("Spring Boot", "Spring Framework", "Node.js", "Django", "FastAPI", "Microservices", "REST API"))
                .minimumSkillsRequired(1)
                .build());

        // 3. Frontend Engineering
        registerCompetency(CompetencyDefinitionDto.builder()
                .competencyId("COMP_FRONTEND_ENG")
                .name("Frontend & User Interface Development")
                .category("Engineering Competency")
                .description("Building interactive web applications, component architectures, and responsive UI.")
                .mappedCanonicalSkills(List.of("React", "Angular", "Vue.js", "HTML5", "CSS3", "JavaScript", "TypeScript"))
                .minimumSkillsRequired(1)
                .build());

        // 4. Database & Data Architecture
        registerCompetency(CompetencyDefinitionDto.builder()
                .competencyId("COMP_DATA_ARCH")
                .name("Database & Data Architecture")
                .category("Data Competency")
                .description("Schema design, relational querying, caching strategies, and data persistence.")
                .mappedCanonicalSkills(List.of("PostgreSQL", "MySQL", "MongoDB", "Redis", "SQL"))
                .minimumSkillsRequired(1)
                .build());

        // 5. DevOps & Cloud Infrastructure
        registerCompetency(CompetencyDefinitionDto.builder()
                .competencyId("COMP_DEVOPS_CLOUD")
                .name("Cloud Platforms & DevOps")
                .category("Infrastructure Competency")
                .description("Containerization, orchestration, cloud computing, and automated CI/CD pipelines.")
                .mappedCanonicalSkills(List.of("Docker", "Kubernetes", "AWS", "Google Cloud", "Microsoft Azure", "CI/CD"))
                .minimumSkillsRequired(1)
                .build());

        // 6. Streaming & Event-Driven Systems
        registerCompetency(CompetencyDefinitionDto.builder()
                .competencyId("COMP_EVENT_STREAMING")
                .name("Event Streaming & Messaging")
                .category("Architecture Competency")
                .description("Asynchronous message brokers, event-driven pipelines, and distributed streaming.")
                .mappedCanonicalSkills(List.of("Apache Kafka", "Microservices"))
                .minimumSkillsRequired(1)
                .build());

        // 7. API & Integration Architecture
        registerCompetency(CompetencyDefinitionDto.builder()
                .competencyId("COMP_API_INTEG")
                .name("API & Integration Architecture")
                .category("Architecture Competency")
                .description("Interface contracts, RESTful web services, and schema-driven query APIs.")
                .mappedCanonicalSkills(List.of("REST API", "GraphQL", "Microservices"))
                .minimumSkillsRequired(1)
                .build());

        log.info("Initialized CompetencyTaxonomyRegistry with {} structured competencies", registry.size());
    }

    private void registerCompetency(CompetencyDefinitionDto competency) {
        registry.put(competency.getCompetencyId(), competency);
        for (String skill : competency.getMappedCanonicalSkills()) {
            String norm = normalizeSkill(skill);
            skillToCompetenciesMap.computeIfAbsent(norm, k -> new LinkedHashSet<>()).add(competency.getCompetencyId());
        }
    }

    public Optional<CompetencyDefinitionDto> getCompetency(String competencyId) {
        if (competencyId == null) return Optional.empty();
        return Optional.ofNullable(registry.get(competencyId));
    }

    public List<CompetencyDefinitionDto> getAllCompetencies() {
        return new ArrayList<>(registry.values());
    }

    public List<CompetencyDefinitionDto> getCompetenciesForSkill(String skillName) {
        if (skillName == null || skillName.isBlank()) return Collections.emptyList();

        // 1. Resolve canonical skill through Module 66 registry if possible
        String canonical = skillTaxonomyRegistry.resolveCanonical(skillName)
                .orElse(skillName.trim());

        String norm = normalizeSkill(canonical);
        Set<String> compIds = skillToCompetenciesMap.get(norm);
        if (compIds == null || compIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<CompetencyDefinitionDto> result = new ArrayList<>();
        for (String cId : compIds) {
            CompetencyDefinitionDto def = registry.get(cId);
            if (def != null) {
                result.add(def);
            }
        }
        return result;
    }

    /**
     * Determines whether two canonical skills belong to distinct functional competency categories
     * and therefore provide complementary capabilities across candidate profiles.
     */
    public boolean areSkillsComplementary(String skillA, String skillB) {
        if (skillA == null || skillB == null || skillA.equalsIgnoreCase(skillB)) {
            return false;
        }

        List<CompetencyDefinitionDto> compsA = getCompetenciesForSkill(skillA);
        List<CompetencyDefinitionDto> compsB = getCompetenciesForSkill(skillB);

        if (compsA.isEmpty() || compsB.isEmpty()) {
            return false;
        }

        // Check if they share any common competency
        Set<String> idsA = new HashSet<>();
        for (CompetencyDefinitionDto c : compsA) idsA.add(c.getCompetencyId());

        for (CompetencyDefinitionDto c : compsB) {
            if (idsA.contains(c.getCompetencyId())) {
                return false; // Overlapping competency, not complementary
            }
        }

        return true; // Disjoint competency categories: complementary!
    }

    private String normalizeSkill(String skill) {
        return skillTaxonomyRegistry.normalizeString(skill);
    }
}

