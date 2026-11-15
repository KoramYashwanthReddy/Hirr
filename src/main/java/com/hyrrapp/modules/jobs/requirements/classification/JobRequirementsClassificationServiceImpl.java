package com.hyrrapp.modules.jobs.requirements.classification;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.requirements.JobRequirementsDto;
import com.hyrrapp.modules.jobs.requirements.JobRequirementsService;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.taxonomy.dto.SkillSearchResultDto;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Enterprise implementation of JobRequirementsClassificationService for Module 22.
 * Segregates and classifies job-specific skills, qualifications, certifications, and experience.
 * Protects canonical skill integrity and ensures classifications belong solely to job associations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobRequirementsClassificationServiceImpl implements JobRequirementsClassificationService {

    private final JobPostingRepository jobPostingRepository;
    private final JobRequirementsService jobRequirementsService;
    private final JobTaxonomyService jobTaxonomyService;
    private final JobAuthorizationService jobAuthorizationService;

    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;\\n\\r]+");

    @Override
    @Transactional(readOnly = true)
    public JobRequirementsClassificationDto resolveClassification(JobPosting job) {
        if (job == null) {
            return JobRequirementsClassificationDto.builder().build();
        }

        JobRequirementsDto canonicalReqs = jobRequirementsService.resolveRequirements(job);

        // 1. Classify Required Skills
        List<ClassifiedRequirementItemDto> requiredSkills = new ArrayList<>();
        Set<String> seenRequired = new HashSet<>();
        if (canonicalReqs.getRequiredSkills() != null) {
            for (String rawSkill : canonicalReqs.getRequiredSkills()) {
                String trimmed = rawSkill.trim();
                String norm = trimmed.toLowerCase();
                if (!norm.isBlank() && !seenRequired.contains(norm)) {
                    seenRequired.add(norm);
                    requiredSkills.add(buildClassifiedSkillItem(trimmed, RequirementClassification.REQUIRED));
                }
            }
        }

        // 2. Classify Preferred Skills
        List<ClassifiedRequirementItemDto> preferredSkills = new ArrayList<>();
        Set<String> seenPreferred = new HashSet<>();
        if (canonicalReqs.getPreferredSkills() != null) {
            for (String rawSkill : canonicalReqs.getPreferredSkills()) {
                String trimmed = rawSkill.trim();
                String norm = trimmed.toLowerCase();
                // Prevent duplicate cross-classification: if already required, skip or resolve to required
                if (!norm.isBlank() && !seenRequired.contains(norm) && !seenPreferred.contains(norm)) {
                    seenPreferred.add(norm);
                    preferredSkills.add(buildClassifiedSkillItem(trimmed, RequirementClassification.PREFERRED));
                }
            }
        }

        // 3. Classify Qualifications
        List<ClassifiedRequirementItemDto> requiredQuals = new ArrayList<>();
        List<ClassifiedRequirementItemDto> preferredQuals = new ArrayList<>();

        if (canonicalReqs.getStructuredQualifications() != null) {
            canonicalReqs.getStructuredQualifications().forEach(q -> {
                RequirementClassification classification = Boolean.TRUE.equals(q.getIsMandatory())
                        ? RequirementClassification.REQUIRED
                        : RequirementClassification.PREFERRED;

                ClassifiedRequirementItemDto item = ClassifiedRequirementItemDto.builder()
                        .name(q.getDegree())
                        .canonicalName(q.getDegree())
                        .classification(classification)
                        .level(q.getLevel() != null ? q.getLevel().name() : "NOT_SPECIFIED")
                        .build();

                if (classification == RequirementClassification.REQUIRED) {
                    requiredQuals.add(item);
                } else {
                    preferredQuals.add(item);
                }
            });
        }

        // 4. Classify Certifications
        List<ClassifiedRequirementItemDto> requiredCerts = new ArrayList<>();
        List<ClassifiedRequirementItemDto> preferredCerts = new ArrayList<>();

        if (canonicalReqs.getStructuredCertifications() != null) {
            canonicalReqs.getStructuredCertifications().forEach(c -> {
                RequirementClassification classification = Boolean.TRUE.equals(c.getIsMandatory())
                        ? RequirementClassification.REQUIRED
                        : RequirementClassification.PREFERRED;

                ClassifiedRequirementItemDto item = ClassifiedRequirementItemDto.builder()
                        .name(c.getName())
                        .canonicalName(c.getName())
                        .classification(classification)
                        .build();

                if (classification == RequirementClassification.REQUIRED) {
                    requiredCerts.add(item);
                } else {
                    preferredCerts.add(item);
                }
            });
        }

        // 5. Summary statistics
        int reqCount = requiredSkills.size() + requiredQuals.size() + requiredCerts.size();
        int prefCount = preferredSkills.size() + preferredQuals.size() + preferredCerts.size();
        int totalCount = reqCount + prefCount;

        return JobRequirementsClassificationDto.builder()
                .jobId(job.getId())
                .requiredSkills(requiredSkills)
                .preferredSkills(preferredSkills)
                .minExperienceYears(canonicalReqs.getMinExperienceYears())
                .maxExperienceYears(canonicalReqs.getMaxExperienceYears())
                .preferredExperienceYears(job.getMinExperienceYears() != null ? job.getMinExperienceYears() + 1 : null)
                .isFresherEligible(canonicalReqs.getIsFresherEligible())
                .experienceRangeFormatted(canonicalReqs.getExperienceRangeFormatted())
                .requiredQualifications(requiredQuals)
                .preferredQualifications(preferredQuals)
                .requiredCertifications(requiredCerts)
                .preferredCertifications(preferredCerts)
                .totalRequirementsCount(totalCount)
                .requiredCount(reqCount)
                .preferredCount(prefCount)
                .hasUnspecifiedRequirements(false)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public JobRequirementsClassificationDto getClassificationByJobId(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));
        return resolveClassification(job);
    }

    @Override
    @Transactional
    public JobRequirementsClassificationDto updateClassification(UserPrincipal principal, Long jobId, UpdateRequirementClassificationRequest request) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        // Authorize user to manage this job
        jobAuthorizationService.checkCanEditJob(job, principal);

        validateClassification(request);

        // Deduplicate and canonicalize skills
        List<String> canonicalRequiredSkills = request.getRequiredSkills() != null
                ? deduplicateAndCanonicalizeSkills(request.getRequiredSkills())
                : parseDelimitedList(job.getRequiredSkills());

        List<String> canonicalPreferredSkills = request.getPreferredSkills() != null
                ? deduplicateAndCanonicalizeSkills(request.getPreferredSkills())
                : parseDelimitedList(job.getPreferredSkills());

        // Ensure no skill is in both required and preferred
        Set<String> requiredSet = canonicalRequiredSkills.stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        canonicalPreferredSkills = canonicalPreferredSkills.stream()
                .filter(s -> !requiredSet.contains(s.toLowerCase()))
                .collect(Collectors.toList());

        // Update JobPosting fields
        job.setRequiredSkills(String.join(", ", canonicalRequiredSkills));
        job.setPreferredSkills(String.join(", ", canonicalPreferredSkills));
        job.setSkills(job.getRequiredSkills()); // Maintain legacy fallback

        if (request.getRequiredQualifications() != null) {
            job.setRequiredQualifications(String.join(", ", request.getRequiredQualifications()));
            if (!request.getRequiredQualifications().isEmpty()) {
                job.setEducationRequirement(request.getRequiredQualifications().get(0));
            }
        }
        if (request.getPreferredQualifications() != null) {
            job.setPreferredQualifications(String.join(", ", request.getPreferredQualifications()));
        }

        if (request.getRequiredCertifications() != null || request.getPreferredCertifications() != null) {
            List<String> allCerts = new ArrayList<>();
            if (request.getRequiredCertifications() != null) {
                allCerts.addAll(request.getRequiredCertifications().stream().map(c -> c + " (Required)").collect(Collectors.toList()));
            }
            if (request.getPreferredCertifications() != null) {
                allCerts.addAll(request.getPreferredCertifications().stream().map(c -> c + " (Preferred)").collect(Collectors.toList()));
            }
            job.setCertificationsRequirement(String.join(", ", allCerts));
        }

        if (request.getMinExperienceYears() != null) {
            job.setMinExperienceYears(request.getMinExperienceYears());
        }
        if (request.getMaxExperienceYears() != null) {
            job.setMaxExperienceYears(request.getMaxExperienceYears());
        }

        JobPosting updatedJob = jobPostingRepository.save(job);
        log.info("Updated requirement classifications for job {}: requiredSkills={}, preferredSkills={}",
                jobId, canonicalRequiredSkills.size(), canonicalPreferredSkills.size());

        return resolveClassification(updatedJob);
    }

    @Override
    public void validateClassification(UpdateRequirementClassificationRequest request) {
        if (request == null) {
            return;
        }

        Integer minExp = request.getMinExperienceYears();
        Integer maxExp = request.getMaxExperienceYears();

        if (minExp != null && minExp < 0) {
            throw new BadRequestException("Minimum experience years cannot be negative");
        }
        if (maxExp != null && maxExp < 0) {
            throw new BadRequestException("Maximum experience years cannot be negative");
        }
        if (minExp != null && maxExp != null && minExp > maxExp) {
            throw new BadRequestException("Minimum experience cannot exceed maximum experience");
        }
        if (Boolean.TRUE.equals(request.getIsFresherEligible()) && minExp != null && minExp > 0) {
            throw new BadRequestException("Job cannot be marked fresher-eligible when minimum experience exceeds 0 years");
        }
    }

    private ClassifiedRequirementItemDto buildClassifiedSkillItem(String skillName, RequirementClassification classification) {
        String canonicalName = jobTaxonomyService.resolveSkillAlias(skillName);
        if (canonicalName == null || canonicalName.isBlank()) {
            canonicalName = skillName;
        }

        Long canonicalId = null;
        String category = null;

        List<SkillSearchResultDto> search = jobTaxonomyService.searchSkills(canonicalName, 1);
        if (!search.isEmpty() && search.get(0).getCanonicalName().equalsIgnoreCase(canonicalName)) {
            canonicalId = search.get(0).getId();
            category = search.get(0).getCategory();
        }

        return ClassifiedRequirementItemDto.builder()
                .canonicalId(canonicalId)
                .name(skillName)
                .canonicalName(canonicalName)
                .classification(classification)
                .category(category)
                .build();
    }

    private List<String> deduplicateAndCanonicalizeSkills(List<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> seen = new LinkedHashSet<>();
        List<String> canonicalList = new ArrayList<>();

        for (String raw : rawSkills) {
            if (raw == null || raw.trim().isBlank()) continue;
            String canonical = jobTaxonomyService.resolveSkillAlias(raw.trim());
            String toAdd = (canonical != null && !canonical.isBlank()) ? canonical.trim() : raw.trim();
            if (seen.add(toAdd.toLowerCase())) {
                canonicalList.add(toAdd);
            }
        }

        return canonicalList;
    }

    private List<String> parseDelimitedList(String raw) {
        if (raw == null || raw.trim().isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(DELIMITER_PATTERN.split(raw))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .collect(Collectors.toList());
    }
}
