package com.hyrrapp.modules.resumeintelligence.enrichment.engine;

import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentChangeType;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentConflictCategory;
import com.hyrrapp.modules.resumeintelligence.review.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileEnrichmentPolicyEngineTest {

    private ProfileEnrichmentPolicyEngineImpl policyEngine;

    @BeforeEach
    void setUp() {
        policyEngine = new ProfileEnrichmentPolicyEngineImpl();
    }

    @Test
    @DisplayName("Normalization: Normalizes skill synonyms correctly")
    void testSkillNormalization() {
        assertThat(policyEngine.normalizeSkillName("golang")).isEqualTo("go");
        assertThat(policyEngine.normalizeSkillName("nodejs")).isEqualTo("node.js");
        assertThat(policyEngine.normalizeSkillName("k8s")).isEqualTo("kubernetes");
        assertThat(policyEngine.normalizeSkillName("postgres")).isEqualTo("postgresql");
    }

    @Test
    @DisplayName("Technology Separation: Distinct technologies are NEVER equivalent")
    void testDistinctTechnologiesAreNotEquivalent() {
        assertThat(policyEngine.areSkillsEquivalent("Java", "JavaScript")).isFalse();
        assertThat(policyEngine.areSkillsEquivalent("C", "C++")).isFalse();
        assertThat(policyEngine.areSkillsEquivalent("C++", "C#")).isFalse();
        assertThat(policyEngine.areSkillsEquivalent("React", "React Native")).isFalse();
        assertThat(policyEngine.areSkillsEquivalent("Angular", "AngularJS")).isFalse();
        assertThat(policyEngine.areSkillsEquivalent("SQL", "PostgreSQL")).isFalse();
        assertThat(policyEngine.areSkillsEquivalent("SQL", "MySQL")).isFalse();
        assertThat(policyEngine.areSkillsEquivalent("TypeScript", "JavaScript")).isFalse();
    }

    @Test
    @DisplayName("Equivalent Skills: Synonyms are recognized as equivalent")
    void testEquivalentSkills() {
        assertThat(policyEngine.areSkillsEquivalent("Go", "Golang")).isTrue();
        assertThat(policyEngine.areSkillsEquivalent("Postgres", "PostgreSQL")).isTrue();
        assertThat(policyEngine.areSkillsEquivalent("K8s", "Kubernetes")).isTrue();
        assertThat(policyEngine.areSkillsEquivalent("Spring Boot", "Spring Boot")).isTrue();
    }

    @Test
    @DisplayName("Company Normalization: Strips corporate suffixes")
    void testCompanyNormalization() {
        assertThat(policyEngine.areCompaniesEquivalent("Google Inc.", "Google LLC")).isTrue();
        assertThat(policyEngine.areCompaniesEquivalent("Amazon Ltd.", "Amazon Corporation")).isTrue();
        assertThat(policyEngine.areCompaniesEquivalent("Microsoft", "Microsoft Inc")).isTrue();
        assertThat(policyEngine.areCompaniesEquivalent("Google", "Microsoft")).isFalse();
    }

    @Test
    @DisplayName("Personal Info: Fills empty fields without conflict")
    void testPersonalInfoFillsEmpty() {
        CandidateProfileDto existing = CandidateProfileDto.builder()
                .headline(null)
                .phone(null)
                .city("San Francisco")
                .build();

        StagedProfileData staged = StagedProfileData.builder()
                .personalInfo(StagedPersonalInfoDto.builder()
                        .headline("Senior Full Stack Architect")
                        .phone("+15551234567")
                        .city("San Francisco") // Identical
                        .build())
                .build();

        EnrichmentEvaluationResult result = policyEngine.evaluate(existing, staged);

        assertThat(result.getConflicts()).isEmpty();
        assertThat(result.getFieldChanges()).hasSize(3);

        // headline added
        ProposedFieldChange headlineChange = result.getFieldChanges().stream()
                .filter(fc -> "headline".equals(fc.getFieldIdentifier()))
                .findFirst().orElseThrow();
        assertThat(headlineChange.getChangeType()).isEqualTo(EnrichmentChangeType.FIELD_ADDED);
        assertThat(headlineChange.isShouldApply()).isTrue();
        assertThat(headlineChange.getAppliedValue()).isEqualTo("Senior Full Stack Architect");

        // city skipped duplicate
        ProposedFieldChange cityChange = result.getFieldChanges().stream()
                .filter(fc -> "city".equals(fc.getFieldIdentifier()))
                .findFirst().orElseThrow();
        assertThat(cityChange.getChangeType()).isEqualTo(EnrichmentChangeType.EQUIVALENT_SKIPPED);
        assertThat(cityChange.isShouldApply()).isFalse();
    }

    @Test
    @DisplayName("Personal Info: Detects discrepancy conflict when values differ")
    void testPersonalInfoDiscrepancyConflict() {
        CandidateProfileDto existing = CandidateProfileDto.builder()
                .headline("Software Engineer")
                .city("Seattle")
                .build();

        StagedProfileData staged = StagedProfileData.builder()
                .personalInfo(StagedPersonalInfoDto.builder()
                        .headline("Lead Architect") // Different
                        .city("Seattle") // Same
                        .build())
                .build();

        EnrichmentEvaluationResult result = policyEngine.evaluate(existing, staged);

        assertThat(result.getConflicts()).hasSize(1);
        ProposedConflict conflict = result.getConflicts().get(0);
        assertThat(conflict.getFieldIdentifier()).isEqualTo("headline");
        assertThat(conflict.getExistingValue()).isEqualTo("Software Engineer");
        assertThat(conflict.getProposedValue()).isEqualTo("Lead Architect");
        assertThat(conflict.getConflictCategory()).isEqualTo(EnrichmentConflictCategory.VALUE_DISCREPANCY);
    }

    @Test
    @DisplayName("Skills: Adds new skills and skips existing equivalents without duplicates")
    void testSkillDeduplication() {
        CandidateProfileDto existing = CandidateProfileDto.builder()
                .skills(List.of(
                        CandidateSkillDto.builder().id(1L).skillName("Java").build(),
                        CandidateSkillDto.builder().id(2L).skillName("PostgreSQL").build()
                ))
                .build();

        StagedProfileData staged = StagedProfileData.builder()
                .skills(List.of(
                        StagedSkillDto.builder().skillName("Java").build(), // Duplicate
                        StagedSkillDto.builder().skillName("postgres").build(), // Synonym duplicate
                        StagedSkillDto.builder().skillName("JavaScript").build(), // Distinct new skill!
                        StagedSkillDto.builder().skillName("Docker").build() // New skill
                ))
                .build();

        EnrichmentEvaluationResult result = policyEngine.evaluate(existing, staged);

        long addedCount = result.getFieldChanges().stream()
                .filter(fc -> fc.getChangeType() == EnrichmentChangeType.RECORD_ADDED)
                .count();
        long skippedCount = result.getFieldChanges().stream()
                .filter(fc -> fc.getChangeType() == EnrichmentChangeType.EQUIVALENT_SKIPPED)
                .count();

        assertThat(addedCount).isEqualTo(2); // JavaScript, Docker
        assertThat(skippedCount).isEqualTo(2); // Java, postgres
    }

    @Test
    @DisplayName("Employment: Adds new employment and detects date variation conflict for existing")
    void testEmploymentEvaluation() {
        LocalDate start = LocalDate.of(2022, 1, 1);
        LocalDate end = LocalDate.of(2024, 1, 1);

        CandidateProfileDto existing = CandidateProfileDto.builder()
                .employments(List.of(
                        CandidateEmploymentDto.builder()
                                .companyName("Acme Corp")
                                .jobTitle("Senior Engineer")
                                .startDate(start)
                                .endDate(end)
                                .build()
                ))
                .build();

        StagedProfileData staged = StagedProfileData.builder()
                .employments(List.of(
                        // Same company/title but differing end date
                        StagedEmploymentDto.builder()
                                .companyName("Acme Corp.")
                                .jobTitle("Senior Engineer")
                                .startDate(start)
                                .endDate(LocalDate.of(2025, 1, 1))
                                .build(),
                        // Completely new company
                        StagedEmploymentDto.builder()
                                .companyName("Globex Corp")
                                .jobTitle("Principal Architect")
                                .startDate(LocalDate.of(2025, 2, 1))
                                .build()
                ))
                .build();

        EnrichmentEvaluationResult result = policyEngine.evaluate(existing, staged);

        assertThat(result.getConflicts()).hasSize(1);
        assertThat(result.getConflicts().get(0).getConflictCategory()).isEqualTo(EnrichmentConflictCategory.RECORD_VARIATION);

        long recordsAdded = result.getFieldChanges().stream()
                .filter(fc -> fc.getChangeType() == EnrichmentChangeType.RECORD_ADDED)
                .count();
        assertThat(recordsAdded).isEqualTo(1);
    }
}

