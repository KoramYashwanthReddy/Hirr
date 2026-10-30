package com.hyrrapp.modules.recruitment.fairhiring.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.CandidateEvaluationRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.recruitment.fairhiring.dto.*;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringAuditLog;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringConfiguration;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringRevealEvent;
import com.hyrrapp.modules.recruitment.fairhiring.enums.FairHiringActionType;
import com.hyrrapp.modules.recruitment.fairhiring.repository.FairHiringAuditLogRepository;
import com.hyrrapp.modules.recruitment.fairhiring.repository.FairHiringConfigurationRepository;
import com.hyrrapp.modules.recruitment.fairhiring.repository.FairHiringRevealEventRepository;
import com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FairHiringServiceImpl implements FairHiringService {

    private final FairHiringConfigurationRepository configRepository;
    private final FairHiringRevealEventRepository revealEventRepository;
    private final FairHiringAuditLogRepository auditLogRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final CandidateEvaluationRepository candidateEvaluationRepository;
    private final ApplicationRecruiterAuthorization recruiterAuthorization;
    private final UserRepository userRepository;

    private static final Set<String> IDENTIFYING_ANSWER_KEYS = Set.of(
            "name", "full_name", "fullname", "first_name", "firstname", "last_name", "lastname",
            "email", "candidate_email", "phone", "mobile", "candidate_phone", "telephone",
            "address", "street", "city", "zip", "postal_code",
            "linkedin", "github", "portfolio", "website", "social"
    );

    @Override
    @Transactional(readOnly = true)
    public FairHiringConfigDto getConfigForJob(Long jobId, String userEmail) {
        Long companyId = recruiterAuthorization.resolveJobCompanyId(jobId, null);
        recruiterAuthorization.authorizeCompany(companyId, userEmail, "VIEW_APPLICATIONS");

        FairHiringConfiguration config = configRepository.findByJobId(jobId)
                .or(() -> configRepository.findByCompanyIdAndJobIdIsNull(companyId))
                .orElseGet(() -> createDefaultConfiguration(jobId, companyId));

        return FairHiringConfigDto.fromEntity(config);
    }

    @Override
    @Transactional(readOnly = true)
    public FairHiringConfigDto getEffectiveConfig(Long companyId, Long jobId) {
        if (jobId != null) {
            Optional<FairHiringConfiguration> jobConfig = configRepository.findByJobId(jobId);
            if (jobConfig.isPresent()) {
                return FairHiringConfigDto.fromEntity(jobConfig.get());
            }
        }
        if (companyId != null) {
            Optional<FairHiringConfiguration> companyConfig = configRepository.findByCompanyIdAndJobIdIsNull(companyId);
            if (companyConfig.isPresent()) {
                return FairHiringConfigDto.fromEntity(companyConfig.get());
            }
        }
        return FairHiringConfigDto.fromEntity(createDefaultConfiguration(jobId, companyId != null ? companyId : 1L));
    }

    @Override
    @Transactional
    public FairHiringConfigDto saveOrUpdateConfig(Long jobId, UpdateFairHiringConfigRequest request, String userEmail) {
        if (jobId == null) {
            throw new BadRequestException("Job ID is required to configure Fair Hiring Mode");
        }
        if (request == null || request.getEnabled() == null) {
            throw new BadRequestException("Fair Hiring configuration request and enabled flag are required");
        }

        Long companyId = recruiterAuthorization.resolveJobCompanyId(jobId, null);
        recruiterAuthorization.authorizeCompany(companyId, userEmail, "MANAGE_JOBS");

        User actor = resolveUser(userEmail);

        FairHiringConfiguration config = configRepository.findByJobId(jobId)
                .orElseGet(() -> FairHiringConfiguration.builder()
                        .jobId(jobId)
                        .companyId(companyId)
                        .createdByUserId(actor != null ? actor.getId() : null)
                        .build());

        config.setEnabled(request.getEnabled());

        if (request.getMaskedStages() != null && !request.getMaskedStages().isEmpty()) {
            validateStages(request.getMaskedStages());
            config.setMaskedStages(String.join(",", request.getMaskedStages()));
        }
        if (request.getMaskedFields() != null && !request.getMaskedFields().isEmpty()) {
            config.setMaskedFields(String.join(",", request.getMaskedFields()));
        }
        if (request.getUnmaskedRoles() != null && !request.getUnmaskedRoles().isEmpty()) {
            config.setUnmaskedRoles(String.join(",", request.getUnmaskedRoles()));
        }
        if (request.getEvaluationRequiredBeforeReveal() != null) {
            config.setEvaluationRequiredBeforeReveal(request.getEvaluationRequiredBeforeReveal());
        }
        if (request.getRevealPermittedStages() != null && !request.getRevealPermittedStages().isEmpty()) {
            validateStages(request.getRevealPermittedStages());
            config.setRevealPermittedStages(String.join(",", request.getRevealPermittedStages()));
        }
        if (request.getRequireStructuredCriteria() != null) {
            config.setRequireStructuredCriteria(request.getRequireStructuredCriteria());
        }

        config.setUpdatedByUserId(actor != null ? actor.getId() : null);

        FairHiringConfiguration saved = configRepository.save(config);

        FairHiringAuditLog audit = FairHiringAuditLog.builder()
                .companyId(companyId)
                .jobId(jobId)
                .actorUserId(actor != null ? actor.getId() : null)
                .actorEmail(userEmail)
                .actionType(config.getId() == null ? FairHiringActionType.CONFIG_CREATED : FairHiringActionType.CONFIG_UPDATED)
                .details("Fair Hiring Mode config updated for job " + jobId + ": enabled=" + saved.isEnabled()
                        + ", maskedStages=[" + saved.getMaskedStages() + "], evalRequired=" + saved.isEvaluationRequiredBeforeReveal())
                .build();
        auditLogRepository.save(audit);

        return FairHiringConfigDto.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isBlindScreeningActive(JobApplication application, String userEmail) {
        if (application == null) {
            return false;
        }
        User actor = resolveUser(userEmail);
        Set<String> authorities = actor != null && actor.getRole() != null
                ? Set.of("ROLE_" + actor.getRole().name())
                : Collections.emptySet();
        return isBlindScreeningActiveInternal(application, actor != null ? actor.getId() : null, authorities);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isBlindScreeningActive(JobApplication application, Long actorUserId, Collection<? extends GrantedAuthority> authorities) {
        Set<String> authStrings = authorities != null
                ? authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet())
                : Collections.emptySet();
        return isBlindScreeningActiveInternal(application, actorUserId, authStrings);
    }

    private boolean isBlindScreeningActiveInternal(JobApplication application, Long actorUserId, Set<String> authorities) {
        if (application == null) {
            return false;
        }

        FairHiringConfigDto config = getEffectiveConfig(application.getCompanyId(), application.getJobId());
        if (config == null || !config.isEnabled()) {
            return false;
        }

        // If candidate information was already officially revealed, masking is inactive
        if (revealEventRepository.existsByApplicationId(application.getId())) {
            return false;
        }

        // Check if current user has an unmasked role (e.g., ROLE_COMPANY_ADMIN, ROLE_SUPER_ADMIN)
        if (authorities != null && config.getUnmaskedRoles() != null) {
            for (String unmaskedRole : config.getUnmaskedRoles()) {
                if (authorities.contains(unmaskedRole.trim())) {
                    return false;
                }
            }
        }

        // Check if application's current stage is configured for masking
        String currentStage = resolveStageName(application);
        if (config.getMaskedStages() != null) {
            for (String stage : config.getMaskedStages()) {
                if (stage.trim().equalsIgnoreCase(currentStage)) {
                    return true;
                }
            }
        }

        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public JobApplicationResponse maskApplicationResponse(JobApplicationResponse response, JobApplication application, String userEmail) {
        if (response == null || application == null) {
            return response;
        }
        User actor = resolveUser(userEmail);
        Set<String> authorities = actor != null && actor.getRole() != null
                ? Set.of("ROLE_" + actor.getRole().name())
                : Collections.emptySet();
        return maskApplicationResponseInternal(response, application, authorities);
    }

    @Override
    @Transactional(readOnly = true)
    public JobApplicationResponse maskApplicationResponse(JobApplicationResponse response, JobApplication application, Long actorUserId, Collection<? extends GrantedAuthority> authorities) {
        if (response == null || application == null) {
            return response;
        }
        Set<String> authStrings = authorities != null
                ? authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet())
                : Collections.emptySet();
        return maskApplicationResponseInternal(response, application, authStrings);
    }

    private JobApplicationResponse maskApplicationResponseInternal(JobApplicationResponse response, JobApplication application, Set<String> authorities) {
        boolean blindActive = isBlindScreeningActiveInternal(application, null, authorities);
        boolean candidateRevealed = revealEventRepository.existsByApplicationId(application.getId());

        response.setBlindScreeningActive(blindActive);
        response.setCandidateRevealed(candidateRevealed);

        if (!blindActive) {
            return response;
        }

        FairHiringConfigDto config = getEffectiveConfig(application.getCompanyId(), application.getJobId());
        response.setMaskedFields(config != null ? config.getMaskedFields() : List.of("NAME", "PHOTO", "EMAIL", "PHONE", "LOCATION", "RESUME_DIRECT_DOWNLOAD"));

        // Mask identifying attributes
        response.setApplicantName("Candidate #" + application.getId());
        response.setApplicantEmail("[Masked — Fair Hiring Mode]");
        response.setLocation("[Masked Location]");
        response.setAvatarInitials("C#");
        response.setAvatarBgColor("#6c757d");
        response.setPreviousCompany(null);
        response.setAiFitScore(null);
        response.setAiFitLabel(null);

        // Raw unredacted resume access is blocked
        response.setResumeDocumentId(null);
        response.setResumeDownloadUrl(null);

        // Sanitize application form answers
        if (response.getFormAnswers() != null && !response.getFormAnswers().isEmpty()) {
            Map<String, Object> sanitizedAnswers = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : response.getFormAnswers().entrySet()) {
                String key = entry.getKey();
                String normalizedKey = key != null ? key.toLowerCase().replace("-", "_").trim() : "";
                if (IDENTIFYING_ANSWER_KEYS.contains(normalizedKey)) {
                    sanitizedAnswers.put(key, "[Masked — Fair Hiring Mode]");
                } else {
                    sanitizedAnswers.put(key, entry.getValue());
                }
            }
            response.setFormAnswers(sanitizedAnswers);
        }

        return response;
    }

    @Override
    @Transactional
    public FairHiringRevealEventDto revealCandidateDetails(Long applicationId, RevealCandidateRequest request, String userEmail) {
        if (applicationId == null) {
            throw new BadRequestException("Application ID is required");
        }
        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw new BadRequestException("A valid justification reason is required to reveal candidate identity");
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        recruiterAuthorization.authorizeApplication(application, userEmail, "VIEW_APPLICATIONS");
        User actor = resolveUser(userEmail);

        FairHiringConfigDto config = getEffectiveConfig(application.getCompanyId(), application.getJobId());
        String currentStage = resolveStageName(application);

        // Verify if already revealed
        if (revealEventRepository.existsByApplicationId(applicationId)) {
            throw new BadRequestException("Candidate details are already revealed for application #" + applicationId);
        }

        // Validate permitted stages for reveal
        if (config != null && config.isEnabled()) {
            List<String> permittedStages = config.getRevealPermittedStages();
            if (permittedStages != null && !permittedStages.isEmpty()) {
                boolean stagePermitted = permittedStages.stream().anyMatch(s -> s.trim().equalsIgnoreCase(currentStage));
                if (!stagePermitted) {
                    throw new BadRequestException("Candidate reveal is not permitted in stage '" + currentStage
                            + "'. Permitted stages: " + permittedStages);
                }
            }

            // Check if evaluation is required before reveal
            if (config.isEvaluationRequiredBeforeReveal()) {
                long evaluationCount = candidateEvaluationRepository.countByApplicationId(applicationId);
                if (evaluationCount == 0) {
                    throw new BadRequestException("A structured candidate evaluation must be completed before candidate information can be revealed.");
                }
            }
        }

        FairHiringRevealEvent event = FairHiringRevealEvent.builder()
                .applicationId(applicationId)
                .companyId(application.getCompanyId() != null ? application.getCompanyId() : 1L)
                .revealedByUserId(actor != null ? actor.getId() : null)
                .revealedByEmail(userEmail)
                .revealedAtStage(currentStage)
                .reason(request.getReason().trim())
                .revealedFields(request.getRevealedFields() != null ? request.getRevealedFields() : "ALL")
                .build();

        FairHiringRevealEvent savedEvent = revealEventRepository.save(event);

        FairHiringAuditLog audit = FairHiringAuditLog.builder()
                .companyId(application.getCompanyId() != null ? application.getCompanyId() : 1L)
                .jobId(application.getJobId())
                .applicationId(applicationId)
                .actorUserId(actor != null ? actor.getId() : null)
                .actorEmail(userEmail)
                .actionType(FairHiringActionType.CANDIDATE_REVEALED)
                .details("Candidate details revealed for application #" + applicationId + " at stage '" + currentStage
                        + "' by " + userEmail + ". Reason: " + request.getReason().trim())
                .build();
        auditLogRepository.save(audit);

        return FairHiringRevealEventDto.fromEntity(savedEvent);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FairHiringRevealEventDto> getRevealHistory(Long applicationId, String userEmail) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        recruiterAuthorization.authorizeApplication(application, userEmail, "VIEW_APPLICATIONS");

        return revealEventRepository.findByApplicationIdOrderByRevealedAtDesc(applicationId)
                .stream()
                .map(FairHiringRevealEventDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FairHiringAuditLogDto> getAuditLogs(Long jobId, Long companyId, String userEmail) {
        if (jobId != null) {
            Long effectiveCompanyId = recruiterAuthorization.resolveJobCompanyId(jobId, companyId);
            recruiterAuthorization.authorizeCompany(effectiveCompanyId, userEmail, "VIEW_APPLICATIONS");
            return auditLogRepository.findByJobIdOrderByCreatedAtDesc(jobId)
                    .stream()
                    .map(FairHiringAuditLogDto::fromEntity)
                    .collect(Collectors.toList());
        } else if (companyId != null) {
            recruiterAuthorization.authorizeCompany(companyId, userEmail, "VIEW_APPLICATIONS");
            return auditLogRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                    .stream()
                    .map(FairHiringAuditLogDto::fromEntity)
                    .collect(Collectors.toList());
        }
        throw new BadRequestException("Either jobId or companyId must be provided to retrieve Fair Hiring audit logs");
    }

    @Override
    @Transactional(readOnly = true)
    public FairHiringStatusDto getFairHiringStatus(Long applicationId, String userEmail) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        recruiterAuthorization.authorizeApplication(application, userEmail, "VIEW_APPLICATIONS");

        boolean blindActive = isBlindScreeningActive(application, userEmail);
        boolean candidateRevealed = revealEventRepository.existsByApplicationId(applicationId);
        FairHiringConfigDto config = getEffectiveConfig(application.getCompanyId(), application.getJobId());
        String currentStage = resolveStageName(application);

        long evaluationCount = candidateEvaluationRepository.countByApplicationId(applicationId);
        boolean evaluationCompleted = evaluationCount > 0;

        boolean canReveal = false;
        String restrictionReason = null;

        if (candidateRevealed) {
            restrictionReason = "Candidate identity is already revealed";
        } else if (!blindActive) {
            restrictionReason = "Blind screening is not active for this application";
        } else if (config != null) {
            List<String> permittedStages = config.getRevealPermittedStages();
            boolean stagePermitted = permittedStages != null && permittedStages.stream().anyMatch(s -> s.trim().equalsIgnoreCase(currentStage));
            if (!stagePermitted) {
                restrictionReason = "Reveal not allowed in stage '" + currentStage + "'. Permitted: " + permittedStages;
            } else if (config.isEvaluationRequiredBeforeReveal() && !evaluationCompleted) {
                restrictionReason = "A structured evaluation must be completed before identity reveal";
            } else {
                canReveal = true;
            }
        }

        Optional<FairHiringRevealEvent> latestReveal = revealEventRepository.findFirstByApplicationIdOrderByRevealedAtDesc(applicationId);

        return FairHiringStatusDto.builder()
                .applicationId(applicationId)
                .blindScreeningActive(blindActive)
                .currentStage(currentStage)
                .candidateRevealed(candidateRevealed)
                .evaluationCompleted(evaluationCompleted)
                .canReveal(canReveal)
                .revealRestrictedReason(restrictionReason)
                .maskedFields(config != null ? config.getMaskedFields() : Collections.emptyList())
                .revealPermittedStages(config != null ? config.getRevealPermittedStages() : Collections.emptyList())
                .latestRevealEvent(latestReveal.map(FairHiringRevealEventDto::fromEntity).orElse(null))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isResumeDownloadAllowed(JobApplication application, String userEmail, Collection<? extends GrantedAuthority> authorities) {
        if (application == null) {
            return false;
        }

        // If candidate identity has been officially revealed, downloading is allowed
        if (revealEventRepository.existsByApplicationId(application.getId())) {
            return true;
        }

        // If blind screening is not active for this application/actor, download is allowed
        boolean blindActive = isBlindScreeningActive(application, null, authorities);
        if (!blindActive) {
            return true;
        }

        // Blind screening is active and candidate is not revealed: raw resume download is restricted
        return false;
    }

    private String resolveStageName(JobApplication application) {
        if (application.getStatus() != null) {
            return application.getStatus().name();
        }
        return ApplicationStatus.APPLIED.name();
    }

    private void validateStages(List<String> stages) {
        Set<String> validStages = Set.of(
                "APPLIED", "SCREENING", "SHORTLISTED", "INTERVIEW", "OFFER", "HIRED", "REJECTED", "WITHDRAWN"
        );
        for (String stage : stages) {
            if (stage == null || !validStages.contains(stage.trim().toUpperCase())) {
                throw new BadRequestException("Invalid recruitment stage: " + stage + ". Valid stages: " + validStages);
            }
        }
    }

    private FairHiringConfiguration createDefaultConfiguration(Long jobId, Long companyId) {
        return FairHiringConfiguration.builder()
                .jobId(jobId)
                .companyId(companyId)
                .enabled(true)
                .maskedStages("APPLIED,SCREENING,SHORTLISTED")
                .maskedFields("NAME,PHOTO,EMAIL,PHONE,LOCATION,RESUME_DIRECT_DOWNLOAD")
                .unmaskedRoles("ROLE_COMPANY_ADMIN,ROLE_SUPER_ADMIN")
                .evaluationRequiredBeforeReveal(true)
                .revealPermittedStages("INTERVIEW,OFFER,HIRED")
                .requireStructuredCriteria(true)
                .build();
    }

    private User resolveUser(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return userRepository.findByEmail(email).orElse(null);
    }
}
