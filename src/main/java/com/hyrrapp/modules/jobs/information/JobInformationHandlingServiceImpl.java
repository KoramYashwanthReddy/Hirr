package com.hyrrapp.modules.jobs.information;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

/**
 * Enterprise implementation of JobInformationHandlingService for Module 19.
 * Evaluates explicit information states (Provided, Missing, Undisclosed, Unknown,
 * Unverified, Verified, Conflicting, Not Applicable), prevents misleading defaults,
 * and maintains truthful verification boundaries without leaking internal moderation records.
 */
@Slf4j
@Service
public class JobInformationHandlingServiceImpl implements JobInformationHandlingService {

    public static final String POLICY_VERSION = "v19.0-information-handling";

    @Override
    public JobInformationHandlingDto evaluateInformationHandling(JobPosting job, boolean isRecruiterOrAdmin) {
        if (job == null) {
            return JobInformationHandlingDto.builder()
                    .hasConflictingInformation(false)
                    .missingFieldsCount(0)
                    .undisclosedFieldsCount(0)
                    .verifiedFieldsCount(0)
                    .unverifiedFieldsCount(0)
                    .candidateNotice("Job information is unavailable.")
                    .policyVersion(POLICY_VERSION)
                    .build();
        }

        Map<String, FieldInformationStateDto> fieldMap = new LinkedHashMap<>();
        List<JobInformationConflictDto> conflicts = detectConflicts(job);
        boolean hasConflicts = !conflicts.isEmpty();

        int missingCount = 0;
        int undisclosedCount = 0;
        int verifiedCount = 0;
        int unverifiedCount = 0;

        // 1. Salary & Compensation
        FieldInformationStateDto salaryField = evaluateSalary(job, isRecruiterOrAdmin, conflicts);
        fieldMap.put("salary", salaryField);
        if (salaryField.getState() == InformationState.MISSING) missingCount++;
        else if (salaryField.getState() == InformationState.UNDISCLOSED) undisclosedCount++;
        else if (Boolean.TRUE.equals(salaryField.getIsVerified())) verifiedCount++;
        else unverifiedCount++;

        // 2. Experience Requirements
        FieldInformationStateDto expField = evaluateExperience(job, conflicts);
        fieldMap.put("experience", expField);
        if (expField.getState() == InformationState.MISSING) missingCount++;
        else if (expField.getState() == InformationState.CONFLICTING) { /* counted in conflicts */ }
        else unverifiedCount++;

        // 3. Employment Type
        FieldInformationStateDto empTypeField = evaluateEmploymentType(job);
        fieldMap.put("employmentType", empTypeField);
        if (empTypeField.getState() == InformationState.MISSING) missingCount++;
        else unverifiedCount++;

        // 4. Work Mode & Location
        FieldInformationStateDto workModeField = evaluateWorkMode(job, conflicts);
        fieldMap.put("workMode", workModeField);
        if (workModeField.getState() == InformationState.MISSING) missingCount++;
        else unverifiedCount++;

        // 5. Benefits
        FieldInformationStateDto benefitsField = evaluateBenefits(job);
        fieldMap.put("benefits", benefitsField);
        if (benefitsField.getState() == InformationState.MISSING) missingCount++;
        else unverifiedCount++;

        // 6. Educational Qualifications
        FieldInformationStateDto qualsField = evaluateQualifications(job);
        fieldMap.put("qualifications", qualsField);
        if (qualsField.getState() == InformationState.MISSING) missingCount++;
        else unverifiedCount++;

        // 7. Skills
        FieldInformationStateDto skillsField = evaluateSkills(job);
        fieldMap.put("skills", skillsField);
        if (skillsField.getState() == InformationState.MISSING) missingCount++;
        else unverifiedCount++;

        // 8. Company Verification
        FieldInformationStateDto compVerifField = evaluateCompanyVerification(job);
        fieldMap.put("companyVerification", compVerifField);
        if (Boolean.TRUE.equals(compVerifField.getIsVerified())) verifiedCount++;
        else unverifiedCount++;

        // Candidate notice: truthful and objective without leaking moderation notes
        String candidateNotice;
        if (hasConflicts) {
            candidateNotice = "Some job details require clarification with the hiring team.";
        } else if (undisclosedCount > 0) {
            candidateNotice = "Certain compensation details are confidential and available upon interview.";
        } else if (missingCount > 3) {
            candidateNotice = "Preliminary job overview; additional details may be requested from the recruiter.";
        } else {
            candidateNotice = "Standard job information provided as published by the employer.";
        }

        // Recruiter action items (only populated when actionable gaps or conflicts exist)
        List<String> recruiterActions = new ArrayList<>();
        if (isRecruiterOrAdmin) {
            for (JobInformationConflictDto c : conflicts) {
                recruiterActions.add("Conflict [" + c.getConflictCode() + "]: " + c.getDescription());
            }
            if (salaryField.getState() == InformationState.MISSING) {
                recruiterActions.add("Add structured salary range or explicitly mark compensation as undisclosed.");
            }
            if (expField.getState() == InformationState.MISSING) {
                recruiterActions.add("Specify minimum and maximum required experience years.");
            }
            if (workModeField.getState() == InformationState.MISSING) {
                recruiterActions.add("Specify workplace arrangement (Remote, Hybrid, On-site).");
            }
        }

        return JobInformationHandlingDto.builder()
                .jobId(job.getId())
                .fields(fieldMap)
                .conflicts(conflicts)
                .hasConflictingInformation(hasConflicts)
                .missingFieldsCount(missingCount)
                .undisclosedFieldsCount(undisclosedCount)
                .verifiedFieldsCount(verifiedCount)
                .unverifiedFieldsCount(unverifiedCount)
                .candidateNotice(candidateNotice)
                .recruiterActionItems(recruiterActions)
                .policyVersion(POLICY_VERSION)
                .build();
    }

