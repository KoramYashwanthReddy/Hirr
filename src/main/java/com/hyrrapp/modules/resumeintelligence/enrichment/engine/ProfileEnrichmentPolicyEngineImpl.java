package com.hyrrapp.modules.resumeintelligence.enrichment.engine;

import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentChangeType;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentConflictCategory;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentResolutionMethod;
import com.hyrrapp.modules.resumeintelligence.review.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

@Component
public class ProfileEnrichmentPolicyEngineImpl implements ProfileEnrichmentPolicyEngine {

    private static final Logger log = LoggerFactory.getLogger(ProfileEnrichmentPolicyEngineImpl.class);

    private static final Pattern COMPANY_SUFFIXES = Pattern.compile(
            "\\b(inc\\.?|llc\\.?|ltd\\.?|corp\\.?|corporation|co\\.?|gmbh|pvt\\.?\\s+ltd\\.?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-zA-Z0-9\\s]");
    private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s+");

    // Canonical synonym mapping
    private static final Map<String, String> SKILL_SYNONYMS = new HashMap<>();
    static {
        SKILL_SYNONYMS.put("golang", "go");
        SKILL_SYNONYMS.put("nodejs", "node.js");
        SKILL_SYNONYMS.put("node", "node.js");
        SKILL_SYNONYMS.put("postgres", "postgresql");
        SKILL_SYNONYMS.put("k8s", "kubernetes");
        SKILL_SYNONYMS.put("js", "javascript");
        SKILL_SYNONYMS.put("ts", "typescript");
        SKILL_SYNONYMS.put("py", "python");
    }

    // Technology pairs that must NEVER be conflated
    private static final Set<String> DISTINCT_TECH_PAIRS = new HashSet<>(Arrays.asList(
            "java:javascript",
            "javascript:java",
            "c:c++",
            "c++:c",
            "c:c#",
            "c#:c",
            "c++:c#",
            "c#:c++",
            "react:react native",
            "react native:react",
            "angular:angularjs",
            "angularjs:angular",
            "sql:postgresql",
            "postgresql:sql",
            "sql:mysql",
            "mysql:sql",
            "javascript:typescript",
            "typescript:javascript"
    ));

    @Override
    public EnrichmentEvaluationResult evaluate(CandidateProfileDto existing, StagedProfileData staged) {
        EnrichmentEvaluationResult result = new EnrichmentEvaluationResult();
        if (staged == null) {
            return result;
        }

        // 1. Personal Info
        evaluatePersonalInfo(existing, staged.getPersonalInfo(), result);

        // 2. Skills
        evaluateSkills(existing, staged.getSkills(), result);

        // 3. Employments
        evaluateEmployments(existing, staged.getEmployments(), result);

        // 4. Educations
        evaluateEducations(existing, staged.getEducations(), result);

        // 5. Certifications
        evaluateCertifications(existing, staged.getCertifications(), result);

        // 6. Projects
        evaluateProjects(existing, staged.getProjects(), result);

        // Recalculate summary counts
        result.setFieldsExaminedCount(result.getFieldChanges().size() + result.getConflicts().size());
        result.setFieldsAddedCount((int) result.getFieldChanges().stream()
                .filter(fc -> fc.getChangeType() == EnrichmentChangeType.FIELD_ADDED || fc.getChangeType() == EnrichmentChangeType.RECORD_ADDED)
                .count());
        result.setFieldsUpdatedCount((int) result.getFieldChanges().stream()
                .filter(fc -> fc.getChangeType() == EnrichmentChangeType.FIELD_UPDATED)
                .count());
        result.setConflictsCount(result.getConflicts().size());
        result.setDuplicatesSkippedCount((int) result.getFieldChanges().stream()
                .filter(fc -> fc.getChangeType() == EnrichmentChangeType.EQUIVALENT_SKIPPED || fc.getChangeType() == EnrichmentChangeType.PRESERVED_EXISTING)
                .count());

        return result;
    }

