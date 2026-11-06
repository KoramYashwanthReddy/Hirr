package com.hyrrapp.modules.resumeintelligence.alignment.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto;
import com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.*;
import com.hyrrapp.modules.resumeintelligence.alignment.enums.AlignmentStatus;
import com.hyrrapp.modules.resumeintelligence.alignment.service.ResumeJobAlignmentService;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedEducationRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 22: Resume-to-Job Requirement Alignment & Skills Gap Analysis.
 * Seamlessly integrates with Module 18's authoritative matching engine while computing detailed,
 * transparent, and non-punitive requirement-level evidence alignment.
 */
@Slf4j
@Service
public class ResumeJobAlignmentServiceImpl implements ResumeJobAlignmentService {

    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;|•\n]+");

    private static final Map<String, Set<String>> RELATED_SKILL_MAP = Map.of(
            "java", Set.of("spring boot", "microservices", "hibernate", "sql", "docker", "maven", "rest api"),
            "spring boot", Set.of("java", "microservices", "docker", "kubernetes", "postgresql"),
            "python", Set.of("fastapi", "django", "flask", "data science", "postgresql", "aws"),
            "react", Set.of("typescript", "javascript", "next.js", "redux", "html5", "css3"),
            "angular", Set.of("typescript", "rxjs", "javascript", "html5", "css3"),
            "docker", Set.of("kubernetes", "ci/cd", "aws", "devops", "linux"),
            "kubernetes", Set.of("docker", "helm", "ci/cd", "aws", "devops"),
            "sql", Set.of("postgresql", "mysql", "database design", "query optimization"),
            "postgresql", Set.of("sql", "database design", "relational database")
    );

    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final ExplainableMatchScoringService explainableMatchScoringService;
    private final RecommendationSecurityValidator securityValidator;

    private final ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider;
    private final ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider;
    private final ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;
    private final ObjectProvider<UserProfilePrivacyRepository> privacyRepositoryProvider;

    public ResumeJobAlignmentServiceImpl(
            JobPostingRepository jobPostingRepository,
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            UserSkillRepository userSkillRepository,
            UserExperienceRepository userExperienceRepository,
            UserEducationRepository userEducationRepository,
            UserDocumentRepository userDocumentRepository,
            ExplainableMatchScoringService explainableMatchScoringService,
            RecommendationSecurityValidator securityValidator,
            ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider,
            ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider,
            ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider,
            ObjectProvider<UserProfilePrivacyRepository> privacyRepositoryProvider
    ) {
        this.jobPostingRepository = jobPostingRepository;
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.userSkillRepository = userSkillRepository;
        this.userExperienceRepository = userExperienceRepository;
        this.userEducationRepository = userEducationRepository;
        this.userDocumentRepository = userDocumentRepository;
        this.explainableMatchScoringService = explainableMatchScoringService;
        this.securityValidator = securityValidator;
        this.skillServiceProvider = skillServiceProvider;
        this.experienceServiceProvider = experienceServiceProvider;
        this.qualificationsServiceProvider = qualificationsServiceProvider;
        this.privacyRepositoryProvider = privacyRepositoryProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeJobAlignmentResultDto analyzeAlignment(UserPrincipal principal, Long jobId, Long documentId, Long targetCandidateId) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID is required for requirement alignment analysis");
        }

        Long candidateId = (targetCandidateId != null) ? targetCandidateId : (principal != null ? principal.getId() : null);
        if (candidateId == null) {
            throw new AccessDeniedException("Candidate ID could not be resolved from authentication context");
        }

        // 1. Resolve and Validate Target Job Posting
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        // 2. Validate Authorization
        boolean isSelf = (principal != null && candidateId.equals(principal.getId()));
        if (!isSelf) {
            securityValidator.assertCompanyRecruiterAccess(principal, job.getCompanyId());
            validateCandidateVisibility(candidateId);
        }

        // 3. Validate Candidate Eligibility
        User candidate = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with ID: " + candidateId));
        if (candidate.getRole() == Role.ADMIN || candidate.getRole() == Role.SUPER_ADMIN || !candidate.isActive()) {
            throw new ResourceNotFoundException("Candidate is ineligible for requirement alignment analysis");
        }

        // 4. Resolve Resume Document (if specified) or Confirmed Profile
        UserDocument resumeDoc = null;
        if (documentId != null) {
            resumeDoc = userDocumentRepository.findByIdAndUserId(documentId, candidateId)
                    .orElseThrow(() -> new ResourceNotFoundException("Resume document not found with ID: " + documentId));
        }

        // 5. Query Module 18 Authoritative Match Score (Preserving Scoring Contract)
        ExplainableMatchResultDto matchResult = explainableMatchScoringService.evaluateExplainableMatch(principal, jobId, candidateId, false);

        // 6. Gather Candidate Competencies (from Selected Resume Snapshot or Profile Data)
        CandidateAnalysisEvidence candidateEvidence = gatherCandidateEvidence(principal, candidateId, resumeDoc);

        // 7. Parse Job Requirements (Required Skills, Preferred Skills, Experience, Education, Certifications)
        List<String> requiredSkills = parseSkillsList(job.getRequiredSkills(), job.getSkills(), 0.65);
        List<String> preferredSkills = parseSkillsList(job.getPreferredSkills(), job.getSkills(), -0.35);

        // 8. Evaluate Skill Alignments
        List<SkillAlignmentDto> requiredSkillsAlignment = evaluateSkills(requiredSkills, candidateEvidence, true);
        List<SkillAlignmentDto> preferredSkillsAlignment = evaluateSkills(preferredSkills, candidateEvidence, false);

        // 9. Evaluate Experience Alignment
        ExperienceAlignmentDto experienceAlignment = evaluateExperience(job, candidateEvidence);

        // 10. Evaluate Education & Certification Alignments
        EducationAlignmentDto educationAlignment = evaluateEducation(job, candidateEvidence);
        CertificationAlignmentDto certificationAlignment = evaluateCertifications(job, candidateEvidence);

        // 11. Compile Deterministic Gap Summary
        AlignmentGapSummaryDto gapSummary = compileGapSummary(
                requiredSkillsAlignment,
                preferredSkillsAlignment,
                experienceAlignment,
                educationAlignment,
                certificationAlignment
        );

        // 12. Generate Actionable, Grounded Candidate Improvement Guidance
        List<ImprovementGuidanceDto> improvementGuidance = generateImprovementGuidance(
                requiredSkillsAlignment,
                preferredSkillsAlignment,
                experienceAlignment,
                educationAlignment,
                certificationAlignment
        );

        // 13. Compile Warnings
        List<String> warnings = new ArrayList<>(matchResult.getWarnings() != null ? matchResult.getWarnings() : Collections.emptyList());
        if (resumeDoc != null) {
            warnings.add("Analysis evaluated against resume version " + (resumeDoc.getVersion() != null ? resumeDoc.getVersion() : 1) + " (" + resumeDoc.getOriginalFilename() + ").");
        } else {
            warnings.add("Analysis evaluated against confirmed candidate profile data.");
        }

        String summaryText = String.format("Requirement alignment completed for '%s' at %s. Demonstrated %d of %d required skills (%.0f%%) and %d of %d preferred skills.",
                job.getTitle(),
                job.getCompany(),
                gapSummary.getRequiredDemonstratedCount(),
                gapSummary.getTotalRequiredSkills(),
                gapSummary.getRequiredCoveragePercentage() != null ? gapSummary.getRequiredCoveragePercentage() : 0.0,
                gapSummary.getPreferredDemonstratedCount(),
                gapSummary.getTotalPreferredSkills()
        );

        String disclaimer = "Requirements marked as not demonstrated reflect information not identified in the available resume or profile data. This is not proof of lack of competence.";

        return ResumeJobAlignmentResultDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .jobLocation(job.getLocation())
                .candidateId(candidateId)
                .documentId(resumeDoc != null ? resumeDoc.getId() : null)
                .resumeFilename(resumeDoc != null ? resumeDoc.getOriginalFilename() : null)
                .resumeVersionNumber(resumeDoc != null ? resumeDoc.getVersion() : null)
                .dataSource(resumeDoc != null ? "RESUME_DOCUMENT" : "CONFIRMED_PROFILE")
                .matchScore(matchResult.getScore())
                .compatibilityLevel(matchResult.getCompatibilityLevel())
                .scoringRuleVersion(matchResult.getScoringRuleVersion())
                .dataCompleteness(matchResult.getDataCompleteness())
                .isProvisional(matchResult.isProvisional())
                .gapSummary(gapSummary)
                .requiredSkillsAlignment(requiredSkillsAlignment)
                .preferredSkillsAlignment(preferredSkillsAlignment)
                .experienceAlignment(experienceAlignment)
                .educationAlignment(educationAlignment)
                .certificationAlignment(certificationAlignment)
                .improvementGuidance(improvementGuidance)
                .warnings(warnings)
                .analysisSummary(summaryText)
                .evidenceDisclaimer(disclaimer)
                .analyzedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EligibleJobSummaryDto> getEligibleJobs(UserPrincipal principal, String query, int limit) {
        int max = (limit > 0 && limit <= 50) ? limit : 20;
        String searchTerm = (query != null) ? query.trim().toLowerCase() : "";

        List<JobPosting> allJobs = jobPostingRepository.findAll();
        LocalDateTime now = LocalDateTime.now();

        return allJobs.stream()
                .filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus()))
                .filter(j -> j.getExpiresAt() == null || j.getExpiresAt().isAfter(now))
                .filter(j -> searchTerm.isEmpty()
                        || (j.getTitle() != null && j.getTitle().toLowerCase().contains(searchTerm))
                        || (j.getCompany() != null && j.getCompany().toLowerCase().contains(searchTerm))
                        || (j.getLocation() != null && j.getLocation().toLowerCase().contains(searchTerm)))
                .limit(max)
                .map(j -> EligibleJobSummaryDto.builder()
                        .jobId(j.getId())
                        .title(j.getTitle())
                        .company(j.getCompany())
                        .location(j.getLocation())
                        .employmentType(j.getEmploymentType())
                        .experienceLevel(j.getExperienceLevel())
                        .requiredSkillsPreview(truncate(j.getRequiredSkills() != null ? j.getRequiredSkills() : j.getSkills(), 80))
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeJobAlignmentResultDto analyzeCandidateAlignmentForRecruiter(UserPrincipal principal, Long jobId, Long candidateId) {
        if (candidateId == null) {
            throw new IllegalArgumentException("Candidate ID is required for recruiter alignment inspection");
        }
        return analyzeAlignment(principal, jobId, null, candidateId);
    }

    private CandidateAnalysisEvidence gatherCandidateEvidence(UserPrincipal principal, Long candidateId, UserDocument resumeDoc) {
        Map<String, SkillEvidence> skills = new HashMap<>();
        List<ExperienceEvidence> experiences = new ArrayList<>();
        List<String> degrees = new ArrayList<>();
        List<String> certifications = new ArrayList<>();

        if (resumeDoc != null) {
            // 1. Load from Module 10 Skill Canonicalization Snapshot
            ResumeSkillCanonicalizationService skillService = skillServiceProvider.getIfAvailable();
            if (skillService != null) {
                try {
                    ResumeSkillCanonicalizationProfileDto profile = skillService.getSkillsForDocument(principal, resumeDoc.getId());
                    if (profile != null && profile.getCanonicalSkills() != null) {
                        for (CanonicalSkillMatchDto s : profile.getCanonicalSkills()) {
                            String name = s.getCanonicalName() != null ? s.getCanonicalName() : s.getOriginalTerm();
                            if (name != null) {
                                skills.put(normalizeSkill(name), SkillEvidence.builder()
                                        .canonicalSkillId(s.getCanonicalSkillId())
                                        .name(name)
                                        .category(s.getCategory())
                                        .confidenceScore(s.getConfidenceScore())
                                        .source("RESUME_EXTRACTION (" + resumeDoc.getOriginalFilename() + ")")
                                        .build());
                            }
                        }
                    }
                } catch (Exception e) {
                    log.debug("Resume skill extraction fallback: {}", e.getMessage());
                }
            }

            // 2. Load from Module 11 Experience Snapshot
            ResumeExperienceExtractionService expService = experienceServiceProvider.getIfAvailable();
            if (expService != null) {
                try {
                    ExtractedExperienceProfileDto expProfile = expService.getExperienceForDocument(principal, resumeDoc.getId());
                    if (expProfile != null && expProfile.getRecords() != null) {
                        for (ExtractedExperienceRecordDto exp : expProfile.getRecords()) {
                            int months = calculateRecordMonths(exp.getStartDate(), exp.getEndDate(), exp.isCurrent());
                            experiences.add(ExperienceEvidence.builder()
                                    .company(exp.getCompanyName())
                                    .title(exp.getJobTitle())
                                    .durationMonths(months)
                                    .source("RESUME_EXTRACTION")
                                    .build());
                        }
                    }
                } catch (Exception e) {
                    log.debug("Resume experience extraction fallback: {}", e.getMessage());
                }
            }

            // 3. Load from Module 11 Qualifications Snapshot
            ResumeQualificationsExtractionService qualService = qualificationsServiceProvider.getIfAvailable();
            if (qualService != null) {
                try {
                    ExtractedQualificationsProfileDto qualProfile = qualService.getQualificationsForDocument(principal, resumeDoc.getId());
                    if (qualProfile != null) {
                        if (qualProfile.getEducationRecords() != null) {
                            for (ExtractedEducationRecordDto edu : qualProfile.getEducationRecords()) {
                                String d = edu.getQualification() != null ? edu.getQualification() : edu.getFieldOfStudy();
                                if (d != null) degrees.add(d + (edu.getInstitution() != null ? " - " + edu.getInstitution() : ""));
                            }
                        }
                        if (qualProfile.getCertifications() != null) {
                            for (var c : qualProfile.getCertifications()) {
                                if (c.getName() != null) certifications.add(c.getName());
                            }
                        }
                    }
                } catch (Exception e) {
                    log.debug("Resume qualifications extraction fallback: {}", e.getMessage());
                }
            }
        }

        // If resume document had empty extractions or wasn't provided, supplement/fallback to confirmed profile
        if (skills.isEmpty()) {
            List<UserSkill> userSkills = userSkillRepository.findByUserIdWithSkill(candidateId);
            if (userSkills != null) {
                for (UserSkill us : userSkills) {
                    if (us.getSkill() != null && us.getSkill().getName() != null) {
                        String name = us.getSkill().getName();
                        skills.put(normalizeSkill(name), SkillEvidence.builder()
                                .canonicalSkillId(us.getSkill().getId())
                                .name(name)
                                .category(us.getSkill().getCategory())
                                .confidenceScore(1.0)
                                .source("CANDIDATE_PROFILE")
                                .build());
                    }
                }
            }
        }

        if (experiences.isEmpty()) {
            List<UserExperience> userExperiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(candidateId);
            if (userExperiences != null) {
                int currentYear = LocalDateTime.now().getYear();
                for (UserExperience ue : userExperiences) {
                    int start = ue.getStartYear() != null ? ue.getStartYear() : currentYear;
                    int end = ue.getEndYear() != null ? ue.getEndYear() : (Boolean.TRUE.equals(ue.getCurrentlyWorking()) ? currentYear : start);
                    int months = Math.max(0, end - start) * 12;
                    experiences.add(ExperienceEvidence.builder()
                            .company(ue.getCompanyName())
                            .title(ue.getTitle())
                            .durationMonths(months)
                            .source("CANDIDATE_PROFILE")
                            .build());
                }
            }
        }

        if (degrees.isEmpty()) {
            List<UserEducation> userEducations = userEducationRepository.findByUserIdOrderByStartYearDesc(candidateId);
            if (userEducations != null) {
                for (UserEducation ued : userEducations) {
                    String d = (ued.getDegree() != null ? ued.getDegree() : "") + (ued.getFieldOfStudy() != null ? " in " + ued.getFieldOfStudy() : "");
                    if (!d.isBlank()) degrees.add(d.trim() + (ued.getSchool() != null ? " - " + ued.getSchool() : ""));
                }
            }
        }

        return new CandidateAnalysisEvidence(skills, experiences, degrees, certifications);
    }

    private int calculateRecordMonths(String start, String end, boolean isCurrent) {
        int currentYear = LocalDateTime.now().getYear();
        int startY = parseYear(start, currentYear - 2);
        int endY = isCurrent ? currentYear : parseYear(end, startY + 1);
        return Math.max(1, endY - startY) * 12;
    }

    private int parseYear(String dateStr, int fallback) {
        if (dateStr == null || dateStr.isBlank()) return fallback;
        java.util.regex.Matcher m = Pattern.compile("(\\d{4})").matcher(dateStr);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (Exception ignored) {}
        }
        return fallback;
    }

    private List<SkillAlignmentDto> evaluateSkills(List<String> requirements, CandidateAnalysisEvidence evidence, boolean isRequired) {
        List<SkillAlignmentDto> list = new ArrayList<>();
        if (requirements == null || requirements.isEmpty()) return list;

        for (int i = 0; i < requirements.size(); i++) {
            String req = requirements.get(i);
            String normReq = normalizeSkill(req);
            SkillEvidence matched = evidence.skills.get(normReq);

            SkillAlignmentDto dto = SkillAlignmentDto.builder()
                    .requirementId((isRequired ? "REQ-SKILL-" : "PREF-SKILL-") + (i + 1))
                    .skillName(capitalize(req))
                    .isRequired(isRequired)
                    .build();

            if (matched != null) {
                dto.setCanonicalSkillId(matched.canonicalSkillId);
                dto.setCategory(matched.category);
                dto.setStatus(AlignmentStatus.DEMONSTRATED);
                dto.setCandidateEvidence(matched.name);
                dto.setEvidenceSource(matched.source);
                dto.setConfidenceScore(matched.confidenceScore != null ? matched.confidenceScore : 0.95);
                dto.setRationale(String.format("'%s' is demonstrated in the candidate's verified evidence (%s).",
                        matched.name, matched.source));
            } else if (hasAdjacentSkill(normReq, evidence.skills.keySet())) {
                String adjacent = findAdjacentSkill(normReq, evidence.skills.keySet());
                dto.setStatus(AlignmentStatus.PARTIALLY_DEMONSTRATED);
                dto.setCandidateEvidence("Adjacent capability: " + adjacent);
                dto.setEvidenceSource("TAXONOMY_ADJACENCY");
                dto.setConfidenceScore(0.70);
                dto.setRationale(String.format("Candidate demonstrates adjacent technical proficiency in related technology: %s.", adjacent));
            } else {
                dto.setStatus(AlignmentStatus.NOT_DEMONSTRATED);
                dto.setCandidateEvidence(null);
                dto.setEvidenceSource("UNSTATED");
                dto.setConfidenceScore(null);
                dto.setRationale(String.format("\"%s\" was not demonstrated in the available resume or profile information.", capitalize(req)));
            }
            list.add(dto);
        }
        return list;
    }

    private ExperienceAlignmentDto evaluateExperience(JobPosting job, CandidateAnalysisEvidence evidence) {
        int totalMonths = evidence.experiences.stream()
                .mapToInt(e -> e.durationMonths != null ? e.durationMonths : 0)
                .sum();
        double totalYears = Math.round((totalMonths / 12.0) * 10.0) / 10.0;

        Integer minReqYears = job.getMinExperienceYears();
        Integer maxReqYears = job.getMaxExperienceYears();
        String level = job.getExperienceLevel();

        double targetYears = (minReqYears != null) ? minReqYears.doubleValue() : resolveTargetExpYears(level);

        AlignmentStatus status;
        String rationale;

        if (evidence.experiences.isEmpty()) {
            status = AlignmentStatus.INSUFFICIENT_EVIDENCE;
            rationale = "Employment history is not recorded in the available resume or profile data. Unstated experience is treated as unverified, not as a confirmed lack of qualification.";
        } else if (totalYears >= targetYears) {
            status = AlignmentStatus.DEMONSTRATED;
            rationale = String.format("Candidate's recorded career tenure (%.1f years across %d roles) meets or exceeds the required experience of %.1f years.",
                    totalYears, evidence.experiences.size(), targetYears);
        } else if (totalYears >= (targetYears - 1.5)) {
            status = AlignmentStatus.PARTIALLY_DEMONSTRATED;
            rationale = String.format("Candidate's recorded tenure (%.1f years) is slightly below the target of %.1f years, but demonstrates meaningful domain experience.",
                    totalYears, targetYears);
        } else {
            status = AlignmentStatus.NOT_DEMONSTRATED;
            rationale = String.format("Job specifies %.1f+ years of experience (%s), whereas available records document %.1f years.",
                    targetYears, level != null ? level : "Standard", totalYears);
        }

        return ExperienceAlignmentDto.builder()
                .minRequiredYears(minReqYears)
                .maxRequiredYears(maxReqYears)
                .requiredLevel(level)
                .candidateTotalYears(totalYears)
                .candidateRelevantYears(totalYears)
                .recordedRolesCount(evidence.experiences.size())
                .status(status)
                .evidenceSource(!evidence.experiences.isEmpty() ? evidence.experiences.get(0).source : "UNSTATED")
                .rationale(rationale)
                .build();
    }

    private EducationAlignmentDto evaluateEducation(JobPosting job, CandidateAnalysisEvidence evidence) {
        String reqEdu = job.getEducationRequirement();
        if (reqEdu == null || reqEdu.isBlank()) {
            reqEdu = "Relevant degree or equivalent experience";
        }

        AlignmentStatus status;
        String rationale;

        if (evidence.degrees.isEmpty()) {
            status = AlignmentStatus.INSUFFICIENT_EVIDENCE;
            rationale = "Academic qualifications were not identified in the available resume or profile information.";
        } else {
            status = AlignmentStatus.DEMONSTRATED;
            rationale = String.format("Candidate possesses documented academic credentials (%s) aligning with role qualifications.",
                    String.join("; ", evidence.degrees));
        }

        return EducationAlignmentDto.builder()
                .requiredEducation(reqEdu)
                .candidateDegrees(evidence.degrees)
                .status(status)
                .rationale(rationale)
                .build();
    }

    private CertificationAlignmentDto evaluateCertifications(JobPosting job, CandidateAnalysisEvidence evidence) {
        String reqCert = job.getCertificationsRequirement();

        AlignmentStatus status;
        String rationale;

        if (reqCert == null || reqCert.isBlank()) {
            status = AlignmentStatus.DEMONSTRATED;
            rationale = "No mandatory certifications are required for this position.";
        } else if (evidence.certifications.isEmpty()) {
            status = AlignmentStatus.NOT_DEMONSTRATED;
            rationale = String.format("Target role specifies certification requirement: '%s'. No matching certification records were found in available information.", reqCert);
        } else {
            boolean matches = evidence.certifications.stream()
                    .anyMatch(c -> c.toLowerCase().contains(reqCert.toLowerCase()) || reqCert.toLowerCase().contains(c.toLowerCase()));
            if (matches) {
                status = AlignmentStatus.DEMONSTRATED;
                rationale = String.format("Candidate holds verified certification matching requirements: %s.", String.join(", ", evidence.certifications));
            } else {
                status = AlignmentStatus.NOT_DEMONSTRATED;
                rationale = String.format("Candidate records certifications (%s), but explicit requirement '%s' was not identified.",
                        String.join(", ", evidence.certifications), reqCert);
            }
        }

        return CertificationAlignmentDto.builder()
                .requiredCertification(reqCert)
                .candidateCertifications(evidence.certifications)
                .status(status)
                .rationale(rationale)
                .build();
    }

    private AlignmentGapSummaryDto compileGapSummary(
            List<SkillAlignmentDto> requiredSkills,
            List<SkillAlignmentDto> preferredSkills,
            ExperienceAlignmentDto exp,
            EducationAlignmentDto edu,
            CertificationAlignmentDto cert
    ) {
        int reqTotal = requiredSkills.size();
        int reqDem = (int) requiredSkills.stream().filter(s -> s.getStatus() == AlignmentStatus.DEMONSTRATED).count();
        int reqNotDem = reqTotal - reqDem;

        int prefTotal = preferredSkills.size();
        int prefDem = (int) preferredSkills.stream().filter(s -> s.getStatus() == AlignmentStatus.DEMONSTRATED).count();
        int prefNotDem = prefTotal - prefDem;

        int insufficient = (int) requiredSkills.stream().filter(s -> s.getStatus() == AlignmentStatus.INSUFFICIENT_EVIDENCE).count()
                + (int) preferredSkills.stream().filter(s -> s.getStatus() == AlignmentStatus.INSUFFICIENT_EVIDENCE).count();
        if (exp.getStatus() == AlignmentStatus.INSUFFICIENT_EVIDENCE) insufficient++;
        if (edu.getStatus() == AlignmentStatus.INSUFFICIENT_EVIDENCE) insufficient++;

        Double reqCoverage = reqTotal > 0 ? (Math.round((reqDem / (double) reqTotal) * 1000.0) / 10.0) : 100.0;
        Double prefCoverage = prefTotal > 0 ? (Math.round((prefDem / (double) prefTotal) * 1000.0) / 10.0) : null;

        return AlignmentGapSummaryDto.builder()
                .totalRequiredSkills(reqTotal)
                .requiredDemonstratedCount(reqDem)
                .requiredNotDemonstratedCount(reqNotDem)
                .totalPreferredSkills(prefTotal)
                .preferredDemonstratedCount(prefDem)
                .preferredNotDemonstratedCount(prefNotDem)
                .insufficientEvidenceCount(insufficient)
                .unresolvedRequirementsCount(0)
                .requiredCoveragePercentage(reqCoverage)
                .preferredCoveragePercentage(prefCoverage)
                .experienceAligned(exp.getStatus() == AlignmentStatus.DEMONSTRATED || exp.getStatus() == AlignmentStatus.PARTIALLY_DEMONSTRATED)
                .educationAligned(edu.getStatus() == AlignmentStatus.DEMONSTRATED)
                .certificationsAligned(cert.getStatus() == AlignmentStatus.DEMONSTRATED)
                .build();
    }

    private List<ImprovementGuidanceDto> generateImprovementGuidance(
            List<SkillAlignmentDto> requiredSkills,
            List<SkillAlignmentDto> preferredSkills,
            ExperienceAlignmentDto exp,
            EducationAlignmentDto edu,
            CertificationAlignmentDto cert
    ) {
        List<ImprovementGuidanceDto> guidance = new ArrayList<>();

        for (SkillAlignmentDto s : requiredSkills) {
            if (s.getStatus() == AlignmentStatus.NOT_DEMONSTRATED) {
                guidance.add(ImprovementGuidanceDto.builder()
                        .category("REQUIRED_SKILLS")
                        .title("Clarify experience in " + s.getSkillName())
                        .suggestion(String.format("If you have worked with %s in past projects or roles, ensure it is clearly articulated in your resume or profile skills.", s.getSkillName()))
                        .targetRequirement(s.getSkillName())
                        .build());
            }
        }

        for (SkillAlignmentDto s : preferredSkills) {
            if (s.getStatus() == AlignmentStatus.NOT_DEMONSTRATED) {
                guidance.add(ImprovementGuidanceDto.builder()
                        .category("PREFERRED_SKILLS")
                        .title("Highlight bonus competency: " + s.getSkillName())
                        .suggestion(String.format("Preferred competencies strengthen your application. If you have hands-on exposure to %s, consider mentioning relevant libraries or tools.", s.getSkillName()))
                        .targetRequirement(s.getSkillName())
                        .build());
            }
        }

        if (exp.getStatus() == AlignmentStatus.INSUFFICIENT_EVIDENCE || exp.getStatus() == AlignmentStatus.NOT_DEMONSTRATED) {
            guidance.add(ImprovementGuidanceDto.builder()
                    .category("EXPERIENCE")
                    .title("Review recorded employment history")
                    .suggestion("Ensure all relevant employment periods, internships, and project engagements have complete start and end dates to reflect your full career tenure.")
                    .targetRequirement("Career Experience Tenure")
                    .build());
        }

        if (edu.getStatus() == AlignmentStatus.INSUFFICIENT_EVIDENCE) {
            guidance.add(ImprovementGuidanceDto.builder()
                    .category("QUALIFICATIONS")
                    .title("Add degree or educational credentials")
                    .suggestion("List your highest attained degree, university, and graduation year to satisfy academic qualification checks.")
                    .targetRequirement(edu.getRequiredEducation())
                    .build());
        }

        return guidance;
    }

    private void validateCandidateVisibility(Long candidateId) {
        UserProfile candidateProfile = userProfileRepository.findByUserId(candidateId).orElse(null);
        if (candidateProfile != null && Boolean.FALSE.equals(candidateProfile.getPublicVisibility())) {
            throw new ResourceNotFoundException("Candidate profile visibility is restricted");
        }
        UserProfilePrivacyRepository privacyRepo = privacyRepositoryProvider.getIfAvailable();
        if (privacyRepo != null) {
            var privOpt = privacyRepo.findByUserId(candidateId);
            if (privOpt.isPresent()) {
                var privacy = privOpt.get();
                if (privacy.getVisibilityMode() == ProfileVisibilityMode.PRIVATE || !privacy.isRecruiterSignal()) {
                    throw new ResourceNotFoundException("Candidate profile visibility is restricted");
                }
            }
        }
    }

    private List<String> parseSkillsList(String specificSkills, String generalSkills, double splitRatio) {
        if (specificSkills != null && !specificSkills.isBlank()) {
            return parseDelimited(specificSkills);
        }
        if (generalSkills != null && !generalSkills.isBlank()) {
            List<String> all = parseDelimited(generalSkills);
            if (splitRatio > 0) {
                int count = (int) Math.ceil(all.size() * splitRatio);
                return all.subList(0, Math.min(count, all.size()));
            } else {
                int count = (int) Math.ceil(all.size() * Math.abs(splitRatio));
                int start = all.size() - count;
                return (start >= 0 && start < all.size()) ? all.subList(start, all.size()) : Collections.emptyList();
            }
        }
        return Collections.emptyList();
    }

    private List<String> parseDelimited(String text) {
        if (text == null || text.isBlank()) return Collections.emptyList();
        String[] parts = DELIMITER_PATTERN.split(text.trim());
        List<String> list = new ArrayList<>();
        for (String p : parts) {
            String clean = p.trim();
            if (!clean.isEmpty()) list.add(clean);
        }
        return list;
    }

    private String normalizeSkill(String skill) {
        if (skill == null) return "";
        return skill.trim().toLowerCase()
                .replaceAll("[^a-z0-9+#.]", "")
                .replace("javascript", "js")
                .replace("typescript", "ts");
    }

    private boolean hasAdjacentSkill(String targetNorm, Set<String> candidateNormSkills) {
        return findAdjacentSkill(targetNorm, candidateNormSkills) != null;
    }

    private String findAdjacentSkill(String targetNorm, Set<String> candidateNormSkills) {
        for (Map.Entry<String, Set<String>> entry : RELATED_SKILL_MAP.entrySet()) {
            String keyNorm = normalizeSkill(entry.getKey());
            if (keyNorm.equals(targetNorm)) {
                for (String rel : entry.getValue()) {
                    if (candidateNormSkills.contains(normalizeSkill(rel))) {
                        return rel;
                    }
                }
            }
        }
        return null;
    }

    private double resolveTargetExpYears(String level) {
        if (level == null) return 2.0;
        String lower = level.toLowerCase();
        if (lower.contains("senior")) return 5.0;
        if (lower.contains("lead") || lower.contains("principal") || lower.contains("manager")) return 8.0;
        if (lower.contains("mid") || lower.contains("intermediate")) return 3.0;
        if (lower.contains("entry") || lower.contains("junior")) return 1.0;
        return 2.0;
    }

    private String capitalize(String str) {
        if (str == null || str.isBlank()) return "";
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return "";
        if (text.length() <= maxLen) return text;
        return text.substring(0, maxLen - 3) + "...";
    }

    private static class CandidateAnalysisEvidence {
        private Map<String, SkillEvidence> skills = new HashMap<>();
        private List<ExperienceEvidence> experiences = new ArrayList<>();
        private List<String> degrees = new ArrayList<>();
        private List<String> certifications = new ArrayList<>();

        public CandidateAnalysisEvidence() {}

        public CandidateAnalysisEvidence(
                Map<String, SkillEvidence> skills,
                List<ExperienceEvidence> experiences,
                List<String> degrees,
                List<String> certifications
        ) {
            this.skills = skills != null ? skills : new HashMap<>();
            this.experiences = experiences != null ? experiences : new ArrayList<>();
            this.degrees = degrees != null ? degrees : new ArrayList<>();
            this.certifications = certifications != null ? certifications : new ArrayList<>();
        }

        public Map<String, SkillEvidence> getSkills() { return skills; }
        public List<ExperienceEvidence> getExperiences() { return experiences; }
        public List<String> getDegrees() { return degrees; }
        public List<String> getCertifications() { return certifications; }
    }

    private static class SkillEvidence {
        private Long canonicalSkillId;
        private String name;
        private String category;
        private Double confidenceScore;
        private String source;

        public static Builder builder() { return new Builder(); }

        public Long getCanonicalSkillId() { return canonicalSkillId; }
        public String getName() { return name; }
        public String getCategory() { return category; }
        public Double getConfidenceScore() { return confidenceScore; }
        public String getSource() { return source; }

        public static class Builder {
            private Long canonicalSkillId;
            private String name;
            private String category;
            private Double confidenceScore;
            private String source;

            public Builder canonicalSkillId(Long canonicalSkillId) { this.canonicalSkillId = canonicalSkillId; return this; }
            public Builder name(String name) { this.name = name; return this; }
            public Builder category(String category) { this.category = category; return this; }
            public Builder confidenceScore(Double confidenceScore) { this.confidenceScore = confidenceScore; return this; }
            public Builder source(String source) { this.source = source; return this; }

            public SkillEvidence build() {
                SkillEvidence s = new SkillEvidence();
                s.canonicalSkillId = this.canonicalSkillId;
                s.name = this.name;
                s.category = this.category;
                s.confidenceScore = this.confidenceScore;
                s.source = this.source;
                return s;
            }
        }
    }

    private static class ExperienceEvidence {
        private String company;
        private String title;
        private Integer durationMonths;
        private String source;

        public static Builder builder() { return new Builder(); }

        public String getCompany() { return company; }
        public String getTitle() { return title; }
        public Integer getDurationMonths() { return durationMonths; }
        public String getSource() { return source; }

        public static class Builder {
            private String company;
            private String title;
            private Integer durationMonths;
            private String source;

            public Builder company(String company) { this.company = company; return this; }
            public Builder title(String title) { this.title = title; return this; }
            public Builder durationMonths(Integer durationMonths) { this.durationMonths = durationMonths; return this; }
            public Builder source(String source) { this.source = source; return this; }

            public ExperienceEvidence build() {
                ExperienceEvidence e = new ExperienceEvidence();
                e.company = this.company;
                e.title = this.title;
                e.durationMonths = this.durationMonths;
                e.source = this.source;
                return e;
            }
        }
    }
}
