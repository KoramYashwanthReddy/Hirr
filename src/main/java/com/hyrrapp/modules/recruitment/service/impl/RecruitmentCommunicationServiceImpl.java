package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.service.RecruitmentCommunicationService;
import com.hyrrapp.modules.recruitment.service.RecruitmentTemplateEngine;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RecruitmentCommunicationServiceImpl implements RecruitmentCommunicationService {

    private final RecruitmentCommunicationRepository communicationRepository;
    private final RecruitmentCommunicationDeliveryAttemptRepository deliveryAttemptRepository;
    private final RecruitmentCommunicationTemplateRepository templateRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final RecruitmentTemplateEngine templateEngine;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    private final ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider;
    private final ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider;
    private final ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider;
    @Autowired(required = false)
    @Setter
    private ObjectProvider<TransactionalOutboxService> transactionalOutboxServiceProvider;

    @Autowired
    public RecruitmentCommunicationServiceImpl(
            RecruitmentCommunicationRepository communicationRepository,
            RecruitmentCommunicationDeliveryAttemptRepository deliveryAttemptRepository,
            RecruitmentCommunicationTemplateRepository templateRepository,
            JobApplicationRepository jobApplicationRepository,
            InterviewRepository interviewRepository,
            UserRepository userRepository,
            NotificationPreferenceRepository notificationPreferenceRepository,
            CompanyAccessPolicyService companyAccessPolicyService,
            RecruitmentTemplateEngine templateEngine,
            ObjectProvider<NotificationService> notificationServiceProvider,
            ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider,
            ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider,
            ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider
    ) {
        this.communicationRepository = communicationRepository;
        this.deliveryAttemptRepository = deliveryAttemptRepository;
        this.templateRepository = templateRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.interviewRepository = interviewRepository;
        this.userRepository = userRepository;
        this.notificationPreferenceRepository = notificationPreferenceRepository;
        this.companyAccessPolicyService = companyAccessPolicyService;
        this.templateEngine = templateEngine;
        this.notificationServiceProvider = notificationServiceProvider;
        this.emailCommunicationServiceProvider = emailCommunicationServiceProvider;
        this.billingAccountRepositoryProvider = billingAccountRepositoryProvider;
        this.entitlementEvaluationServiceProvider = entitlementEvaluationServiceProvider;
    }

    public RecruitmentCommunicationServiceImpl(
            RecruitmentCommunicationRepository communicationRepository,
            RecruitmentCommunicationDeliveryAttemptRepository deliveryAttemptRepository,
            RecruitmentCommunicationTemplateRepository templateRepository,
            JobApplicationRepository jobApplicationRepository,
            InterviewRepository interviewRepository,
            UserRepository userRepository,
            NotificationPreferenceRepository notificationPreferenceRepository,
            CompanyAccessPolicyService companyAccessPolicyService,
            RecruitmentTemplateEngine templateEngine,
            ObjectProvider<NotificationService> notificationServiceProvider,
            ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider
    ) {
        this(
                communicationRepository,
                deliveryAttemptRepository,
                templateRepository,
                jobApplicationRepository,
                interviewRepository,
                userRepository,
                notificationPreferenceRepository,
                companyAccessPolicyService,
                templateEngine,
                notificationServiceProvider,
                emailCommunicationServiceProvider,
                null,
                null
        );
    }

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private User getAuthenticatedUser(String username) {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist: " + username));
    }

    private User getAuthenticatedRecruiter(String username) {
        User user = getAuthenticatedUser(username);
        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Access denied: candidate accounts cannot manage recruiter communications");
        }
        return user;
    }

    // ─── 1. SEND COMMUNICATION (RECRUITER) ───

    @Override
    @Transactional
    public RecruitmentCommunicationDto sendCommunication(Long companyId, SendRecruitmentCommunicationRequest request, String username) {
        User recruiter = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        if (request == null || request.getCategory() == null) {
            throw new BadRequestException("Communication category is required");
        }

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<RecruitmentCommunication> existing = communicationRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                log.info("Idempotent replay detected for communication key: {}", request.getIdempotencyKey());
                return mapToDto(existing.get());
            }
        }

        JobApplication application = null;
        User candidate = null;

        if (request.getApplicationId() != null) {
            application = jobApplicationRepository.findById(request.getApplicationId())
                    .orElseThrow(() -> new ResourceNotFoundException("JobApplication not found with id: " + request.getApplicationId()));

            if (application.getCompanyId() != null && !application.getCompanyId().equals(companyId)) {
                throw new UnauthorizedException("Access denied: application does not belong to specified company: " + companyId);
            }

            candidate = application.getUser();
            if (candidate == null && application.getUserId() != null) {
                candidate = userRepository.findById(application.getUserId()).orElse(null);
            }
        }

        if (candidate == null && request.getCandidateId() != null) {
            candidate = userRepository.findById(request.getCandidateId())
                    .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with id: " + request.getCandidateId()));
        }

        if (candidate == null) {
            throw new BadRequestException("Candidate recipient could not be resolved from application or candidate ID");
        }

        if (request.getCategory() == CommunicationCategory.INTERVIEW_REMINDER) {
            enforceFeatureAccess(companyId, "interview.communication.automated_reminders", "Automated Interview Reminders");
        }

        // Resolve subject & content
        String subject;
        String content;

        if (request.getTemplateKey() != null && !request.getTemplateKey().isBlank()) {
            RecruitmentCommunicationTemplate template = templateEngine.resolveTemplate(request.getTemplateKey(), companyId);
            if (template != null && (template.getCompanyId() != null || !Boolean.TRUE.equals(template.getIsSystemDefault()))) {
                enforceFeatureAccess(companyId, "interview.communication.custom_templates", "Custom Interview Communication Templates");
            }
            Map<String, Object> vars = new HashMap<>();
            if (request.getTemplateVariables() != null) {
                vars.putAll(request.getTemplateVariables());
            }
            vars.putIfAbsent("candidateName", candidate.getName() != null ? candidate.getName() : "Candidate");
            vars.putIfAbsent("companyName", application != null && application.getCompanyName() != null ? application.getCompanyName() : "Company");
            vars.putIfAbsent("jobTitle", application != null && application.getJobTitle() != null ? application.getJobTitle() : "Position");
            vars.putIfAbsent("senderName", recruiter.getName() != null ? recruiter.getName() : "Recruitment Team");

            subject = templateEngine.render(template.getSubjectTemplate(), vars);
            content = templateEngine.render(template.getBodyTemplate(), vars);
        } else {
            if (request.getCustomSubject() == null || request.getCustomSubject().isBlank()) {
                throw new BadRequestException("Subject is required when templateKey is not specified");
            }
            if (request.getCustomMessage() == null || request.getCustomMessage().isBlank()) {
                throw new BadRequestException("Message content is required when templateKey is not specified");
            }
            subject = request.getCustomSubject().trim();
            content = request.getCustomMessage().trim();
        }

        CommunicationChannel channel = request.getChannel() != null ? request.getChannel() : CommunicationChannel.BOTH;

        // Preference enforcement with mandatory safeguards
        channel = enforcePreferencesWithSafeguards(candidate, request.getCategory(), channel);
        CommunicationDeliveryStatus initialStatus = channel != null ? CommunicationDeliveryStatus.SENT : CommunicationDeliveryStatus.CANCELLED;
        String failureReason = channel == null ? "Candidate opted out of non-essential recruitment notifications" : null;

        RecruitmentCommunication communication = RecruitmentCommunication.builder()
                .companyId(companyId)
                .applicationId(application != null ? application.getId() : null)
                .candidateId(candidate.getId())
                .senderUserId(recruiter.getId())
                .senderType(CommunicationSenderType.RECRUITER)
                .senderName(recruiter.getName())
                .recipientUserId(candidate.getId())
                .recipientEmail(candidate.getEmail())
                .recipientName(candidate.getName())
                .channel(channel != null ? channel : request.getChannel())
                .category(request.getCategory())
                .subject(subject)
                .content(content)
                .templateKey(request.getTemplateKey())
                .deliveryStatus(initialStatus)
                .failureReason(failureReason)
                .relatedInterviewId(request.getRelatedInterviewId())
                .relatedOfferId(request.getRelatedOfferId())
                .relatedPreHireCaseId(request.getRelatedPreHireCaseId())
                .isCandidateFacing(!Boolean.TRUE.equals(request.getIsConfidential()))
                .isConfidential(Boolean.TRUE.equals(request.getIsConfidential()))
                .idempotencyKey(request.getIdempotencyKey())
                .retryCount(0)
                .maxRetries(3)
                .build();

        RecruitmentCommunication saved = communicationRepository.save(communication);

        emitOutboxEvent(EventType.RECRUITMENT_COMMUNICATION_SENT, saved, recruiter.getId());

        // Execute delivery if not cancelled
        if (initialStatus != CommunicationDeliveryStatus.CANCELLED) {
            dispatchDelivery(saved, recruiter.getId(), false);
        }

        log.info("Recruiter ID {} sent recruitment communication ID {} to candidate ID {}",
                recruiter.getId(), saved.getId(), candidate.getId());

        return mapToDto(saved);
    }

    private CommunicationChannel enforcePreferencesWithSafeguards(User candidate, CommunicationCategory category, CommunicationChannel requestedChannel) {
        // Essential / compliance communications CANNOT be opted out of
        boolean isEssential = isEssentialCategory(category);
        if (isEssential) {
            return requestedChannel;
        }

        Optional<NotificationPreference> prefOpt = notificationPreferenceRepository.findByUserId(candidate.getId());
        if (prefOpt.isPresent()) {
            NotificationPreference pref = prefOpt.get();
            if (!pref.isEnabled()) {
                log.info("Non-essential communication suppressed by global preference opt-out for candidate ID {}", candidate.getId());
                return null;
            }
            if (!pref.isEmailNotificationsEnabled() && !pref.isInAppNotificationsEnabled()) {
                return null;
            }
            if (!pref.isEmailNotificationsEnabled() && requestedChannel == CommunicationChannel.BOTH) {
                return CommunicationChannel.IN_APP;
            }
            if (!pref.isInAppNotificationsEnabled() && requestedChannel == CommunicationChannel.BOTH) {
                return CommunicationChannel.EMAIL;
            }
        }
        return requestedChannel;
    }

    private boolean isEssentialCategory(CommunicationCategory category) {
        return category == CommunicationCategory.OFFER_NOTIFICATION ||
               category == CommunicationCategory.OFFER_REMINDER ||
               category == CommunicationCategory.FINAL_HIRING_CONFIRMATION ||
               category == CommunicationCategory.INTERVIEW_SCHEDULE_CHANGE ||
               category == CommunicationCategory.INTERVIEW_CANCELLATION ||
               category == CommunicationCategory.PRE_HIRE_VERIFICATION ||
               category == CommunicationCategory.PRE_HIRE_ADDITIONAL_INFO;
    }

    private void dispatchDelivery(RecruitmentCommunication comm, Long actorUserId, boolean isResend) {
        int attemptNum = comm.getDeliveryAttempts().size() + 1;

        // In-App Delivery
        if (comm.getChannel() == CommunicationChannel.IN_APP || comm.getChannel() == CommunicationChannel.BOTH) {
            try {
                NotificationService notifService = notificationServiceProvider.getIfAvailable();
                if (notifService != null) {
                    notifService.createNotification(CreateNotificationCommand.builder()
                            .userId(comm.getRecipientUserId())
                            .type(mapCategoryToNotificationType(comm.getCategory()))
                            .title(comm.getSubject())
                            .message(comm.getContent())
                            .relatedResourceId(comm.getId())
                            .relatedResourceType(RelatedResourceType.APPLICATION)
                            .build());

                    RecruitmentCommunicationDeliveryAttempt attempt = RecruitmentCommunicationDeliveryAttempt.builder()
                            .communication(comm)
                            .companyId(comm.getCompanyId())
                            .attemptNumber(attemptNum++)
                            .channel(CommunicationChannel.IN_APP)
                            .deliveryStatus(CommunicationDeliveryStatus.DELIVERED)
                            .providerResponse("IN_APP_PERSISTED")
                            .isResend(isResend)
                            .actorUserId(actorUserId)
                            .attemptedAt(LocalDateTime.now())
                            .build();
                    deliveryAttemptRepository.save(attempt);
                    comm.getDeliveryAttempts().add(attempt);
                }
            } catch (Exception ex) {
                log.warn("Failed in-app delivery attempt for communication ID {}: {}", comm.getId(), ex.getMessage());
                recordFailedAttempt(comm, CommunicationChannel.IN_APP, attemptNum++, ex.getMessage(), isResend, actorUserId);
            }
        }

        // Email Delivery
        if (comm.getChannel() == CommunicationChannel.EMAIL || comm.getChannel() == CommunicationChannel.BOTH) {
            try {
                EmailCommunicationService emailService = emailCommunicationServiceProvider.getIfAvailable();
                if (emailService != null) {
                    Map<String, Object> vars = new HashMap<>();
                    vars.put("message", comm.getContent());
                    vars.put("title", comm.getSubject());
                    vars.put("subject", comm.getSubject());
                    vars.put("recipientName", comm.getRecipientName() != null ? comm.getRecipientName() : comm.getRecipientEmail());

                    EmailResponse emailResp = emailService.sendEmail(SendEmailRequest.builder()
                            .recipientEmail(comm.getRecipientEmail())
                            .recipientName(comm.getRecipientName())
                            .subject(comm.getSubject())
                            .emailType(mapCategoryToEmailType(comm.getCategory()))
                            .templateVariables(vars)
                            .build());

                    String msgId = emailResp != null ? emailResp.getProviderMessageId() : "EMAIL_ACCEPTED";
                    RecruitmentCommunicationDeliveryAttempt attempt = RecruitmentCommunicationDeliveryAttempt.builder()
                            .communication(comm)
                            .companyId(comm.getCompanyId())
                            .attemptNumber(attemptNum)
                            .channel(CommunicationChannel.EMAIL)
                            .deliveryStatus(CommunicationDeliveryStatus.DELIVERED)
                            .providerMessageId(msgId)
                            .providerResponse("EMAIL_DISPATCHED")
                            .isResend(isResend)
                            .actorUserId(actorUserId)
                            .attemptedAt(LocalDateTime.now())
                            .build();
                    deliveryAttemptRepository.save(attempt);
                    comm.getDeliveryAttempts().add(attempt);
                    comm.setDeliveryStatus(CommunicationDeliveryStatus.DELIVERED);
                }
            } catch (Exception ex) {
                log.warn("Failed email delivery attempt for communication ID {}: {}", comm.getId(), ex.getMessage());
                recordFailedAttempt(comm, CommunicationChannel.EMAIL, attemptNum, ex.getMessage(), isResend, actorUserId);
            }
        }

        communicationRepository.save(comm);
        if (comm.getDeliveryStatus() == CommunicationDeliveryStatus.DELIVERED) {
            emitOutboxEvent(EventType.RECRUITMENT_COMMUNICATION_DELIVERED, comm, actorUserId);
        }
    }

    private void recordFailedAttempt(RecruitmentCommunication comm, CommunicationChannel channel, int attemptNumber, String errorMsg, boolean isResend, Long actorUserId) {
        RecruitmentCommunicationDeliveryAttempt attempt = RecruitmentCommunicationDeliveryAttempt.builder()
                .communication(comm)
                .companyId(comm.getCompanyId())
                .attemptNumber(attemptNumber)
                .channel(channel)
                .deliveryStatus(CommunicationDeliveryStatus.FAILED)
                .errorMessage(errorMsg)
                .isResend(isResend)
                .actorUserId(actorUserId)
                .attemptedAt(LocalDateTime.now())
                .build();
        deliveryAttemptRepository.save(attempt);
        comm.getDeliveryAttempts().add(attempt);

        comm.setDeliveryStatus(CommunicationDeliveryStatus.FAILED);
        comm.setFailureReason(errorMsg);
        comm.setRetryCount(comm.getRetryCount() + 1);
        if (comm.getRetryCount() < comm.getMaxRetries()) {
            comm.setNextRetryAt(LocalDateTime.now().plusMinutes(5L * comm.getRetryCount()));
        }
    }

    private NotificationType mapCategoryToNotificationType(CommunicationCategory category) {
        return switch (category) {
            case INTERVIEW_INVITATION -> NotificationType.INTERVIEW_CREATED;
            case INTERVIEW_SCHEDULE_CHANGE -> NotificationType.INTERVIEW_RESCHEDULED;
            case INTERVIEW_CANCELLATION -> NotificationType.INTERVIEW_CANCELLED;
            case INTERVIEW_REMINDER -> NotificationType.INTERVIEW_REMINDER;
            case OFFER_NOTIFICATION -> NotificationType.OFFER_DELIVERED;
            case OFFER_REMINDER, OFFER_NEGOTIATION -> NotificationType.OFFER_NEGOTIATION_SUBMITTED;
            case PRE_HIRE_VERIFICATION -> NotificationType.PRE_HIRE_VERIFICATION_INITIATED;
            case PRE_HIRE_ADDITIONAL_INFO -> NotificationType.PRE_HIRE_ADDITIONAL_INFO_REQUIRED;
            case FINAL_HIRING_CONFIRMATION -> NotificationType.FINAL_HIRING_CONFIRMED;
            case APPLICATION_STATUS -> NotificationType.APPLICATION_STATUS_CHANGED;
            default -> NotificationType.GENERAL;
        };
    }

    private EmailType mapCategoryToEmailType(CommunicationCategory category) {
        return switch (category) {
            case INTERVIEW_INVITATION -> EmailType.INTERVIEW_CREATED;
            case INTERVIEW_SCHEDULE_CHANGE -> EmailType.INTERVIEW_RESCHEDULED;
            case INTERVIEW_CANCELLATION -> EmailType.INTERVIEW_CANCELLED;
            case INTERVIEW_REMINDER -> EmailType.INTERVIEW_REMINDER;
            case OFFER_NOTIFICATION -> EmailType.OFFER_DELIVERED;
            case OFFER_REMINDER, OFFER_NEGOTIATION -> EmailType.OFFER_NEGOTIATION_SUBMITTED;
            case PRE_HIRE_VERIFICATION -> EmailType.PRE_HIRE_VERIFICATION_INITIATED;
            case PRE_HIRE_ADDITIONAL_INFO -> EmailType.PRE_HIRE_ADDITIONAL_INFO_REQUIRED;
            case FINAL_HIRING_CONFIRMATION -> EmailType.FINAL_HIRING_CONFIRMED;
            case APPLICATION_STATUS -> EmailType.APPLICATION_STATUS_CHANGED;
            default -> EmailType.GENERAL;
        };
    }

    // ─── 2. RECRUITER QUERIES & RESEND ───

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentCommunicationDto> getApplicationCommunications(Long companyId, Long applicationId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication not found with id: " + applicationId));

        if (app.getCompanyId() != null && !app.getCompanyId().equals(companyId)) {
            throw new UnauthorizedException("Access denied: application does not belong to company: " + companyId);
        }

        return communicationRepository.findByCompanyIdAndApplicationIdOrderByCreatedAtDesc(companyId, applicationId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentCommunicationDto> getCandidateCommunications(Long companyId, Long candidateId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        return communicationRepository.findByCompanyIdAndCandidateIdOrderByCreatedAtDesc(companyId, candidateId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentCommunicationDto getCommunicationById(Long companyId, Long communicationId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        RecruitmentCommunication comm = communicationRepository.findByIdAndCompanyId(communicationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("RecruitmentCommunication not found with id: " + communicationId));

        return mapToDto(comm);
    }

    @Override
    @Transactional
    public RecruitmentCommunicationDto resendCommunication(Long companyId, Long communicationId, String username) {
        User recruiter = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        RecruitmentCommunication comm = communicationRepository.findByIdAndCompanyId(communicationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("RecruitmentCommunication not found with id: " + communicationId));

        if (comm.getRetryCount() >= comm.getMaxRetries()) {
            throw new BadRequestException("Maximum retry attempts exceeded for communication ID: " + communicationId);
        }
        comm.setRetryCount(comm.getRetryCount() + 1);

        log.info("Recruiter ID {} explicitly resending recruitment communication ID {}", recruiter.getId(), comm.getId());
        dispatchDelivery(comm, recruiter.getId(), true);

        return mapToDto(comm);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentCommunicationDeliveryAttemptDto> getDeliveryAttempts(Long companyId, Long communicationId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        RecruitmentCommunication comm = communicationRepository.findByIdAndCompanyId(communicationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("RecruitmentCommunication not found with id: " + communicationId));

        return deliveryAttemptRepository.findByCommunicationIdOrderByAttemptNumberAsc(comm.getId()).stream()
                .map(this::mapAttemptToDto)
                .collect(Collectors.toList());
    }

    // ─── 3. CANDIDATE OPERATIONS ───

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentCommunicationDto> getCandidateCommunications(String candidateEmail) {
        User candidate = getAuthenticatedUser(candidateEmail);
        return communicationRepository.findByCandidateIdAndIsCandidateFacingTrueOrderByCreatedAtDesc(candidate.getId()).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RecruitmentCommunicationDto markAsRead(Long communicationId, String candidateEmail) {
        User candidate = getAuthenticatedUser(candidateEmail);

        RecruitmentCommunication comm = communicationRepository.findById(communicationId)
                .orElseThrow(() -> new ResourceNotFoundException("RecruitmentCommunication not found with id: " + communicationId));

        if (!candidate.getId().equals(comm.getRecipientUserId()) && !candidate.getId().equals(comm.getCandidateId())) {
            throw new UnauthorizedException("Access denied: communication does not belong to candidate");
        }

        if (comm.getReadAt() == null) {
            comm.setReadAt(LocalDateTime.now());
            communicationRepository.save(comm);
        }

        return mapToDto(comm);
    }

    @Override
    @Transactional
    public RecruitmentCommunicationDto replyToCommunication(Long communicationId, CandidateReplyRequest request, String candidateEmail) {
        User candidate = getAuthenticatedUser(candidateEmail);

        if (request == null || request.getMessage() == null || request.getMessage().isBlank()) {
            throw new BadRequestException("Reply message text is required");
        }

        RecruitmentCommunication original = communicationRepository.findById(communicationId)
                .orElseThrow(() -> new ResourceNotFoundException("RecruitmentCommunication not found with id: " + communicationId));

        if (!candidate.getId().equals(original.getCandidateId()) && !candidate.getId().equals(original.getRecipientUserId())) {
            throw new UnauthorizedException("Access denied: communication does not belong to candidate");
        }

        Long recipientRecruiterId = original.getSenderUserId();
        User recruiterUser = recipientRecruiterId != null ? userRepository.findById(recipientRecruiterId).orElse(null) : null;
        String recruiterEmail = recruiterUser != null ? recruiterUser.getEmail() : "recruiter@hyrrapp.com";

        RecruitmentCommunication reply = RecruitmentCommunication.builder()
                .companyId(original.getCompanyId())
                .applicationId(original.getApplicationId())
                .candidateId(candidate.getId())
                .senderUserId(candidate.getId())
                .senderType(CommunicationSenderType.CANDIDATE)
                .senderName(candidate.getName())
                .recipientUserId(recipientRecruiterId != null ? recipientRecruiterId : original.getCompanyId())
                .recipientEmail(recruiterEmail)
                .recipientName(recruiterUser != null ? recruiterUser.getName() : "Hiring Team")
                .channel(CommunicationChannel.BOTH)
                .category(CommunicationCategory.GENERAL_CORRESPONDENCE)
                .subject("Re: " + original.getSubject())
                .content(request.getMessage().trim())
                .deliveryStatus(CommunicationDeliveryStatus.SENT)
                .relatedInterviewId(original.getRelatedInterviewId())
                .relatedOfferId(original.getRelatedOfferId())
                .relatedPreHireCaseId(original.getRelatedPreHireCaseId())
                .isCandidateFacing(true)
                .isConfidential(false)
                .build();

        RecruitmentCommunication savedReply = communicationRepository.save(reply);

        // Notify recruiter in-app
        if (recipientRecruiterId != null) {
            try {
                NotificationService notifService = notificationServiceProvider.getIfAvailable();
                if (notifService != null) {
                    notifService.createNotification(CreateNotificationCommand.builder()
                            .userId(recipientRecruiterId)
                            .type(NotificationType.GENERAL)
                            .title("Candidate Response: " + candidate.getName())
                            .message("Candidate replied to: " + original.getSubject() + "\n" + request.getMessage().trim())
                            .relatedResourceId(savedReply.getId())
                            .relatedResourceType(RelatedResourceType.APPLICATION)
                            .build());
                }
            } catch (Exception ex) {
                log.warn("Failed to notify recruiter of candidate reply: {}", ex.getMessage());
            }
        }

        return mapToDto(savedReply);
    }

    // ─── 4. CANONICAL EVENT INTEGRATIONS ───

    @Override
    @Transactional
    public void handleInterviewEvent(Long interviewId, CommunicationCategory category, String notes) {
        if (interviewId == null) return;
        Interview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null || interview.getApplication() == null) return;

        JobApplication app = interview.getApplication();
        User candidate = app.getUser();
        if (candidate == null && app.getUserId() != null) {
            candidate = userRepository.findById(app.getUserId()).orElse(null);
        }
        if (candidate == null) return;

        Long companyId = app.getCompanyId() != null ? app.getCompanyId() : 1L;

        String templateKey = switch (category) {
            case INTERVIEW_INVITATION -> "INTERVIEW_INVITATION";
            case INTERVIEW_SCHEDULE_CHANGE -> "INTERVIEW_SCHEDULE_CHANGE";
            case INTERVIEW_CANCELLATION -> "INTERVIEW_CANCELLATION";
            case INTERVIEW_REMINDER -> "INTERVIEW_REMINDER";
            default -> "INTERVIEW_INVITATION";
        };

        Map<String, Object> vars = new HashMap<>();
        vars.put("candidateName", candidate.getName() != null ? candidate.getName() : "Candidate");
        vars.put("companyName", app.getCompanyName() != null ? app.getCompanyName() : "Company");
        vars.put("jobTitle", app.getJobTitle() != null ? app.getJobTitle() : "Position");
        vars.put("interviewDate", interview.getScheduledAt() != null ? interview.getScheduledAt().format(DATE_FMT) : "TBD");
        vars.put("interviewTime", interview.getScheduledAt() != null ? interview.getScheduledAt().format(TIME_FMT) : "TBD");
        vars.put("interviewTimezone", interview.getTimezone() != null ? interview.getTimezone() : "UTC");
        vars.put("interviewFormat", interview.getInterviewType() != null ? interview.getInterviewType().name() : "ONLINE");
        vars.put("interviewLink", interview.getMeetingLink() != null ? interview.getMeetingLink() : (interview.getLocation() != null ? interview.getLocation() : "Portal"));
        vars.put("rescheduleReason", notes != null ? notes : "Operational update");
        vars.put("cancellationReason", notes != null ? notes : (interview.getCancellationReason() != null ? interview.getCancellationReason() : "Schedule change"));

        if (category == CommunicationCategory.INTERVIEW_REMINDER) {
            enforceFeatureAccess(companyId, "interview.communication.automated_reminders", "Automated Interview Reminders");
        }

        RecruitmentCommunicationTemplate template = templateEngine.resolveTemplate(templateKey, companyId);
        if (template != null && (template.getCompanyId() != null || !Boolean.TRUE.equals(template.getIsSystemDefault()))) {
            enforceFeatureAccess(companyId, "interview.communication.custom_templates", "Custom Interview Communication Templates");
        }
        String subject = templateEngine.render(template.getSubjectTemplate(), vars);
        String content = templateEngine.render(template.getBodyTemplate(), vars);

        String idempotencyKey = "notif-interview-" + interview.getId() + "-" + category.name() + "-" + (interview.getVersion() != null ? interview.getVersion() : 1L);

        if (communicationRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            log.info("Interview event communication already exists for idempotencyKey: {}", idempotencyKey);
            return;
        }

        RecruitmentCommunication comm = RecruitmentCommunication.builder()
                .companyId(companyId)
                .applicationId(app.getId())
                .candidateId(candidate.getId())
                .senderType(CommunicationSenderType.SYSTEM)
                .senderName(app.getCompanyName() != null ? app.getCompanyName() : "Hiring Team")
                .recipientUserId(candidate.getId())
                .recipientEmail(candidate.getEmail())
                .recipientName(candidate.getName())
                .channel(CommunicationChannel.BOTH)
                .category(category)
                .subject(subject)
                .content(content)
                .templateKey(templateKey)
                .deliveryStatus(CommunicationDeliveryStatus.SENT)
                .relatedInterviewId(interview.getId())
                .isCandidateFacing(true)
                .isConfidential(false)
                .idempotencyKey(idempotencyKey)
                .build();

        RecruitmentCommunication saved = communicationRepository.save(comm);
        dispatchDelivery(saved, null, false);
    }

    @Override
    @Transactional
    public void handleApplicationStatusEvent(Long applicationId, String fromStatus, String toStatus, String notes) {
        if (applicationId == null) return;
        JobApplication app = jobApplicationRepository.findById(applicationId).orElse(null);
        if (app == null) return;

        User candidate = app.getUser();
        if (candidate == null && app.getUserId() != null) {
            candidate = userRepository.findById(app.getUserId()).orElse(null);
        }
        if (candidate == null) return;

        Long companyId = app.getCompanyId() != null ? app.getCompanyId() : 1L;

        Map<String, Object> vars = new HashMap<>();
        vars.put("candidateName", candidate.getName() != null ? candidate.getName() : "Candidate");
        vars.put("companyName", app.getCompanyName() != null ? app.getCompanyName() : "Company");
        vars.put("jobTitle", app.getJobTitle() != null ? app.getJobTitle() : "Position");
        vars.put("status", toStatus);
        vars.put("notes", notes != null ? notes : "Your application status has progressed.");

        RecruitmentCommunicationTemplate template = templateEngine.resolveTemplate("APP_STATUS_UPDATE", companyId);
        String subject = templateEngine.render(template.getSubjectTemplate(), vars);
        String content = templateEngine.render(template.getBodyTemplate(), vars);

        String idempotencyKey = "notif-app-status-" + app.getId() + "-" + toStatus;

        if (communicationRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            return;
        }

        RecruitmentCommunication comm = RecruitmentCommunication.builder()
                .companyId(companyId)
                .applicationId(app.getId())
                .candidateId(candidate.getId())
                .senderType(CommunicationSenderType.SYSTEM)
                .senderName(app.getCompanyName() != null ? app.getCompanyName() : "Talent Team")
                .recipientUserId(candidate.getId())
                .recipientEmail(candidate.getEmail())
                .recipientName(candidate.getName())
                .channel(CommunicationChannel.BOTH)
                .category(CommunicationCategory.APPLICATION_STATUS)
                .subject(subject)
                .content(content)
                .templateKey("APP_STATUS_UPDATE")
                .deliveryStatus(CommunicationDeliveryStatus.SENT)
                .isCandidateFacing(true)
                .isConfidential(false)
                .idempotencyKey(idempotencyKey)
                .build();

        RecruitmentCommunication saved = communicationRepository.save(comm);
        dispatchDelivery(saved, null, false);
    }

    // ─── MAPPERS ───

    private RecruitmentCommunicationDto mapToDto(RecruitmentCommunication comm) {
        List<RecruitmentCommunicationDeliveryAttemptDto> attemptDtos = comm.getDeliveryAttempts() != null
                ? comm.getDeliveryAttempts().stream().map(this::mapAttemptToDto).collect(Collectors.toList())
                : deliveryAttemptRepository.findByCommunicationIdOrderByAttemptNumberAsc(comm.getId()).stream().map(this::mapAttemptToDto).collect(Collectors.toList());

        return RecruitmentCommunicationDto.builder()
                .id(comm.getId())
                .companyId(comm.getCompanyId())
                .applicationId(comm.getApplicationId())
                .candidateId(comm.getCandidateId())
                .senderUserId(comm.getSenderUserId())
                .senderType(comm.getSenderType())
                .senderName(comm.getSenderName())
                .recipientUserId(comm.getRecipientUserId())
                .recipientEmail(comm.getRecipientEmail())
                .recipientName(comm.getRecipientName())
                .channel(comm.getChannel())
                .category(comm.getCategory())
                .subject(comm.getSubject())
                .content(comm.getContent())
                .templateKey(comm.getTemplateKey())
                .deliveryStatus(comm.getDeliveryStatus())
                .relatedInterviewId(comm.getRelatedInterviewId())
                .relatedOfferId(comm.getRelatedOfferId())
                .relatedPreHireCaseId(comm.getRelatedPreHireCaseId())
                .isCandidateFacing(comm.getIsCandidateFacing())
                .isConfidential(comm.getIsConfidential())
                .readAt(comm.getReadAt())
                .failureReason(comm.getFailureReason())
                .retryCount(comm.getRetryCount())
                .maxRetries(comm.getMaxRetries())
                .nextRetryAt(comm.getNextRetryAt())
                .idempotencyKey(comm.getIdempotencyKey())
                .createdAt(comm.getCreatedAt())
                .updatedAt(comm.getUpdatedAt())
                .deliveryAttempts(attemptDtos)
                .build();
    }

    private RecruitmentCommunicationDeliveryAttemptDto mapAttemptToDto(RecruitmentCommunicationDeliveryAttempt attempt) {
        return RecruitmentCommunicationDeliveryAttemptDto.builder()
                .id(attempt.getId())
                .communicationId(attempt.getCommunication() != null ? attempt.getCommunication().getId() : null)
                .companyId(attempt.getCompanyId())
                .attemptNumber(attempt.getAttemptNumber())
                .channel(attempt.getChannel())
                .attemptedAt(attempt.getAttemptedAt())
                .deliveryStatus(attempt.getDeliveryStatus())
                .providerMessageId(attempt.getProviderMessageId())
                .providerResponse(attempt.getProviderResponse())
                .errorMessage(attempt.getErrorMessage())
                .isResend(attempt.getIsResend())
                .actorUserId(attempt.getActorUserId())
                .createdAt(attempt.getCreatedAt())
                .build();
    }

    private void emitOutboxEvent(EventType eventType, RecruitmentCommunication comm, Long actorUserId) {
        TransactionalOutboxService outboxService = transactionalOutboxServiceProvider != null
                ? transactionalOutboxServiceProvider.getIfAvailable() : null;
        if (outboxService == null || comm == null) {
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("communicationId", comm.getId());
        payload.put("companyId", comm.getCompanyId());
        payload.put("applicationId", comm.getApplicationId());
        payload.put("recipientUserId", comm.getRecipientUserId());
        payload.put("channel", comm.getChannel() != null ? comm.getChannel().name() : null);
        payload.put("status", comm.getDeliveryStatus() != null ? comm.getDeliveryStatus().name() : null);
        payload.put("attemptCount", comm.getDeliveryAttempts() != null ? comm.getDeliveryAttempts().size() : comm.getRetryCount());
        payload.put("actorUserId", actorUserId);
        payload.put("sentAt", LocalDateTime.now().toString());

        outboxService.recordEvent(
                eventType,
                "RECRUITMENT_COMMUNICATION",
                comm.getId(),
                actorUserId,
                String.valueOf(comm.getCompanyId()),
                UUID.randomUUID().toString(),
                payload
        );
    }

    private void enforceFeatureAccess(Long companyId, String featureCode, String featureName) {
        if (companyId == null || entitlementEvaluationServiceProvider == null || billingAccountRepositoryProvider == null) {
            return;
        }
        BillingAccountRepository billingRepo = billingAccountRepositoryProvider.getIfAvailable();
        EntitlementEvaluationService entitlementService = entitlementEvaluationServiceProvider.getIfAvailable();
        if (billingRepo == null || entitlementService == null) {
            return;
        }
        Optional<BillingAccountEntity> accountOpt = billingRepo.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            if (!entitlementService.hasCapability(billingAccountId, featureCode)) {
                throw new FeatureNotEntitledException(featureCode, billingAccountId,
                        "Company subscription is not entitled to " + featureName + " [" + featureCode + "]");
            }
        }
    }
}

