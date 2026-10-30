package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.service.CompensationRulesEngine;
import com.hyrrapp.modules.recruitment.service.JobOfferService;
import com.hyrrapp.modules.recruitment.service.OfferDeliveryAndNegotiationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class OfferDeliveryAndNegotiationServiceImpl implements OfferDeliveryAndNegotiationService {

    private final JobOfferRepository jobOfferRepository;
    private final JobOfferActionRepository jobOfferActionRepository;
    private final OfferDeliveryAttemptRepository offerDeliveryAttemptRepository;
    private final OfferNegotiationRepository offerNegotiationRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final JobOfferService jobOfferService;
    private final CompensationRulesEngine compensationRulesEngine;

    private final ObjectProvider<ApplicationLifecycleEngine> applicationLifecycleEngineProvider;
    private final ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    @Autowired(required = false)
    @Setter
    private ObjectProvider<TransactionalOutboxService> transactionalOutboxServiceProvider;

    // ─── 1. INITIATE DELIVERY ───

    @Override
    @Transactional
    public OfferDeliveryAttemptDto initiateDelivery(Long companyId, Long offerId, OfferDeliveryRequest request, String username) {
        User user = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        // Idempotency check: if already attempted with this key, return recorded attempt
        Optional<OfferDeliveryAttempt> existingAttempt = offerDeliveryAttemptRepository.findByIdempotencyKey(request.getIdempotencyKey());
        if (existingAttempt.isPresent()) {
            log.info("Idempotent delivery request detected for key: {}", request.getIdempotencyKey());
            return mapDeliveryAttemptToDto(existingAttempt.get());
        }

        // Validate eligibility via Module 25 contract
        OfferDeliveryEligibilityResponse eligibility = jobOfferService.getDeliveryEligibility(companyId, offerId, username);
        if (!eligibility.isEligibleForDelivery()) {
            throw new IllegalStateException("Cannot deliver offer: " + String.join("; ", eligibility.getIneligibilityReasons()));
        }

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        User candidate = userRepository.findById(offer.getCandidateId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with id: " + offer.getCandidateId()));

        String recipientEmail = request.getRecipientEmailOverride() != null && !request.getRecipientEmailOverride().isBlank()
                ? request.getRecipientEmailOverride().trim()
                : candidate.getEmail();

        String prevStatus = offer.getStatus().name();
        offer.setStatus(OfferStatus.EXTENDED);
        offer.setExtendedAt(LocalDateTime.now());
        offer.setDecisionDate(null);
        JobOffer savedOffer = jobOfferRepository.save(offer);

        emitOutboxEvent(EventType.JOB_OFFER_DELIVERED, savedOffer, user.getId(), companyId);

        String providerMessageId = "SYS-OFFER-" + UUID.randomUUID();
        DeliveryAttemptStatus attemptStatus = DeliveryAttemptStatus.DELIVERED;
        String errorMessage = null;

        // Dispatch Email
        EmailCommunicationService emailService = emailCommunicationServiceProvider.getIfAvailable();
        if (emailService != null) {
            try {
                Map<String, Object> vars = new HashMap<>();
                vars.put("offerId", savedOffer.getId());
                vars.put("baseSalary", savedOffer.getBaseSalary());
                vars.put("currency", savedOffer.getCurrency());
                vars.put("expirationDate", savedOffer.getExpirationDate() != null ? savedOffer.getExpirationDate().toString() : "");
                vars.put("customMessage", request.getCustomMessage() != null ? request.getCustomMessage() : "");

                EmailResponse emailResp = emailService.sendEmail(SendEmailRequest.builder()
                        .userId(candidate.getId())
                        .recipientEmail(recipientEmail)
                        .recipientName(candidate.getName())
                        .emailType(EmailType.OFFER_DELIVERED)
                        .subject("Formal Employment Offer Extended")
                        .idempotencyKey(request.getIdempotencyKey())
                        .relatedResourceType("OFFER")
                        .relatedResourceId(savedOffer.getId())
                        .templateVariables(vars)
                        .build());
                if (emailResp != null && emailResp.getProviderMessageId() != null) {
                    providerMessageId = emailResp.getProviderMessageId();
                }
            } catch (Exception e) {
                log.warn("Failed to dispatch offer delivery email: {}", e.getMessage());
                attemptStatus = DeliveryAttemptStatus.FAILED;
                errorMessage = e.getMessage();
            }
        }

        // Dispatch In-App Notification
        NotificationService notifService = notificationServiceProvider.getIfAvailable();
        if (notifService != null) {
            try {
                notifService.createNotification(CreateNotificationCommand.builder()
                        .userId(candidate.getId())
                        .type(NotificationType.OFFER_DELIVERED)
                        .title("Employment Offer Received")
                        .message("An employment offer has been extended to you.")
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(savedOffer.getApplicationId())
                        .idempotencyKey("notif-deliv-" + request.getIdempotencyKey())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to send candidate offer notification: {}", e.getMessage());
            }
        }

        OfferDeliveryAttempt attempt = OfferDeliveryAttempt.builder()
                .offerId(savedOffer.getId())
                .companyId(companyId)
                .candidateId(candidate.getId())
                .deliveryChannel(request.getDeliveryChannel() != null ? request.getDeliveryChannel() : "EMAIL")
                .recipientEmail(recipientEmail)
                .idempotencyKey(request.getIdempotencyKey())
                .status(attemptStatus)
                .providerMessageId(providerMessageId)
                .isResend(false)
                .attemptTimestamp(LocalDateTime.now())
                .deliveredTimestamp(attemptStatus == DeliveryAttemptStatus.DELIVERED ? LocalDateTime.now() : null)
                .errorMessage(errorMessage)
                .initiatedByUserId(user.getId())
                .build();
        OfferDeliveryAttempt savedAttempt = offerDeliveryAttemptRepository.save(attempt);

        recordAction(savedOffer.getId(), JobOfferActionType.DELIVERED, user,
                prevStatus, savedOffer.getStatus().name(),
                "Offer delivered to " + recipientEmail + " via " + attempt.getDeliveryChannel());

        log.info("Successfully delivered offer ID {} to candidate {} by {}", savedOffer.getId(), recipientEmail, user.getEmail());
        return mapDeliveryAttemptToDto(savedAttempt);
    }

    // ─── 2. RESEND OFFER ───

    @Override
    @Transactional
    public OfferDeliveryAttemptDto resendOffer(Long companyId, Long offerId, OfferDeliveryRequest request, String username) {
        User user = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        Optional<OfferDeliveryAttempt> existingAttempt = offerDeliveryAttemptRepository.findByIdempotencyKey(request.getIdempotencyKey());
        if (existingAttempt.isPresent()) {
            return mapDeliveryAttemptToDto(existingAttempt.get());
        }

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (offer.getStatus() != OfferStatus.EXTENDED && offer.getStatus() != OfferStatus.APPROVED) {
            throw new IllegalStateException("Cannot resend offer in status: " + offer.getStatus() + "; must be EXTENDED or APPROVED");
        }
        if (offer.isExpired()) {
            throw new IllegalStateException("Cannot resend expired offer. Please extend the expiration deadline first.");
        }
        if (Boolean.TRUE.equals(offer.getIsSuperseded())) {
            throw new IllegalStateException("Cannot resend superseded offer.");
        }

        User candidate = userRepository.findById(offer.getCandidateId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with id: " + offer.getCandidateId()));

        String recipientEmail = request.getRecipientEmailOverride() != null && !request.getRecipientEmailOverride().isBlank()
                ? request.getRecipientEmailOverride().trim()
                : candidate.getEmail();

        String providerMessageId = "SYS-RESEND-" + UUID.randomUUID();
        DeliveryAttemptStatus attemptStatus = DeliveryAttemptStatus.DELIVERED;
        String errorMessage = null;

        EmailCommunicationService emailService = emailCommunicationServiceProvider.getIfAvailable();
        if (emailService != null) {
            try {
                Map<String, Object> vars = new HashMap<>();
                vars.put("offerId", offer.getId());
                vars.put("baseSalary", offer.getBaseSalary());
                vars.put("currency", offer.getCurrency());
                vars.put("expirationDate", offer.getExpirationDate() != null ? offer.getExpirationDate().toString() : "");
                vars.put("customMessage", request.getCustomMessage() != null ? request.getCustomMessage() : "");
                vars.put("isResend", true);

                EmailResponse emailResp = emailService.sendEmail(SendEmailRequest.builder()
                        .userId(candidate.getId())
                        .recipientEmail(recipientEmail)
                        .recipientName(candidate.getName())
                        .emailType(EmailType.OFFER_DELIVERED)
                        .subject("Reminder: Formal Employment Offer Extended")
                        .idempotencyKey(request.getIdempotencyKey())
                        .relatedResourceType("OFFER")
                        .relatedResourceId(offer.getId())
                        .templateVariables(vars)
                        .build());
                if (emailResp != null && emailResp.getProviderMessageId() != null) {
                    providerMessageId = emailResp.getProviderMessageId();
                }
            } catch (Exception e) {
                log.warn("Failed to resend offer email: {}", e.getMessage());
                attemptStatus = DeliveryAttemptStatus.FAILED;
                errorMessage = e.getMessage();
            }
        }

        OfferDeliveryAttempt attempt = OfferDeliveryAttempt.builder()
                .offerId(offer.getId())
                .companyId(companyId)
                .candidateId(candidate.getId())
                .deliveryChannel(request.getDeliveryChannel() != null ? request.getDeliveryChannel() : "EMAIL")
                .recipientEmail(recipientEmail)
                .idempotencyKey(request.getIdempotencyKey())
                .status(attemptStatus)
                .providerMessageId(providerMessageId)
                .isResend(true)
                .attemptTimestamp(LocalDateTime.now())
                .deliveredTimestamp(attemptStatus == DeliveryAttemptStatus.DELIVERED ? LocalDateTime.now() : null)
                .errorMessage(errorMessage)
                .initiatedByUserId(user.getId())
                .build();
        OfferDeliveryAttempt savedAttempt = offerDeliveryAttemptRepository.save(attempt);

        recordAction(offer.getId(), JobOfferActionType.RESENT, user,
                offer.getStatus().name(), offer.getStatus().name(),
                "Offer resent to " + recipientEmail);

        return mapDeliveryAttemptToDto(savedAttempt);
    }

    // ─── 3. DELIVERY HISTORY ───

    @Override
    @Transactional(readOnly = true)
    public List<OfferDeliveryAttemptDto> getDeliveryHistory(Long companyId, Long offerId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        List<OfferDeliveryAttempt> attempts = offerDeliveryAttemptRepository.findByOfferIdOrderByAttemptTimestampDesc(offer.getId());
        return attempts.stream().map(this::mapDeliveryAttemptToDto).toList();
    }

    // ─── 4. CANDIDATE OFFERS LIST ───

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CandidateOfferDetailDto> getCandidateOffers(String candidateEmail, Pageable pageable) {
        User candidate = userRepository.findByEmail(candidateEmail)
                .orElseThrow(() -> new UnauthorizedException("Candidate account not found: " + candidateEmail));

        Page<JobOffer> page = jobOfferRepository.findByCandidateIdAndIsSupersededFalse(candidate.getId(), pageable);
        return PageResponse.of(page.map(this::mapToCandidateDetailDto));
    }

    // ─── 5. CANDIDATE GET OFFER DETAIL ───

    @Override
    @Transactional
    public CandidateOfferDetailDto getCandidateOffer(Long offerId, String candidateEmail) {
        User candidate = userRepository.findByEmail(candidateEmail)
                .orElseThrow(() -> new UnauthorizedException("Candidate account not found: " + candidateEmail));

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!candidate.getId().equals(offer.getCandidateId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to authenticated candidate");
        }

        // Record initial or subsequent candidate view
        if (offer.getCandidateViewedAt() == null) {
            offer.setCandidateViewedAt(LocalDateTime.now());
            offer.setCandidateViewCount(1);
            recordAction(offer.getId(), JobOfferActionType.VIEWED_BY_CANDIDATE, candidate,
                    offer.getStatus().name(), offer.getStatus().name(), "Candidate viewed offer details for the first time");
            offer = jobOfferRepository.save(offer);
        } else {
            offer.setCandidateViewCount((offer.getCandidateViewCount() != null ? offer.getCandidateViewCount() : 0) + 1);
            offer = jobOfferRepository.save(offer);
        }

        return mapToCandidateDetailDto(offer);
    }

    // ─── 6. RECORD CANDIDATE VIEW ───

    @Override
    @Transactional
    public void recordCandidateOfferView(Long offerId, String candidateEmail) {
        User candidate = userRepository.findByEmail(candidateEmail)
                .orElseThrow(() -> new UnauthorizedException("Candidate account not found: " + candidateEmail));

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!candidate.getId().equals(offer.getCandidateId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to authenticated candidate");
        }

        if (offer.getCandidateViewedAt() == null) {
            offer.setCandidateViewedAt(LocalDateTime.now());
        }
        offer.setCandidateViewCount((offer.getCandidateViewCount() != null ? offer.getCandidateViewCount() : 0) + 1);
        jobOfferRepository.save(offer);

        recordAction(offer.getId(), JobOfferActionType.VIEWED_BY_CANDIDATE, candidate,
                offer.getStatus().name(), offer.getStatus().name(), "Candidate viewed offer");
    }

    // ─── 7. SUBMIT COUNTERPROPOSAL ───

    @Override
    @Transactional
    public OfferNegotiationProposalDto submitCounterproposal(Long offerId, CandidateCounterproposalRequest request, String candidateEmail) {
        User candidate = userRepository.findByEmail(candidateEmail)
                .orElseThrow(() -> new UnauthorizedException("Candidate account not found: " + candidateEmail));

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!candidate.getId().equals(offer.getCandidateId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to authenticated candidate");
        }
        if (offer.getStatus() != OfferStatus.EXTENDED && offer.getStatus() != OfferStatus.NEGOTIATION_IN_PROGRESS) {
            throw new IllegalStateException("Counterproposals can only be submitted for EXTENDED offers; current status is: " + offer.getStatus());
        }
        if (offer.isExpired()) {
            throw new IllegalStateException("Cannot counter-propose on an expired offer.");
        }
        if (request.getProposedBaseSalary() == null || request.getProposedBaseSalary().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Proposed base salary must be strictly greater than zero");
        }

        // Validate compensation rule constraints
        compensationRulesEngine.validateCompensation(
                offer.getJobId(),
                request.getProposedBaseSalary(),
                request.getCurrency() != null ? request.getCurrency() : offer.getCurrency(),
                request.getPayPeriod() != null ? request.getPayPeriod() : offer.getPayPeriod(),
                request.getProposedVariableCompensation(),
                request.getProposedSignOnBonus()
        );

        long existingCount = offerNegotiationRepository.countByOfferId(offer.getId());
        int roundNumber = (int) existingCount + 1;

        OfferNegotiation negotiation = OfferNegotiation.builder()
                .offerId(offer.getId())
                .roundNumber(roundNumber)
                .counterBaseSalary(request.getProposedBaseSalary())
                .counterCurrency(request.getCurrency() != null ? request.getCurrency() : offer.getCurrency())
                .counterPayPeriod(request.getPayPeriod() != null ? request.getPayPeriod() : offer.getPayPeriod())
                .counterVariableCompensation(request.getProposedVariableCompensation())
                .counterSignOnBonus(request.getProposedSignOnBonus())
                .counterProposedStartDate(request.getProposedStartDate())
                .candidateNotes(request.getComments())
                .status("PENDING_REVIEW")
                .submittedByUserId(candidate.getId())
                .build();
        OfferNegotiation savedNegotiation = offerNegotiationRepository.save(negotiation);

        String prevStatus = offer.getStatus().name();
        offer.setStatus(OfferStatus.NEGOTIATION_IN_PROGRESS);
        jobOfferRepository.save(offer);

        emitOutboxEvent(EventType.JOB_OFFER_REVISION_REQUESTED, offer, candidate.getId(), offer.getCompanyId());

        recordAction(offer.getId(), JobOfferActionType.COUNTERPROPOSAL_SUBMITTED, candidate,
                prevStatus, offer.getStatus().name(),
                "Candidate submitted counterproposal round #" + roundNumber + ": base=" + request.getProposedBaseSalary() + " " + negotiation.getCounterCurrency());

        // Notify Recruiter
        NotificationService notifService = notificationServiceProvider.getIfAvailable();
        if (notifService != null) {
            try {
                notifService.createNotification(CreateNotificationCommand.builder()
                        .userId(offer.getCreatedByUserId())
                        .type(NotificationType.OFFER_NEGOTIATION_SUBMITTED)
                        .title("Offer Counterproposal Submitted")
                        .message("Candidate " + candidate.getName() + " submitted a counterproposal for offer #" + offer.getId())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(offer.getApplicationId())
                        .idempotencyKey("notif-counter-" + savedNegotiation.getId())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to notify recruiter of counterproposal: {}", e.getMessage());
            }
        }

        return mapNegotiationToDto(savedNegotiation);
    }

    // ─── 8. GET NEGOTIATIONS FOR OFFER ───

    @Override
    @Transactional(readOnly = true)
    public List<OfferNegotiationProposalDto> getNegotiationsForOffer(Long companyId, Long offerId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        List<OfferNegotiation> negotiations = offerNegotiationRepository.findByOfferIdOrderByRoundNumberDesc(offer.getId());
        return negotiations.stream().map(this::mapNegotiationToDto).toList();
    }

    // ─── 9. RESPOND TO COUNTERPROPOSAL ───

    @Override
    @Transactional
    public OfferNegotiationProposalDto respondToCounterproposal(Long companyId, Long proposalId, EmployerNegotiationResponseRequest request, String username) {
        User user = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        OfferNegotiation negotiation = offerNegotiationRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("OfferNegotiation not found with id: " + proposalId));

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(negotiation.getOfferId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + negotiation.getOfferId()));

        String action = request.getAction() != null ? request.getAction().toUpperCase().trim() : "";
        negotiation.setReviewedByUserId(user.getId());
        negotiation.setReviewedAt(LocalDateTime.now());
        negotiation.setEmployerResponse(request.getReviewNotes());

        switch (action) {
            case "ACCEPT" -> {
                negotiation.setStatus("ACCEPTED");
                if (request.getRevisedOfferRequest() != null) {
                    JobOfferDto superseded = jobOfferService.supersedeOffer(companyId, offer.getId(), request.getRevisedOfferRequest(), username);
                    negotiation.setSupersededOfferId(superseded.getId());
                } else {
                    // Update offer terms directly to match accepted counter
                    offer.setBaseSalary(negotiation.getCounterBaseSalary());
                    if (negotiation.getCounterCurrency() != null) {
                        offer.setCurrency(negotiation.getCounterCurrency());
                    }
                    if (negotiation.getCounterPayPeriod() != null) {
                        offer.setPayPeriod(negotiation.getCounterPayPeriod());
                    }
                    if (negotiation.getCounterVariableCompensation() != null) {
                        offer.setVariableCompensation(negotiation.getCounterVariableCompensation());
                    }
                    if (negotiation.getCounterSignOnBonus() != null) {
                        offer.setSignOnBonus(negotiation.getCounterSignOnBonus());
                    }
                    if (negotiation.getCounterProposedStartDate() != null) {
                        offer.setProposedStartDate(negotiation.getCounterProposedStartDate());
                    }
                    offer.setStatus(OfferStatus.EXTENDED);
                    jobOfferRepository.save(offer);
                }
                recordAction(offer.getId(), JobOfferActionType.COUNTERPROPOSAL_ACCEPTED, user,
                        offer.getStatus().name(), OfferStatus.EXTENDED.name(),
                        "Employer accepted counterproposal round #" + negotiation.getRoundNumber() + ": " + request.getReviewNotes());
            }
            case "REJECT" -> {
                negotiation.setStatus("REJECTED");
                if (!offer.isExpired()) {
                    offer.setStatus(OfferStatus.EXTENDED);
                    jobOfferRepository.save(offer);
                }
                recordAction(offer.getId(), JobOfferActionType.COUNTERPROPOSAL_REJECTED, user,
                        offer.getStatus().name(), offer.getStatus().name(),
                        "Employer rejected counterproposal round #" + negotiation.getRoundNumber() + ": " + request.getReviewNotes());
            }
            case "COUNTER" -> {
                negotiation.setStatus("COUNTERED");
                if (request.getRevisedOfferRequest() != null) {
                    JobOfferDto superseded = jobOfferService.supersedeOffer(companyId, offer.getId(), request.getRevisedOfferRequest(), username);
                    negotiation.setSupersededOfferId(superseded.getId());
                }
                recordAction(offer.getId(), JobOfferActionType.COUNTERPROPOSAL_SUBMITTED, user,
                        offer.getStatus().name(), offer.getStatus().name(),
                        "Employer submitted counter-response round #" + negotiation.getRoundNumber() + ": " + request.getReviewNotes());
            }
            default -> throw new IllegalArgumentException("Unsupported negotiation action: '" + action + "'. Must be ACCEPT, REJECT, or COUNTER.");
        }

        OfferNegotiation saved = offerNegotiationRepository.save(negotiation);

        // Notify Candidate
        NotificationService notifService = notificationServiceProvider.getIfAvailable();
        if (notifService != null) {
            try {
                notifService.createNotification(CreateNotificationCommand.builder()
                        .userId(offer.getCandidateId())
                        .type(NotificationType.OFFER_NEGOTIATION_SUBMITTED)
                        .title("Employer Responded to Offer Negotiation")
                        .message("The hiring team responded to your counterproposal with action: " + action)
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(offer.getApplicationId())
                        .idempotencyKey("notif-neg-resp-" + saved.getId())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to notify candidate of negotiation response: {}", e.getMessage());
            }
        }

        return mapNegotiationToDto(saved);
    }

    // ─── 10. ACCEPT OFFER ───

    @Override
    @Transactional
    public CandidateOfferDetailDto acceptOffer(Long offerId, CandidateOfferResponseRequest request, String candidateEmail) {
        User candidate = userRepository.findByEmail(candidateEmail)
                .orElseThrow(() -> new UnauthorizedException("Candidate account not found: " + candidateEmail));

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!candidate.getId().equals(offer.getCandidateId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to authenticated candidate");
        }
        if (offer.getStatus() != OfferStatus.EXTENDED && offer.getStatus() != OfferStatus.NEGOTIATION_IN_PROGRESS) {
            throw new IllegalStateException("Cannot accept offer in status: " + offer.getStatus() + "; must be EXTENDED");
        }
        if (offer.isExpired()) {
            throw new IllegalStateException("Cannot accept expired offer. Expiration date was: " + offer.getExpirationDate());
        }

        String prevStatus = offer.getStatus().name();
        offer.setStatus(OfferStatus.ACCEPTED);
        offer.setAcceptedAt(LocalDateTime.now());
        offer.setDecisionDate(LocalDateTime.now());
        JobOffer savedOffer = jobOfferRepository.save(offer);

        emitOutboxEvent(EventType.JOB_OFFER_ACCEPTED, savedOffer, candidate.getId(), savedOffer.getCompanyId());

        recordAction(savedOffer.getId(), JobOfferActionType.ACCEPTED, candidate,
                prevStatus, savedOffer.getStatus().name(),
                "Candidate formally accepted employment offer");

        // Canonical Module 14 Lifecycle Transition to HIRED
        ApplicationLifecycleEngine lifecycleEngine = applicationLifecycleEngineProvider.getIfAvailable();
        if (lifecycleEngine != null) {
            try {
                lifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(savedOffer.getApplicationId())
                        .targetStatus(ApplicationStatus.HIRED)
                        .actorEmail(candidateEmail)
                        .actorRole("CANDIDATE")
                        .candidateInitiated(true)
                        .reason("Candidate accepted formal employment offer #" + savedOffer.getId())
                        .notes("Accepted at " + savedOffer.getAcceptedAt())
                        .build());
                log.info("Transitioned application ID {} to HIRED following candidate offer acceptance", savedOffer.getApplicationId());
            } catch (Exception e) {
                log.error("Failed to execute lifecycle transition to HIRED for application {}: {}", savedOffer.getApplicationId(), e.getMessage(), e);
                throw new IllegalStateException("Failed to update application lifecycle to HIRED: " + e.getMessage(), e);
            }
        }

        // Notify Hiring Team
        NotificationService notifService = notificationServiceProvider.getIfAvailable();
        if (notifService != null) {
            try {
                notifService.createNotification(CreateNotificationCommand.builder()
                        .userId(savedOffer.getCreatedByUserId())
                        .type(NotificationType.OFFER_ACCEPTED)
                        .title("Offer Accepted!")
                        .message("Candidate " + candidate.getName() + " has formally accepted the offer.")
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(savedOffer.getApplicationId())
                        .idempotencyKey("notif-accept-" + savedOffer.getId())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to notify recruiter of offer acceptance: {}", e.getMessage());
            }
        }

        return mapToCandidateDetailDto(savedOffer);
    }

    // ─── 11. DECLINE OFFER ───

    @Override
    @Transactional
    public CandidateOfferDetailDto declineOffer(Long offerId, CandidateOfferResponseRequest request, String candidateEmail) {
        User candidate = userRepository.findByEmail(candidateEmail)
                .orElseThrow(() -> new UnauthorizedException("Candidate account not found: " + candidateEmail));

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!candidate.getId().equals(offer.getCandidateId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to authenticated candidate");
        }
        if (offer.getStatus() != OfferStatus.EXTENDED && offer.getStatus() != OfferStatus.NEGOTIATION_IN_PROGRESS) {
            throw new IllegalStateException("Cannot decline offer in status: " + offer.getStatus() + "; must be EXTENDED");
        }

        String prevStatus = offer.getStatus().name();
        offer.setStatus(OfferStatus.DECLINED);
        offer.setDeclineReason(request.getDeclineReason());
        offer.setDecisionDate(LocalDateTime.now());
        JobOffer savedOffer = jobOfferRepository.save(offer);

        emitOutboxEvent(EventType.JOB_OFFER_REJECTED, savedOffer, candidate.getId(), savedOffer.getCompanyId());

        recordAction(savedOffer.getId(), JobOfferActionType.DECLINED, candidate,
                prevStatus, savedOffer.getStatus().name(),
                "Candidate declined offer: " + (request.getDeclineReason() != null ? request.getDeclineReason() : "No reason provided"));

        // Module 14 Lifecycle Transition to REJECTED (Candidate Rejected Offer)
        ApplicationLifecycleEngine lifecycleEngine = applicationLifecycleEngineProvider.getIfAvailable();
        if (lifecycleEngine != null) {
            try {
                lifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(savedOffer.getApplicationId())
                        .targetStatus(ApplicationStatus.REJECTED)
                        .actorEmail(candidateEmail)
                        .actorRole("CANDIDATE")
                        .candidateInitiated(true)
                        .reason("Candidate declined employment offer: " + request.getDeclineReason())
                        .notes("Offer #" + savedOffer.getId() + " declined at " + savedOffer.getDecisionDate())
                        .build());
                log.info("Transitioned application ID {} to REJECTED following candidate decline", savedOffer.getApplicationId());
            } catch (Exception e) {
                log.warn("Could not transition application status following candidate decline: {}", e.getMessage());
            }
        }

        // Notify Recruiter
        NotificationService notifService = notificationServiceProvider.getIfAvailable();
        if (notifService != null) {
            try {
                notifService.createNotification(CreateNotificationCommand.builder()
                        .userId(savedOffer.getCreatedByUserId())
                        .type(NotificationType.OFFER_DECLINED)
                        .title("Offer Declined")
                        .message("Candidate " + candidate.getName() + " declined the offer.")
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(savedOffer.getApplicationId())
                        .idempotencyKey("notif-decline-" + savedOffer.getId())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to notify recruiter of declined offer: {}", e.getMessage());
            }
        }

        return mapToCandidateDetailDto(savedOffer);
    }

    // ─── 12. WITHDRAW OFFER ───

    @Override
    @Transactional
    public JobOfferDto withdrawOffer(Long companyId, Long offerId, OfferWithdrawalRequest request, String username) {
        User user = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (offer.getStatus() == OfferStatus.ACCEPTED) {
            throw new IllegalStateException("Cannot withdraw an offer that has already been ACCEPTED by candidate.");
        }
        if (offer.getStatus() == OfferStatus.WITHDRAWN) {
            return mapOfferToDto(offer);
        }

        String prevStatus = offer.getStatus().name();
        offer.setStatus(OfferStatus.WITHDRAWN);
        offer.setWithdrawnAt(LocalDateTime.now());
        offer.setWithdrawnByUserId(user.getId());
        offer.setWithdrawnReason(request.getWithdrawalReason());
        JobOffer savedOffer = jobOfferRepository.save(offer);

        recordAction(savedOffer.getId(), JobOfferActionType.WITHDRAWN, user,
                prevStatus, savedOffer.getStatus().name(),
                "Offer withdrawn: " + request.getWithdrawalReason());

        // Notify Candidate
        NotificationService notifService = notificationServiceProvider.getIfAvailable();
        if (notifService != null) {
            try {
                notifService.createNotification(CreateNotificationCommand.builder()
                        .userId(savedOffer.getCandidateId())
                        .type(NotificationType.OFFER_WITHDRAWN)
                        .title("Offer Rescinded")
                        .message("Your employment offer has been withdrawn.")
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(savedOffer.getApplicationId())
                        .idempotencyKey("notif-withdraw-" + savedOffer.getId())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to notify candidate of offer withdrawal: {}", e.getMessage());
            }
        }

        return mapOfferToDto(savedOffer);
    }

    // ─── 13. EXTEND DEADLINE ───

    @Override
    @Transactional
    public JobOfferDto extendDeadline(Long companyId, Long offerId, OfferDeadlineExtensionRequest request, String username) {
        User user = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (request.getNewExpirationDate() == null || !request.getNewExpirationDate().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("New expiration date must be in the future");
        }

        String prevStatus = offer.getStatus().name();
        // If re-opening an expired offer, transition back to EXTENDED
        if (offer.getStatus() == OfferStatus.EXPIRED) {
            offer.setStatus(OfferStatus.EXTENDED);
        }

        offer.setExpirationDate(request.getNewExpirationDate());
        offer.setExtensionReason(request.getReason());
        offer.setExtendedByUserId(user.getId());
        JobOffer savedOffer = jobOfferRepository.save(offer);

        recordAction(savedOffer.getId(), JobOfferActionType.DEADLINE_EXTENDED, user,
                prevStatus, savedOffer.getStatus().name(),
                "Deadline extended to " + request.getNewExpirationDate() + ": " + request.getReason());

        // Notify Candidate
        NotificationService notifService = notificationServiceProvider.getIfAvailable();
        if (notifService != null) {
            try {
                notifService.createNotification(CreateNotificationCommand.builder()
                        .userId(savedOffer.getCandidateId())
                        .type(NotificationType.OFFER_DEADLINE_EXTENDED)
                        .title("Offer Deadline Extended")
                        .message("Your offer response deadline has been extended to " + request.getNewExpirationDate())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(savedOffer.getApplicationId())
                        .idempotencyKey("notif-ext-" + savedOffer.getId() + "-" + request.getNewExpirationDate())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to notify candidate of deadline extension: {}", e.getMessage());
            }
        }

        return mapOfferToDto(savedOffer);
    }

    // ─── 14. EXPIRATION BACKGROUND PROCESSOR ───

    @Override
    @Transactional
    public int processExpiredOffers() {
        LocalDateTime now = LocalDateTime.now();
        List<JobOffer> extendedExpired = jobOfferRepository.findByStatusAndExpirationDateBeforeAndIsSupersededFalse(
                OfferStatus.EXTENDED, now);

        List<JobOffer> negExpired = jobOfferRepository.findByStatusAndExpirationDateBeforeAndIsSupersededFalse(
                OfferStatus.NEGOTIATION_IN_PROGRESS, now);

        List<JobOffer> allExpired = new ArrayList<>();
        allExpired.addAll(extendedExpired);
        allExpired.addAll(negExpired);

        int count = 0;
        for (JobOffer offer : allExpired) {
            String prevStatus = offer.getStatus().name();
            offer.setStatus(OfferStatus.EXPIRED);
            jobOfferRepository.save(offer);

            emitOutboxEvent(EventType.JOB_OFFER_EXPIRED, offer, null, offer.getCompanyId());

            recordSystemAction(offer.getId(), JobOfferActionType.EXPIRED,
                    prevStatus, OfferStatus.EXPIRED.name(),
                    "Offer automatically expired by deadline enforcement engine (deadline was " + offer.getExpirationDate() + ")");

            NotificationService notifService = notificationServiceProvider.getIfAvailable();
            if (notifService != null) {
                try {
                    notifService.createNotification(CreateNotificationCommand.builder()
                            .userId(offer.getCandidateId())
                            .type(NotificationType.OFFER_EXPIRED)
                            .title("Employment Offer Expired")
                            .message("The response deadline for your employment offer has passed.")
                            .relatedResourceType(RelatedResourceType.APPLICATION)
                            .relatedResourceId(offer.getApplicationId())
                            .idempotencyKey("notif-exp-" + offer.getId())
                            .build());
                } catch (Exception e) {
                    log.warn("Failed to send expiration notification for offer {}: {}", offer.getId(), e.getMessage());
                }
            }
            count++;
        }

        if (count > 0) {
            log.info("Expired {} job offers due to deadline expiration", count);
        }
        return count;
    }

    // ─── PRIVATE HELPERS & MAPPERS ───

    private User getAuthenticatedRecruiter(String username) {
        User user = userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));
        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Access denied: candidate accounts cannot manage offer delivery operations");
        }
        return user;
    }

    private void recordAction(Long offerId, JobOfferActionType actionType, User actor,
                              String prevStatus, String newStatus, String notes) {
        JobOfferAction action = JobOfferAction.builder()
                .offerId(offerId)
                .actionType(actionType)
                .actorId(actor.getId())
                .actorName(actor.getName())
                .actorEmail(actor.getEmail())
                .actorRole(actor.getRole().name())
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .notes(notes)
                .build();
        jobOfferActionRepository.save(action);
    }

    private void recordSystemAction(Long offerId, JobOfferActionType actionType,
                                    String prevStatus, String newStatus, String notes) {
        JobOfferAction action = JobOfferAction.builder()
                .offerId(offerId)
                .actionType(actionType)
                .actorId(0L)
                .actorName("SYSTEM_SCHEDULER")
                .actorEmail("system@hyrrapp.internal")
                .actorRole("SYSTEM")
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .notes(notes)
                .build();
        jobOfferActionRepository.save(action);
    }

    private OfferDeliveryAttemptDto mapDeliveryAttemptToDto(OfferDeliveryAttempt a) {
        return OfferDeliveryAttemptDto.builder()
                .id(a.getId())
                .offerId(a.getOfferId())
                .companyId(a.getCompanyId())
                .candidateId(a.getCandidateId())
                .deliveryChannel(a.getDeliveryChannel())
                .recipientEmail(a.getRecipientEmail())
                .idempotencyKey(a.getIdempotencyKey())
                .status(a.getStatus())
                .providerMessageId(a.getProviderMessageId())
                .isResend(a.getIsResend())
                .attemptTimestamp(a.getAttemptTimestamp())
                .deliveredTimestamp(a.getDeliveredTimestamp())
                .errorMessage(a.getErrorMessage())
                .initiatedByUserId(a.getInitiatedByUserId())
                .build();
    }

    private OfferNegotiationProposalDto mapNegotiationToDto(OfferNegotiation n) {
        return OfferNegotiationProposalDto.builder()
                .id(n.getId())
                .offerId(n.getOfferId())
                .roundNumber(n.getRoundNumber())
                .counterBaseSalary(n.getCounterBaseSalary())
                .counterCurrency(n.getCounterCurrency())
                .counterPayPeriod(n.getCounterPayPeriod())
                .counterVariableCompensation(n.getCounterVariableCompensation())
                .counterSignOnBonus(n.getCounterSignOnBonus())
                .counterProposedStartDate(n.getCounterProposedStartDate())
                .candidateNotes(n.getCandidateNotes())
                .employerResponse(n.getEmployerResponse())
                .status(n.getStatus())
                .submittedByUserId(n.getSubmittedByUserId())
                .reviewedByUserId(n.getReviewedByUserId())
                .reviewedAt(n.getReviewedAt())
                .supersededOfferId(n.getSupersededOfferId())
                .createdAt(n.getCreatedAt())
                .updatedAt(n.getUpdatedAt())
                .build();
    }

    private CandidateOfferDetailDto mapToCandidateDetailDto(JobOffer o) {
        String jobTitle = "Job Position";
        Optional<JobPosting> posting = jobPostingRepository.findById(o.getJobId());
        if (posting.isPresent()) {
            jobTitle = posting.get().getTitle();
        }

        String companyName = "Company";
        Optional<Company> company = companyRepository.findById(o.getCompanyId());
        if (company.isPresent()) {
            companyName = company.get().getName();
        }

        String candidateName = "Candidate";
        Optional<User> cand = userRepository.findById(o.getCandidateId());
        if (cand.isPresent()) {
            candidateName = cand.get().getName();
        }

        List<OfferNegotiation> negs = offerNegotiationRepository.findByOfferIdOrderByRoundNumberDesc(o.getId());
        List<OfferNegotiationProposalDto> negDtos = negs.stream().map(this::mapNegotiationToDto).toList();

        return CandidateOfferDetailDto.builder()
                .id(o.getId())
                .applicationId(o.getApplicationId())
                .jobId(o.getJobId())
                .jobTitle(jobTitle)
                .companyId(o.getCompanyId())
                .companyName(companyName)
                .candidateId(o.getCandidateId())
                .candidateName(candidateName)
                .status(o.getStatus())
                .baseSalary(o.getBaseSalary())
                .currency(o.getCurrency())
                .payPeriod(o.getPayPeriod())
                .variableCompensation(o.getVariableCompensation())
                .equityGrantDetails(o.getEquityGrantDetails())
                .signOnBonus(o.getSignOnBonus())
                .benefitsSummary(o.getBenefitsSummary())
                .specialConditions(o.getSpecialConditions())
                .proposedStartDate(o.getProposedStartDate())
                .employmentType(o.getEmploymentType())
                .offerLetterDocumentId(o.getOfferLetterDocumentId())
                .extendedAt(o.getExtendedAt())
                .expirationDate(o.getExpirationDate())
                .isExpired(o.isExpired())
                .candidateViewedAt(o.getCandidateViewedAt())
                .candidateViewCount(o.getCandidateViewCount() != null ? o.getCandidateViewCount() : 0)
                .negotiations(negDtos)
                .build();
    }

    private JobOfferDto mapOfferToDto(JobOffer o) {
        BigDecimal totalTargetCash = (o.getBaseSalary() != null ? o.getBaseSalary() : BigDecimal.ZERO)
                .add(o.getVariableCompensation() != null ? o.getVariableCompensation() : BigDecimal.ZERO)
                .add(o.getSignOnBonus() != null ? o.getSignOnBonus() : BigDecimal.ZERO);

        return JobOfferDto.builder()
                .id(o.getId())
                .applicationId(o.getApplicationId())
                .jobId(o.getJobId())
                .companyId(o.getCompanyId())
                .candidateId(o.getCandidateId())
                .decisionId(o.getDecisionId())
                .status(o.getStatus())
                .baseSalary(o.getBaseSalary())
                .currency(o.getCurrency())
                .payPeriod(o.getPayPeriod())
                .variableCompensation(o.getVariableCompensation())
                .signOnBonus(o.getSignOnBonus())
                .totalTargetCash(totalTargetCash)
                .equityGrantDetails(o.getEquityGrantDetails())
                .benefitsSummary(o.getBenefitsSummary())
                .specialConditions(o.getSpecialConditions())
                .proposedStartDate(o.getProposedStartDate())
                .employmentType(o.getEmploymentType())
                .offerLetterDocumentId(o.getOfferLetterDocumentId())
                .extendedAt(o.getExtendedAt())
                .expirationDate(o.getExpirationDate())
                .decisionDate(o.getDecisionDate())
                .candidateViewedAt(o.getCandidateViewedAt())
                .candidateViewCount(o.getCandidateViewCount())
                .acceptedAt(o.getAcceptedAt())
                .declineReason(o.getDeclineReason())
                .withdrawnAt(o.getWithdrawnAt())
                .withdrawnReason(o.getWithdrawnReason())
                .extensionReason(o.getExtensionReason())
                .requiresApproval(o.getRequiresApproval())
                .approverId(o.getApproverId())
                .approverName(o.getApproverName())
                .approvalNotes(o.getApprovalNotes())
                .approvedAt(o.getApprovedAt())
                .requiresCompensationException(o.getRequiresCompensationException())
                .compensationExceptionReason(o.getCompensationExceptionReason())
                .isCompensationExceptionApproved(o.getIsCompensationExceptionApproved())
                .isSuperseded(o.getIsSuperseded())
                .supersededById(o.getSupersededById())
                .supersededOfferId(o.getSupersededOfferId())
                .createdByUserId(o.getCreatedByUserId())
                .submittedAt(o.getSubmittedAt())
                .version(o.getVersion())
                .createdAt(o.getCreatedAt())
                .updatedAt(o.getUpdatedAt())
                .build();
    }

    private void emitOutboxEvent(EventType eventType, JobOffer offer, Long actorUserId, Long companyId) {
        TransactionalOutboxService outboxService = transactionalOutboxServiceProvider != null
                ? transactionalOutboxServiceProvider.getIfAvailable() : null;
        if (outboxService == null || offer == null) {
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("offerId", offer.getId());
        payload.put("applicationId", offer.getApplicationId());
        payload.put("companyId", companyId != null ? companyId : offer.getCompanyId());
        payload.put("candidateUserId", offer.getCandidateId());
        payload.put("offerStatus", offer.getStatus() != null ? offer.getStatus().name() : null);
        payload.put("offerVersion", offer.getVersion());
        payload.put("currency", offer.getCurrency());
        payload.put("expiryDate", offer.getExpirationDate() != null ? offer.getExpirationDate().toString() : null);
        payload.put("actorUserId", actorUserId);
        payload.put("occurredAt", LocalDateTime.now().toString());

        outboxService.recordEvent(
                eventType,
                "JOB_OFFER",
                offer.getId(),
                actorUserId,
                String.valueOf(companyId != null ? companyId : offer.getCompanyId()),
                UUID.randomUUID().toString(),
                payload
        );
    }
}