    @Override
    public List<JobInformationConflictDto> detectConflicts(JobPosting job) {
        List<JobInformationConflictDto> conflicts = new ArrayList<>();
        if (job == null) return conflicts;

        // 1. Experience bound inversion: min > max
        if (job.getMinExperienceYears() != null && job.getMaxExperienceYears() != null) {
            if (job.getMinExperienceYears() > job.getMaxExperienceYears()) {
                conflicts.add(JobInformationConflictDto.builder()
                        .conflictCode("EXPERIENCE_BOUND_INVERSION")
                        .affectedFields(List.of("minExperienceYears", "maxExperienceYears"))
                        .severity("HIGH")
                        .description("Minimum experience (" + job.getMinExperienceYears() + " yrs) exceeds maximum experience (" + job.getMaxExperienceYears() + " yrs).")
                        .isConfirmed(true)
                        .isResolved(false)
                        .build());
            }
        }

        // 2. Fresher vs experience contradiction
        if (job.getMinExperienceYears() != null && job.getMinExperienceYears() > 0) {
            String title = job.getTitle() != null ? job.getTitle().toLowerCase() : "";
            String expLevel = job.getExperienceLevel() != null ? job.getExperienceLevel().toLowerCase() : "";
            if (title.contains("fresher") || expLevel.contains("fresher")) {
                conflicts.add(JobInformationConflictDto.builder()
                        .conflictCode("FRESHER_EXPERIENCE_CONTRADICTION")
                        .affectedFields(List.of("minExperienceYears", "title", "experienceLevel"))
                        .severity("HIGH")
                        .description("Requisition indicates fresher eligibility but specifies minimum experience of " + job.getMinExperienceYears() + " yrs.")
                        .isConfirmed(true)
                        .isResolved(false)
                        .build());
            }
        }

        // 3. Compensation bound inversion: min > max
        if (job.getSalaryMin() != null && job.getSalaryMax() != null) {
            if (job.getSalaryMin().compareTo(job.getSalaryMax()) > 0) {
                conflicts.add(JobInformationConflictDto.builder()
                        .conflictCode("COMPENSATION_BOUND_INVERSION")
                        .affectedFields(List.of("salaryMin", "salaryMax"))
                        .severity("HIGH")
                        .description("Minimum salary (" + job.getSalaryMin() + ") exceeds maximum salary (" + job.getSalaryMax() + ").")
                        .isConfirmed(true)
                        .isResolved(false)
                        .build());
            }
        }

        // 4. On-site workplace without physical location or contradictory remote location
        String wm = job.getWorkMode() != null ? job.getWorkMode().trim().toUpperCase() : "";
        if ("ONSITE".equals(wm) || "ON-SITE".equals(wm)) {
            if (job.getLocation() == null || job.getLocation().trim().isEmpty() || job.getLocation().toLowerCase().contains("remote")) {
                conflicts.add(JobInformationConflictDto.builder()
                        .conflictCode("ONSITE_LOCATION_MISSING_OR_REMOTE")
                        .affectedFields(List.of("workMode", "location"))
                        .severity("MEDIUM")
                        .description("On-site workplace arrangement specified without a valid physical location.")
                        .isConfirmed(true)
                        .isResolved(false)
                        .build());
            }
        }

        return conflicts;
    }