    private void evaluatePersonalInfo(CandidateProfileDto existing, StagedPersonalInfoDto staged, EnrichmentEvaluationResult result) {
        if (staged == null) return;

        checkField("Personal Info", "headline", existing != null ? existing.getHeadline() : null, staged.getHeadline(), result);
        checkField("Personal Info", "summary", existing != null ? existing.getSummary() : null, staged.getSummary(), result);
        checkField("Personal Info", "phone", existing != null ? existing.getPhone() : null, staged.getPhone(), result);
        checkField("Personal Info", "city", existing != null ? existing.getCity() : null, staged.getCity(), result);
        checkField("Personal Info", "country", existing != null ? existing.getCountry() : null, staged.getCountry(), result);
        checkField("Personal Info", "websiteUrl", existing != null ? existing.getWebsiteUrl() : null, staged.getWebsiteUrl(), result);
        checkField("Personal Info", "linkedinUrl", existing != null ? existing.getLinkedinUrl() : null, staged.getLinkedinUrl(), result);
        checkField("Personal Info", "githubUrl", existing != null ? existing.getGithubUrl() : null, staged.getGithubUrl(), result);
        checkField("Personal Info", "portfolioUrl", existing != null ? existing.getPortfolioUrl() : null, staged.getPortfolioUrl(), result);
    }

    private void checkField(String section, String field, String existingVal, String proposedVal, EnrichmentEvaluationResult result) {
        if (proposedVal == null || proposedVal.trim().isEmpty()) {
            return;
        }

        String trimmedProposed = proposedVal.trim();
        String trimmedExisting = existingVal != null ? existingVal.trim() : null;

        if (trimmedExisting == null || trimmedExisting.isEmpty()) {
            // FILL_IF_EMPTY
            result.getFieldChanges().add(ProposedFieldChange.builder()
                    .sectionName(section)
                    .fieldIdentifier(field)
                    .previousValue(null)
                    .proposedValue(trimmedProposed)
                    .appliedValue(trimmedProposed)
                    .changeType(EnrichmentChangeType.FIELD_ADDED)
                    .resolutionMethod(EnrichmentResolutionMethod.AUTOMATIC_POLICY)
                    .shouldApply(true)
                    .build());
        } else if (trimmedExisting.equalsIgnoreCase(trimmedProposed) ||
                normalizeText(trimmedExisting).equals(normalizeText(trimmedProposed))) {
            // SKIP_IF_EQUIVALENT
            result.getFieldChanges().add(ProposedFieldChange.builder()
                    .sectionName(section)
                    .fieldIdentifier(field)
                    .previousValue(trimmedExisting)
                    .proposedValue(trimmedProposed)
                    .appliedValue(trimmedExisting)
                    .changeType(EnrichmentChangeType.EQUIVALENT_SKIPPED)
                    .resolutionMethod(EnrichmentResolutionMethod.SKIPPED_DUPLICATE)
                    .shouldApply(false)
                    .build());
        } else {
            // Conflict detected!
            result.getConflicts().add(ProposedConflict.builder()
                    .sectionName(section)
                    .fieldIdentifier(field)
                    .existingValue(trimmedExisting)
                    .proposedValue(trimmedProposed)
                    .conflictCategory(EnrichmentConflictCategory.VALUE_DISCREPANCY)
                    .notes("Discrepancy detected between candidate profile and approved resume data")
                    .build());
        }
    }

