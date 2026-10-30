package com.hyrrapp.modules.candidate.passport.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.passport.dto.*;
import com.hyrrapp.modules.candidate.passport.entity.CandidateCoverLetter;
import com.hyrrapp.modules.candidate.passport.entity.CandidateReusableAnswer;
import com.hyrrapp.modules.candidate.passport.repository.CandidateCoverLetterRepository;
import com.hyrrapp.modules.candidate.passport.repository.CandidateReusableAnswerRepository;
import com.hyrrapp.modules.candidate.passport.service.CareerPassportService;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto;
import com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CareerPassportServiceImpl implements CareerPassportService {

    private final CandidateProfileService candidateProfileService;
    private final CandidateResumeService candidateResumeService;
    private final CandidateCoverLetterRepository coverLetterRepository;
    private final CandidateReusableAnswerRepository reusableAnswerRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final DynamicJobFormService dynamicJobFormService;

    @Override
    public CareerPassportSummaryDto getCareerPassport(UserPrincipal principal) {
        log.info("Fetching Career Passport summary for user ID: {}", principal.getId());

        CandidateProfileDto profile = candidateProfileService.getMyProfile(principal);
        ProfileCompletionResponse completeness = candidateProfileService.getMyCompleteness(principal);
        List<CandidateResumeDto> resumes = candidateResumeService.listResumes(principal);

        List<CandidateCoverLetter> coverLetters = coverLetterRepository.findByUserIdOrderByCreatedAtDesc(principal.getId());
        List<CandidateCoverLetterDto> coverLetterDtos = coverLetters.stream()
                .map(this::mapCoverLetterToDto)
                .collect(Collectors.toList());

        List<CandidateReusableAnswer> reusableAnswers = reusableAnswerRepository.findByUserIdOrderByCategoryAsc(principal.getId());
        List<CandidateReusableAnswerDto> answerDtos = reusableAnswers.stream()
                .map(this::mapReusableAnswerToDto)
                .collect(Collectors.toList());

        boolean hasDefaultResume = resumes.stream().anyMatch(r -> Boolean.TRUE.equals(r.getPrimary()));
        boolean hasDefaultCoverLetter = coverLetters.stream().anyMatch(CandidateCoverLetter::isDefault);

        LocalDateTime lastUpdated = profile.getUpdatedAt() != null ? profile.getUpdatedAt() : LocalDateTime.now();

        return CareerPassportSummaryDto.builder()
                .userId(principal.getId())
                .candidateId(profile.getCandidateId())
                .profile(profile)
                .completeness(completeness)
                .resumes(resumes)
                .coverLetters(coverLetterDtos)
                .reusableAnswers(answerDtos)
                .totalResumes(resumes.size())
                .totalCoverLetters(coverLetterDtos.size())
                .totalReusableAnswers(answerDtos.size())
                .hasDefaultResume(hasDefaultResume)
                .hasDefaultCoverLetter(hasDefaultCoverLetter)
                .visibility(profile.getVisibility() != null ? profile.getVisibility() : "PRIVATE")
                .lastUpdated(lastUpdated)
                .build();
    }

    @Override
    public CareerPassportExportDto exportCareerPassport(UserPrincipal principal) {
        log.info("Generating complete Career Passport export for candidate user ID: {}", principal.getId());

        CandidateProfileDto profile = candidateProfileService.getMyProfile(principal);
        List<CandidateResumeDto> resumes = candidateResumeService.listResumes(principal);

        List<CandidateCoverLetterDto> coverLetters = coverLetterRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()).stream()
                .map(this::mapCoverLetterToDto)
                .collect(Collectors.toList());

        List<CandidateReusableAnswerDto> reusableAnswers = reusableAnswerRepository.findByUserIdOrderByCategoryAsc(principal.getId()).stream()
                .map(this::mapReusableAnswerToDto)
                .collect(Collectors.toList());

        var applications = candidateProfileService.getMyApplications(principal);
        var privacySettings = candidateProfileService.getMyPrivacySettings(principal);

        return CareerPassportExportDto.builder()
                .userId(principal.getId())
                .exportTimestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .exportSchemaVersion("1.0.0")
                .platform("HyrrApp Enterprise Recruitment")
                .profile(profile)
                .resumes(resumes)
                .coverLetters(coverLetters)
                .reusableAnswers(reusableAnswers)
                .submittedApplications(applications)
                .privacySettings(privacySettings)
                .build();
    }

    @Override
    public List<CandidateCoverLetterDto> getCoverLetters(UserPrincipal principal) {
        return coverLetterRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()).stream()
                .map(this::mapCoverLetterToDto)
                .collect(Collectors.toList());
    }

    @Override
    public CandidateCoverLetterDto getCoverLetter(UserPrincipal principal, Long id) {
        CandidateCoverLetter letter = coverLetterRepository.findByIdAndUserId(id, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cover letter not found with id: " + id));
        return mapCoverLetterToDto(letter);
    }

    @Override
    @Transactional
    public CandidateCoverLetterDto createCoverLetter(UserPrincipal principal, CreateCoverLetterRequest request) {
        log.info("Creating cover letter for user ID: {}, title: {}", principal.getId(), request.getTitle());

        boolean shouldBeDefault = Boolean.TRUE.equals(request.getIsDefault());
        if (shouldBeDefault) {
            coverLetterRepository.clearDefaultCoverLetters(principal.getId());
        } else {
            // If user has no existing cover letters, automatically make this first one default
            long existingCount = coverLetterRepository.count();
            if (coverLetterRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()).isEmpty()) {
                shouldBeDefault = true;
            }
        }

        CandidateCoverLetter coverLetter = CandidateCoverLetter.builder()
                .userId(principal.getId())
                .title(request.getTitle().trim())
                .content(request.getContent().trim())
                .isDefault(shouldBeDefault)
                .build();

        CandidateCoverLetter saved = coverLetterRepository.save(coverLetter);
        return mapCoverLetterToDto(saved);
    }

    @Override
    @Transactional
    public CandidateCoverLetterDto updateCoverLetter(UserPrincipal principal, Long id, CreateCoverLetterRequest request) {
        log.info("Updating cover letter ID: {} for user ID: {}", id, principal.getId());

        CandidateCoverLetter letter = coverLetterRepository.findByIdAndUserId(id, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cover letter not found with id: " + id));

        if (Boolean.TRUE.equals(request.getIsDefault()) && !letter.isDefault()) {
            coverLetterRepository.clearDefaultCoverLetters(principal.getId());
            letter.setDefault(true);
        } else if (Boolean.FALSE.equals(request.getIsDefault()) && letter.isDefault()) {
            letter.setDefault(false);
        }

        letter.setTitle(request.getTitle().trim());
        letter.setContent(request.getContent().trim());

        CandidateCoverLetter updated = coverLetterRepository.save(letter);
        return mapCoverLetterToDto(updated);
    }

    @Override
    @Transactional
    public void deleteCoverLetter(UserPrincipal principal, Long id) {
        log.info("Deleting cover letter ID: {} for user ID: {}", id, principal.getId());

        CandidateCoverLetter letter = coverLetterRepository.findByIdAndUserId(id, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cover letter not found with id: " + id));

        boolean wasDefault = letter.isDefault();
        coverLetterRepository.delete(letter);

        if (wasDefault) {
            // Assign default to next available cover letter if present
            List<CandidateCoverLetter> remaining = coverLetterRepository.findByUserIdOrderByCreatedAtDesc(principal.getId());
            if (!remaining.isEmpty()) {
                CandidateCoverLetter nextDefault = remaining.get(0);
                nextDefault.setDefault(true);
                coverLetterRepository.save(nextDefault);
            }
        }
    }

    @Override
    @Transactional
    public CandidateCoverLetterDto setDefaultCoverLetter(UserPrincipal principal, Long id) {
        log.info("Setting default cover letter ID: {} for user ID: {}", id, principal.getId());

        CandidateCoverLetter letter = coverLetterRepository.findByIdAndUserId(id, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cover letter not found with id: " + id));

        coverLetterRepository.clearDefaultCoverLetters(principal.getId());
        letter.setDefault(true);
        CandidateCoverLetter updated = coverLetterRepository.save(letter);
        return mapCoverLetterToDto(updated);
    }

    @Override
    public List<CandidateReusableAnswerDto> getReusableAnswers(UserPrincipal principal) {
        return reusableAnswerRepository.findByUserIdOrderByCategoryAsc(principal.getId()).stream()
                .map(this::mapReusableAnswerToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CandidateReusableAnswerDto saveReusableAnswer(UserPrincipal principal, SaveReusableAnswerRequest request) {
        log.info("Saving reusable answer for user ID: {}, key: {}", principal.getId(), request.getQuestionKey());

        String normalizedKey = request.getQuestionKey().trim().toLowerCase();
        Optional<CandidateReusableAnswer> existingOpt = reusableAnswerRepository.findByUserIdAndQuestionKey(principal.getId(), normalizedKey);

        CandidateReusableAnswer answer;
        if (existingOpt.isPresent()) {
            answer = existingOpt.get();
            answer.setAnswerText(request.getAnswerText().trim());
            if (request.getQuestionLabel() != null && !request.getQuestionLabel().isBlank()) {
                answer.setQuestionLabel(request.getQuestionLabel().trim());
            }
            if (request.getCategory() != null && !request.getCategory().isBlank()) {
                answer.setCategory(request.getCategory().trim().toUpperCase());
            }
        } else {
            answer = CandidateReusableAnswer.builder()
                    .userId(principal.getId())
                    .questionKey(normalizedKey)
                    .questionLabel(request.getQuestionLabel() != null ? request.getQuestionLabel().trim() : normalizedKey)
                    .answerText(request.getAnswerText().trim())
                    .category(request.getCategory() != null ? request.getCategory().trim().toUpperCase() : "GENERAL")
                    .build();
        }

        CandidateReusableAnswer saved = reusableAnswerRepository.save(answer);
        return mapReusableAnswerToDto(saved);
    }

    @Override
    @Transactional
    public void deleteReusableAnswer(UserPrincipal principal, Long id) {
        log.info("Deleting reusable answer ID: {} for user ID: {}", id, principal.getId());
        CandidateReusableAnswer answer = reusableAnswerRepository.findByIdAndUserId(id, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Reusable answer not found with id: " + id));
        reusableAnswerRepository.delete(answer);
    }

    @Override
    @Transactional
    public void deleteReusableAnswerByKey(UserPrincipal principal, String questionKey) {
        log.info("Deleting reusable answer key: {} for user ID: {}", questionKey, principal.getId());
        reusableAnswerRepository.deleteByUserIdAndQuestionKey(principal.getId(), questionKey.trim().toLowerCase());
    }

    @Override
    public ApplicationPrefillKitDto generateApplicationPrefillKit(UserPrincipal principal, Long jobId) {
        log.info("Generating Application Prefill Kit for user ID: {} and Job ID: {}", principal.getId(), jobId);

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        CandidateProfileDto profile = candidateProfileService.getMyProfile(principal);
        List<CandidateResumeDto> allResumes = candidateResumeService.listResumes(principal);

        List<CandidateResumeDto> availableResumes = allResumes.stream()
                .filter(r -> Boolean.TRUE.equals(r.getActive()))
                .collect(Collectors.toList());

        Long selectedResumeId = availableResumes.stream()
                .filter(r -> Boolean.TRUE.equals(r.getPrimary()))
                .map(CandidateResumeDto::getId)
                .findFirst()
                .orElse(availableResumes.isEmpty() ? null : availableResumes.get(0).getId());

        List<CandidateCoverLetter> coverLetters = coverLetterRepository.findByUserIdOrderByCreatedAtDesc(principal.getId());
        List<CandidateCoverLetterDto> availableCoverLetters = coverLetters.stream()
                .map(this::mapCoverLetterToDto)
                .collect(Collectors.toList());

        CandidateCoverLetter defaultLetter = coverLetters.stream()
                .filter(CandidateCoverLetter::isDefault)
                .findFirst()
                .orElse(coverLetters.isEmpty() ? null : coverLetters.get(0));

        Long selectedCoverLetterId = defaultLetter != null ? defaultLetter.getId() : null;
        String selectedCoverLetterContent = defaultLetter != null ? defaultLetter.getContent() : null;

        List<CandidateReusableAnswer> savedAnswers = reusableAnswerRepository.findByUserIdOrderByCategoryAsc(principal.getId());
        Map<String, String> candidateAnswerMap = savedAnswers.stream()
                .collect(Collectors.toMap(
                        a -> a.getQuestionKey().toLowerCase(),
                        CandidateReusableAnswer::getAnswerText,
                        (existing, replacement) -> existing
                ));

        Map<String, Object> prefilledAnswers = new LinkedHashMap<>();

        // Standard profile mappings
        if (profile.getFullName() != null && !profile.getFullName().isBlank()) {
            prefilledAnswers.put("fullName", profile.getFullName());
            prefilledAnswers.put("full_name", profile.getFullName());
            prefilledAnswers.put("name", profile.getFullName());
        }
        if (profile.getEmail() != null && !profile.getEmail().isBlank()) {
            prefilledAnswers.put("email", profile.getEmail());
        }
        if (profile.getPhone() != null && !profile.getPhone().isBlank()) {
            prefilledAnswers.put("phone", profile.getPhone());
            prefilledAnswers.put("phone_number", profile.getPhone());
            prefilledAnswers.put("contact_number", profile.getPhone());
        }
        if (profile.getCity() != null && !profile.getCity().isBlank()) {
            prefilledAnswers.put("city", profile.getCity());
            prefilledAnswers.put("location", profile.getCity());
        }
        if (profile.getHeadline() != null && !profile.getHeadline().isBlank()) {
            prefilledAnswers.put("headline", profile.getHeadline());
            prefilledAnswers.put("title", profile.getHeadline());
        }
        if (profile.getCurrentJobTitle() != null && !profile.getCurrentJobTitle().isBlank()) {
            prefilledAnswers.put("currentJobTitle", profile.getCurrentJobTitle());
            prefilledAnswers.put("current_job_title", profile.getCurrentJobTitle());
        }
        if (profile.getTotalYearsOfExperience() != null) {
            prefilledAnswers.put("years_of_experience", profile.getTotalYearsOfExperience());
            prefilledAnswers.put("experience_years", profile.getTotalYearsOfExperience());
            prefilledAnswers.put("years_experience", profile.getTotalYearsOfExperience());
        }
        if (profile.getLinkedinUrl() != null && !profile.getLinkedinUrl().isBlank()) {
            prefilledAnswers.put("linkedin", profile.getLinkedinUrl());
            prefilledAnswers.put("linkedin_url", profile.getLinkedinUrl());
        }
        if (profile.getGithubUrl() != null && !profile.getGithubUrl().isBlank()) {
            prefilledAnswers.put("github", profile.getGithubUrl());
            prefilledAnswers.put("github_url", profile.getGithubUrl());
        }
        if (profile.getPortfolioUrl() != null && !profile.getPortfolioUrl().isBlank()) {
            prefilledAnswers.put("portfolio", profile.getPortfolioUrl());
            prefilledAnswers.put("portfolio_url", profile.getPortfolioUrl());
        }

        // Overlay saved reusable answers
        candidateAnswerMap.forEach(prefilledAnswers::put);

        // Analyze dynamic job form requirements if present
        Long formVersionId = null;
        List<String> missingRequiredFields = new ArrayList<>();

        try {
            JobFormVersionDto publishedVersion = dynamicJobFormService.getPublishedVersionForJob(jobId);
            if (publishedVersion != null && publishedVersion.getFields() != null) {
                formVersionId = publishedVersion.getId();
                for (JobFormFieldDto field : publishedVersion.getFields()) {
                    if (field.isRequired()) {
                        String key = field.getFieldKey();
                        Object val = prefilledAnswers.get(key);
                        if (val == null && key != null) {
                            val = prefilledAnswers.get(key.toLowerCase());
                        }
                        if (val == null || val.toString().trim().isEmpty()) {
                            missingRequiredFields.add(field.getLabel() != null ? field.getLabel() : key);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("No active published dynamic form version found for job ID: {}", jobId);
        }

        // Check if candidate already applied or missing critical resume
        boolean alreadyApplied = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(jobId, principal.getId())
                .stream()
                .anyMatch(app -> app.getStatus() != null);

        boolean eligibleToApply = !alreadyApplied;
        String eligibilityReason = alreadyApplied ? "You have already submitted an application for this position." : null;

        if (availableResumes.isEmpty()) {
            missingRequiredFields.add("Primary Resume");
        }

        String consentDisclosure = String.format(
                "By submitting this application, you authorize %s to view your selected resume, cover letter, and application answers for the %s requisition. A historical immutable snapshot will be created; your Career Passport and profile modifications made after submission will never alter this application record.",
                job.getCompany() != null ? job.getCompany() : "the employer",
                job.getTitle() != null ? job.getTitle() : "this role"
        );

        return ApplicationPrefillKitDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .location(job.getLocation())
                .employmentType(job.getEmploymentType())
                .userId(principal.getId())
                .fullName(profile.getFullName())
                .email(profile.getEmail())
                .phone(profile.getPhone())
                .city(profile.getCity())
                .headline(profile.getHeadline())
                .professionalSummary(profile.getSummary())
                .currentJobTitle(profile.getCurrentJobTitle())
                .totalYearsOfExperience(profile.getTotalYearsOfExperience())
                .availableResumes(availableResumes)
                .selectedResumeId(selectedResumeId)
                .availableCoverLetters(availableCoverLetters)
                .selectedCoverLetterId(selectedCoverLetterId)
                .selectedCoverLetterContent(selectedCoverLetterContent)
                .supportingDocuments(Collections.emptyList())
                .formVersionId(formVersionId)
                .prefilledAnswers(prefilledAnswers)
                .missingRequiredFields(missingRequiredFields)
                .consentDisclosure(consentDisclosure)
                .eligibleToApply(eligibleToApply)
                .eligibilityReason(eligibilityReason)
                .build();
    }

    private CandidateCoverLetterDto mapCoverLetterToDto(CandidateCoverLetter entity) {
        return CandidateCoverLetterDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .title(entity.getTitle())
                .content(entity.getContent())
                .isDefault(entity.isDefault())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private CandidateReusableAnswerDto mapReusableAnswerToDto(CandidateReusableAnswer entity) {
        return CandidateReusableAnswerDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .questionKey(entity.getQuestionKey())
                .questionLabel(entity.getQuestionLabel())
                .answerText(entity.getAnswerText())
                .category(entity.getCategory())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