    @Override
    public void handleFieldChanges(JobPosting existingJob, JobPosting incomingChanges) {
        if (existingJob == null || incomingChanges == null) return;

        // If core company attribution changes, existing company verification is invalidated
        if (incomingChanges.getCompanyId() != null && !incomingChanges.getCompanyId().equals(existingJob.getCompanyId())) {
            log.info("Company change detected for job id={}. Invalidating previous company verification.", existingJob.getId());
            existingJob.setIsCompanyVerified(false);
        }

        // If salary values are modified, update disclosure state appropriately
        if (incomingChanges.getSalaryMin() != null || incomingChanges.getSalaryMax() != null) {
            if (Boolean.FALSE.equals(existingJob.getIsSalaryDisclosed()) && incomingChanges.getIsSalaryDisclosed() == null) {
                log.info("Salary modified on job id={} with existing confidential status; preserving undisclosed preference.", existingJob.getId());
            }
        }
    }

    private FieldInformationStateDto evaluateSalary(JobPosting job, boolean isRecruiterOrAdmin, List<JobInformationConflictDto> conflicts) {
        boolean hasSalaryConflict = conflicts.stream().anyMatch(c -> c.getAffectedFields().contains("salaryMin"));
        if (hasSalaryConflict) {
            return FieldInformationStateDto.builder()
                    .fieldName("salary")
                    .state(InformationState.CONFLICTING)
                    .displayValue("Conflicting salary range")
                    .isVerified(false)
                    .isConflicting(true)
                    .conflictReason("Minimum salary exceeds maximum salary.")
                    .candidateGuidance("Salary information is being clarified by the employer.")
                    .build();
        }

        if (Boolean.FALSE.equals(job.getIsSalaryDisclosed())) {
            return FieldInformationStateDto.builder()
                    .fieldName("salary")
                    .state(InformationState.UNDISCLOSED)
                    .displayValue("Salary not disclosed by employer")
                    .isVerified(false)
                    .isConflicting(false)
                    .candidateGuidance("The employer has chosen not to publish compensation publicly.")
                    .build();
        }

        if (job.getSalaryMin() != null || job.getSalaryMax() != null) {
            String formatted = job.getFormattedSalary(isRecruiterOrAdmin);
            return FieldInformationStateDto.builder()
                    .fieldName("salary")
                    .state(InformationState.PROVIDED)
                    .displayValue(formatted != null ? formatted : "Competitive")
                    .isVerified(false)
                    .isConflicting(false)
                    .candidateGuidance("Base compensation disclosed by employer.")
                    .build();
        }

        return FieldInformationStateDto.builder()
                .fieldName("salary")
                .state(InformationState.MISSING)
                .displayValue("Salary not provided")
                .isVerified(false)
                .isConflicting(false)
                .candidateGuidance("Compensation details have not been provided for this role.")
                .build();
    }

    private FieldInformationStateDto evaluateExperience(JobPosting job, List<JobInformationConflictDto> conflicts) {
        boolean hasExpConflict = conflicts.stream().anyMatch(c -> c.getAffectedFields().contains("minExperienceYears"));
        if (hasExpConflict) {
            return FieldInformationStateDto.builder()
                    .fieldName("experience")
                    .state(InformationState.CONFLICTING)
                    .displayValue("Conflicting experience requirement")
                    .isVerified(false)
                    .isConflicting(true)
                    .conflictReason("Contradictory experience requirements detected.")
                    .candidateGuidance("Experience requirements require employer clarification.")
                    .build();
        }

        if (job.getMinExperienceYears() != null || job.getMaxExperienceYears() != null || (job.getExperienceLevel() != null && !job.getExperienceLevel().isBlank())) {
            String formatted = job.getFormattedExperienceRange();
            return FieldInformationStateDto.builder()
                    .fieldName("experience")
                    .state(InformationState.PROVIDED)
                    .displayValue(formatted != null ? formatted : "Experience specified")
                    .isVerified(false)
                    .isConflicting(false)
                    .candidateGuidance("Minimum qualifications and experience stated by employer.")
                    .build();
        }

        return FieldInformationStateDto.builder()
                .fieldName("experience")
                .state(InformationState.MISSING)
                .displayValue("Experience not specified")
                .isVerified(false)
                .isConflicting(false)
                .candidateGuidance("The employer has not specified an experience requirement.")
                .build();
    }