    private void evaluateSkills(CandidateProfileDto existing, List<StagedSkillDto> stagedSkills, EnrichmentEvaluationResult result) {
        if (stagedSkills == null || stagedSkills.isEmpty()) return;

        List<CandidateSkillDto> existingSkills = (existing != null && existing.getSkills() != null)
                ? existing.getSkills()
                : Collections.emptyList();

        for (StagedSkillDto staged : stagedSkills) {
            String skillName = staged.getCanonicalSkillName() != null && !staged.getCanonicalSkillName().trim().isEmpty()
                    ? staged.getCanonicalSkillName().trim()
                    : (staged.getSkillName() != null ? staged.getSkillName().trim() : null);

            if (skillName == null || skillName.isEmpty()) continue;

            Optional<CandidateSkillDto> matchOpt = existingSkills.stream()
                    .filter(es -> areSkillsEquivalent(es.getSkillName(), skillName))
                    .findFirst();

            if (matchOpt.isPresent()) {
                CandidateSkillDto match = matchOpt.get();
                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Skills")
                        .fieldIdentifier("skill:" + match.getSkillName())
                        .previousValue(match.getSkillName())
                        .proposedValue(skillName)
                        .appliedValue(match.getSkillName())
                        .changeType(EnrichmentChangeType.EQUIVALENT_SKIPPED)
                        .resolutionMethod(EnrichmentResolutionMethod.SKIPPED_DUPLICATE)
                        .shouldApply(false)
                        .build());
            } else {
                CandidateSkillDto newSkill = CandidateSkillDto.builder()
                        .skillName(skillName)
                        .normalizedSkillName(normalizeSkillName(skillName))
                        .experienceYears(staged.getExperienceYears())
                        .proficiencyLevel(staged.getProficiencyLevel())
                        .primary(Boolean.TRUE.equals(staged.getPrimary()))
                        .build();

                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Skills")
                        .fieldIdentifier("skill:" + skillName)
                        .previousValue(null)
                        .proposedValue(skillName)
                        .appliedValue(skillName)
                        .changeType(EnrichmentChangeType.RECORD_ADDED)
                        .resolutionMethod(EnrichmentResolutionMethod.AUTOMATIC_POLICY)
                        .shouldApply(true)
                        .entityPayload(newSkill)
                        .build());
            }
        }
    }

    private void evaluateEmployments(CandidateProfileDto existing, List<StagedEmploymentDto> stagedEmployments, EnrichmentEvaluationResult result) {
        if (stagedEmployments == null || stagedEmployments.isEmpty()) return;

        List<CandidateEmploymentDto> existingEmployments = (existing != null && existing.getEmployments() != null)
                ? existing.getEmployments()
                : Collections.emptyList();

        for (StagedEmploymentDto staged : stagedEmployments) {
            if (staged.getCompanyName() == null || staged.getJobTitle() == null) continue;

            Optional<CandidateEmploymentDto> matchOpt = existingEmployments.stream()
                    .filter(ee -> areCompaniesEquivalent(ee.getCompanyName(), staged.getCompanyName())
                            && areJobTitlesEquivalent(ee.getJobTitle(), staged.getJobTitle()))
                    .findFirst();

            if (matchOpt.isPresent()) {
                CandidateEmploymentDto match = matchOpt.get();
                boolean datesMatch = Objects.equals(match.getStartDate(), staged.getStartDate()) &&
                        Objects.equals(match.getEndDate(), staged.getEndDate());

                if (datesMatch) {
                    result.getFieldChanges().add(ProposedFieldChange.builder()
                            .sectionName("Employment")
                            .fieldIdentifier("employment:" + staged.getCompanyName() + ":" + staged.getJobTitle())
                            .previousValue(match.getCompanyName() + " - " + match.getJobTitle())
                            .proposedValue(staged.getCompanyName() + " - " + staged.getJobTitle())
                            .appliedValue(match.getCompanyName() + " - " + match.getJobTitle())
                            .changeType(EnrichmentChangeType.EQUIVALENT_SKIPPED)
                            .resolutionMethod(EnrichmentResolutionMethod.SKIPPED_DUPLICATE)
                            .shouldApply(false)
                            .build());
                } else {
                    // Same company and title but differing dates: raise RECORD_VARIATION conflict
                    result.getConflicts().add(ProposedConflict.builder()
                            .sectionName("Employment")
                            .fieldIdentifier("employment:" + staged.getCompanyName() + ":" + staged.getJobTitle())
                            .existingValue("Start: " + match.getStartDate() + ", End: " + match.getEndDate())
                            .proposedValue("Start: " + staged.getStartDate() + ", End: " + staged.getEndDate())
                            .conflictCategory(EnrichmentConflictCategory.RECORD_VARIATION)
                            .notes("Matching employment found with differing date range")
                            .build());
                }
            } else {
                CandidateEmploymentDto newEmp = CandidateEmploymentDto.builder()
                        .companyName(staged.getCompanyName().trim())
                        .jobTitle(staged.getJobTitle().trim())
                        .employmentType(staged.getEmploymentType())
                        .location(staged.getLocation())
                        .startDate(staged.getStartDate())
                        .endDate(staged.getEndDate())
                        .current(Boolean.TRUE.equals(staged.getIsCurrent()))
                        .description(staged.getDescription())
                        .achievements(staged.getAchievements())
                        .build();

                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Employment")
                        .fieldIdentifier("employment:" + staged.getCompanyName().trim() + ":" + staged.getJobTitle().trim())
                        .previousValue(null)
                        .proposedValue(staged.getCompanyName().trim() + " - " + staged.getJobTitle().trim())
                        .appliedValue(staged.getCompanyName().trim() + " - " + staged.getJobTitle().trim())
                        .changeType(EnrichmentChangeType.RECORD_ADDED)
                        .resolutionMethod(EnrichmentResolutionMethod.AUTOMATIC_POLICY)
                        .shouldApply(true)
                        .entityPayload(newEmp)
                        .build());
            }
        }
    }

    private void evaluateEducations(CandidateProfileDto existing, List<StagedEducationDto> stagedEducations, EnrichmentEvaluationResult result) {
        if (stagedEducations == null || stagedEducations.isEmpty()) return;

        List<CandidateEducationDto> existingEducations = (existing != null && existing.getEducations() != null)
                ? existing.getEducations()
                : Collections.emptyList();

        for (StagedEducationDto staged : stagedEducations) {
            if (staged.getInstitution() == null || staged.getDegree() == null) continue;

            Optional<CandidateEducationDto> matchOpt = existingEducations.stream()
                    .filter(ee -> normalizeText(ee.getInstitution()).equals(normalizeText(staged.getInstitution()))
                            && normalizeText(ee.getDegree()).equals(normalizeText(staged.getDegree())))
                    .findFirst();

            if (matchOpt.isPresent()) {
                CandidateEducationDto match = matchOpt.get();
                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Education")
                        .fieldIdentifier("education:" + staged.getInstitution() + ":" + staged.getDegree())
                        .previousValue(match.getInstitution() + " - " + match.getDegree())
                        .proposedValue(staged.getInstitution() + " - " + staged.getDegree())
                        .appliedValue(match.getInstitution() + " - " + match.getDegree())
                        .changeType(EnrichmentChangeType.EQUIVALENT_SKIPPED)
                        .resolutionMethod(EnrichmentResolutionMethod.SKIPPED_DUPLICATE)
                        .shouldApply(false)
                        .build());
            } else {
                CandidateEducationDto newEdu = CandidateEducationDto.builder()
                        .institution(staged.getInstitution().trim())
                        .degree(staged.getDegree().trim())
                        .fieldOfStudy(staged.getFieldOfStudy())
                        .startYear(staged.getStartYear())
                        .endYear(staged.getEndYear())
                        .grade(staged.getGrade())
                        .description(staged.getDescription())
                        .build();

                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Education")
                        .fieldIdentifier("education:" + staged.getInstitution().trim() + ":" + staged.getDegree().trim())
                        .previousValue(null)
                        .proposedValue(staged.getInstitution().trim() + " - " + staged.getDegree().trim())
                        .appliedValue(staged.getInstitution().trim() + " - " + staged.getDegree().trim())
                        .changeType(EnrichmentChangeType.RECORD_ADDED)
                        .resolutionMethod(EnrichmentResolutionMethod.AUTOMATIC_POLICY)
                        .shouldApply(true)
                        .entityPayload(newEdu)
                        .build());
            }
        }
    }

    private void evaluateCertifications(CandidateProfileDto existing, List<StagedCertificationDto> stagedCerts, EnrichmentEvaluationResult result) {
        if (stagedCerts == null || stagedCerts.isEmpty()) return;

        List<CandidateCertificationDto> existingCerts = (existing != null && existing.getCertifications() != null)
                ? existing.getCertifications()
                : Collections.emptyList();

        for (StagedCertificationDto staged : stagedCerts) {
            if (staged.getName() == null) continue;

            Optional<CandidateCertificationDto> matchOpt = existingCerts.stream()
                    .filter(ec -> normalizeText(ec.getName()).equals(normalizeText(staged.getName())))
                    .findFirst();

            if (matchOpt.isPresent()) {
                CandidateCertificationDto match = matchOpt.get();
                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Certifications")
                        .fieldIdentifier("certification:" + staged.getName())
                        .previousValue(match.getName())
                        .proposedValue(staged.getName())
                        .appliedValue(match.getName())
                        .changeType(EnrichmentChangeType.EQUIVALENT_SKIPPED)
                        .resolutionMethod(EnrichmentResolutionMethod.SKIPPED_DUPLICATE)
                        .shouldApply(false)
                        .build());
            } else {
                CandidateCertificationDto newCert = CandidateCertificationDto.builder()
                        .name(staged.getName().trim())
                        .issuingOrganization(staged.getIssuingOrganization() != null ? staged.getIssuingOrganization().trim() : "Unknown")
                        .issueDate(staged.getIssueDate())
                        .expirationDate(staged.getExpirationDate())
                        .credentialId(staged.getCredentialId())
                        .credentialUrl(staged.getCredentialUrl())
                        .build();

                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Certifications")
                        .fieldIdentifier("certification:" + staged.getName().trim())
                        .previousValue(null)
                        .proposedValue(staged.getName().trim())
                        .appliedValue(staged.getName().trim())
                        .changeType(EnrichmentChangeType.RECORD_ADDED)
                        .resolutionMethod(EnrichmentResolutionMethod.AUTOMATIC_POLICY)
                        .shouldApply(true)
                        .entityPayload(newCert)
                        .build());
            }
        }
    }

    private void evaluateProjects(CandidateProfileDto existing, List<StagedProjectDto> stagedProjects, EnrichmentEvaluationResult result) {
        if (stagedProjects == null || stagedProjects.isEmpty()) return;

        List<CandidateProjectDto> existingProjects = (existing != null && existing.getProjects() != null)
                ? existing.getProjects()
                : Collections.emptyList();

        for (StagedProjectDto staged : stagedProjects) {
            if (staged.getTitle() == null) continue;

            Optional<CandidateProjectDto> matchOpt = existingProjects.stream()
                    .filter(ep -> normalizeText(ep.getTitle()).equals(normalizeText(staged.getTitle())))
                    .findFirst();

            if (matchOpt.isPresent()) {
                CandidateProjectDto match = matchOpt.get();
                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Projects")
                        .fieldIdentifier("project:" + staged.getTitle())
                        .previousValue(match.getTitle())
                        .proposedValue(staged.getTitle())
                        .appliedValue(match.getTitle())
                        .changeType(EnrichmentChangeType.EQUIVALENT_SKIPPED)
                        .resolutionMethod(EnrichmentResolutionMethod.SKIPPED_DUPLICATE)
                        .shouldApply(false)
                        .build());
            } else {
                CandidateProjectDto newProj = CandidateProjectDto.builder()
                        .title(staged.getTitle().trim())
                        .description(staged.getDescription())
                        .role(staged.getRole())
                        .technologies(staged.getTechnologies())
                        .projectUrl(staged.getProjectUrl())
                        .startYear(staged.getStartYear())
                        .endYear(staged.getEndYear())
                        .build();

                result.getFieldChanges().add(ProposedFieldChange.builder()
                        .sectionName("Projects")
                        .fieldIdentifier("project:" + staged.getTitle().trim())
                        .previousValue(null)
                        .proposedValue(staged.getTitle().trim())
                        .appliedValue(staged.getTitle().trim())
                        .changeType(EnrichmentChangeType.RECORD_ADDED)
                        .resolutionMethod(EnrichmentResolutionMethod.AUTOMATIC_POLICY)
                        .shouldApply(true)
                        .entityPayload(newProj)
                        .build());
            }
        }
    }

    @Override
    public String normalizeText(String text) {
        if (text == null) return "";
        String s = NON_ALPHANUMERIC.matcher(text).replaceAll(" ").toLowerCase();
        return MULTI_WHITESPACE.matcher(s).replaceAll(" ").trim();
    }

    @Override
    public String normalizeSkillName(String skill) {
        if (skill == null) return "";
        String trimmed = skill.trim().toLowerCase();
        // check canonical synonyms
        if (SKILL_SYNONYMS.containsKey(trimmed)) {
            return SKILL_SYNONYMS.get(trimmed);
        }
        return normalizeText(skill);
    }

    @Override
    public String normalizeCompanyName(String company) {
        if (company == null) return "";
        String withoutSuffix = COMPANY_SUFFIXES.matcher(company).replaceAll("");
        return normalizeText(withoutSuffix);
    }

    @Override
    public String normalizeJobTitle(String title) {
        return normalizeText(title);
    }

    @Override
    public boolean areSkillsEquivalent(String skillA, String skillB) {
        if (skillA == null || skillB == null) return false;
        String rawA = skillA.trim().toLowerCase();
        String rawB = skillB.trim().toLowerCase();

        // Check if distinct tech pair
        if (DISTINCT_TECH_PAIRS.contains(rawA + ":" + rawB) || DISTINCT_TECH_PAIRS.contains(rawB + ":" + rawA)) {
            return false;
        }

        String normA = normalizeSkillName(skillA);
        String normB = normalizeSkillName(skillB);

        if (DISTINCT_TECH_PAIRS.contains(normA + ":" + normB) || DISTINCT_TECH_PAIRS.contains(normB + ":" + normA)) {
            return false;
        }

        return normA.equals(normB);
    }

    @Override
    public boolean areCompaniesEquivalent(String companyA, String companyB) {
        if (companyA == null || companyB == null) return false;
        String normA = normalizeCompanyName(companyA);
        String normB = normalizeCompanyName(companyB);
        return !normA.isEmpty() && normA.equals(normB);
    }

    @Override
    public boolean areJobTitlesEquivalent(String titleA, String titleB) {
        if (titleA == null || titleB == null) return false;
        String normA = normalizeJobTitle(titleA);
        String normB = normalizeJobTitle(titleB);
        return !normA.isEmpty() && normA.equals(normB);
    }
}

