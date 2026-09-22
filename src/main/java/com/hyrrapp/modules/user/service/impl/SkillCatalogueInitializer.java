package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Component
@Order(10)
@RequiredArgsConstructor
public class SkillCatalogueInitializer implements CommandLineRunner {

    private final SkillRepository skillRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (skillRepository.count() > 0) {
            return;
        }

        List<String> defaultSkills = List.of(
                "Java", "Spring Boot", "Python", "JavaScript", "TypeScript",
                "React", "Node.js", "SQL", "PostgreSQL", "MySQL",
                "AWS", "Docker", "Kubernetes", "Git", "Figma",
                "Data Analysis", "Machine Learning", "Go", "C++", "C#",
                ".NET", "Angular", "Vue.js", "Next.js", "Redis",
                "GraphQL", "REST APIs", "Microservices", "CI/CD", "Linux",
                "Terraform", "Kafka", "MongoDB", "Tailwind CSS", "Cybersecurity"
        );

        for (String name : defaultSkills) {
            String category = determineCategory(name);
            Skill skill = Skill.builder()
                    .name(name)
                    .category(category)
                    .build();
            skillRepository.save(skill);
        }

        log.info("Initialized {} default skills in HirrApp catalogue", defaultSkills.size());
    }

    private String determineCategory(String skill) {
        String s = skill.toLowerCase();
        if (s.contains("python") || s.contains("data") || s.contains("machine learning")) return "Data & AI";
        if (s.contains("aws") || s.contains("docker") || s.contains("kubernetes") || s.contains("linux") || s.contains("terraform") || s.contains("ci/cd")) return "Cloud & DevOps";
        if (s.contains("react") || s.contains("angular") || s.contains("vue") || s.contains("next") || s.contains("tailwind") || s.contains("figma")) return "Frontend & Design";
        if (s.contains("sql") || s.contains("postgres") || s.contains("mysql") || s.contains("redis") || s.contains("mongo")) return "Databases";
        return "Software Engineering";
    }
}