    private FieldInformationStateDto evaluateEmploymentType(JobPosting job) {
        if (job.getEmploymentType() != null && !job.getEmploymentType().isBlank()) {
            return FieldInformationStateDto.builder()
                    .fieldName("employmentType")
                    .state(InformationState.PROVIDED)
                    .displayValue(job.getEmploymentType())
                    .isVerified(false)
                    .isConflicting(false)
                    .build();
        }
        return FieldInformationStateDto.builder()
                .fieldName("employmentType")
                .state(InformationState.MISSING)
                .displayValue("Employment type not specified")
                .isVerified(false)
                .isConflicting(false)
                .build();
    }

    private FieldInformationStateDto evaluateWorkMode(JobPosting job, List<JobInformationConflictDto> conflicts) {
        boolean hasWpConflict = conflicts.stream().anyMatch(c -> c.getAffectedFields().contains("workplaceType") || c.getAffectedFields().contains("workMode"));
        if (hasWpConflict) {
            return FieldInformationStateDto.builder()
                    .fieldName("workMode")
                    .state(InformationState.CONFLICTING)
                    .displayValue("Conflicting workplace arrangement")
                    .isVerified(false)
                    .isConflicting(true)
                    .conflictReason("On-site workplace arrangement specified without physical location.")
                    .candidateGuidance("Workplace details require clarification.")
                    .build();
        }

        if (job.getWorkplaceType() != null && !job.getWorkplaceType().isBlank()) {
            return FieldInformationStateDto.builder()
                    .fieldName("workMode")
                    .state(InformationState.PROVIDED)
                    .displayValue(job.getWorkplaceType())
                    .isVerified(false)
                    .isConflicting(false)
                    .build();
        }
        return FieldInformationStateDto.builder()
                .fieldName("workMode")
                .state(InformationState.MISSING)
                .displayValue("Work mode not specified")
                .isVerified(false)
                .isConflicting(false)
                .build();
    }

    private FieldInformationStateDto evaluateBenefits(JobPosting job) {
        if (job.getBenefits() != null && !job.getBenefits().isBlank()) {
            return FieldInformationStateDto.builder()
                    .fieldName("benefits")
                    .state(InformationState.PROVIDED)
                    .displayValue("Benefits package provided")
                    .isVerified(false)
                    .isConflicting(false)
                    .build();
        }
        return FieldInformationStateDto.builder()
                .fieldName("benefits")
                .state(InformationState.MISSING)
                .displayValue("Benefits not provided")
                .isVerified(false)
                .isConflicting(false)
                .candidateGuidance("No specific employee benefits were listed by the employer.")
                .build();
    }

    private FieldInformationStateDto evaluateQualifications(JobPosting job) {
        if ((job.getEducationRequirement() != null && !job.getEducationRequirement().isBlank()) ||
            (job.getRequiredQualifications() != null && !job.getRequiredQualifications().isBlank())) {
            return FieldInformationStateDto.builder()
                    .fieldName("qualifications")
                    .state(InformationState.PROVIDED)
                    .displayValue("Qualifications specified")
                    .isVerified(false)
                    .isConflicting(false)
                    .build();
        }
        return FieldInformationStateDto.builder()
                .fieldName("qualifications")
                .state(InformationState.MISSING)
                .displayValue("Qualifications not specified")
                .isVerified(false)
                .isConflicting(false)
                .build();
    }

    private FieldInformationStateDto evaluateSkills(JobPosting job) {
        if ((job.getRequiredSkills() != null && !job.getRequiredSkills().isBlank()) ||
            (job.getSkills() != null && !job.getSkills().isBlank())) {
            return FieldInformationStateDto.builder()
                    .fieldName("skills")
                    .state(InformationState.PROVIDED)
                    .displayValue("Skills specified")
                    .isVerified(false)
                    .isConflicting(false)
                    .build();
        }
        return FieldInformationStateDto.builder()
                .fieldName("skills")
                .state(InformationState.MISSING)
                .displayValue("Key skills not listed")
                .isVerified(false)
                .isConflicting(false)
                .build();
    }

    private FieldInformationStateDto evaluateCompanyVerification(JobPosting job) {
        boolean isVerif = Boolean.TRUE.equals(job.getIsCompanyVerified());
        return FieldInformationStateDto.builder()
                .fieldName("companyVerification")
                .state(isVerif ? InformationState.VERIFIED : InformationState.UNVERIFIED)
                .displayValue(isVerif ? "Verified Employer" : "Employer Verification Pending")
                .isVerified(isVerif)
                .isConflicting(false)
                .candidateGuidance(isVerif ? "The publishing employer organization has completed verification." : "Employer identity verification is pending.")
                .build();
    }
}

