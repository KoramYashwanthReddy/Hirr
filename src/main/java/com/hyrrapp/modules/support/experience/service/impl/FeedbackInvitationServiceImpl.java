package com.hyrrapp.modules.support.experience.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.experience.dto.CreateInvitationRequest;
import com.hyrrapp.modules.support.experience.dto.FeedbackInvitationDto;
import com.hyrrapp.modules.support.experience.entity.CustomerExperienceAuditEventEntity;
import com.hyrrapp.modules.support.experience.entity.FeedbackInvitationEntity;
import com.hyrrapp.modules.support.experience.entity.SurveyEntity;
import com.hyrrapp.modules.support.experience.repository.CustomerExperienceAuditEventRepository;
import com.hyrrapp.modules.support.experience.repository.FeedbackInvitationRepository;
import com.hyrrapp.modules.support.experience.repository.SurveyRepository;
import com.hyrrapp.modules.support.experience.service.FeedbackInvitationService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackInvitationServiceImpl implements FeedbackInvitationService {

    private final FeedbackInvitationRepository invitationRepository;
    private final SurveyRepository surveyRepository;
    private final SupportTicketService ticketService;
    private final CustomerExperienceAuditEventRepository auditEventRepository;
    private final NotificationService notificationService;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Override
    @Transactional
    public FeedbackInvitationDto createInvitation(CreateInvitationRequest request, UserPrincipal principal) {
        TicketDto ticket = ticketService.findTicketByReference(request.getTicketReference())
                .orElseThrow(() -> new IllegalArgumentException("Canonical ticket not found for reference: " + request.getTicketReference()));

        // 1. Eligibility Check: Terminal or resolved states only
        String ticketStatus = ticket.getStatus() != null ? ticket.getStatus().toUpperCase() : "OPEN";
        if (!List.of("RESOLVED", "CLOSED").contains(ticketStatus)) {
            throw new IllegalStateException("Ticket " + request.getTicketReference() + " is not in an eligible terminal state (RESOLVED, CLOSED). Current: " + ticketStatus);
        }

        // 2. Resolve Survey
        String surveyId = (request.getSurveyId() != null && !request.getSurveyId().isBlank())
                ? request.getSurveyId()
                : "CXS-STANDARD-POST-RESOLUTION";

        SurveyEntity survey = surveyRepository.findBySurveyId(surveyId)
                .or(() -> surveyRepository.findByCode(surveyId))
                .or(() -> surveyRepository.findByStatus("PUBLISHED").stream().findFirst())
                .orElseThrow(() -> new IllegalStateException("No active published survey available for invitation"));

        int version = (request.getSurveyVersion() != null) ? request.getSurveyVersion() : survey.getCurrentVersion();

        // 3. Deduplication Check
        if (invitationRepository.existsByTicketReferenceAndSurveyIdAndSurveyVersion(ticket.getPublicReference(), survey.getSurveyId(), version)) {
            throw new IllegalStateException("A feedback invitation already exists for ticket " + ticket.getPublicReference() + " and survey " + survey.getSurveyId());
        }

        // 4. Frequency Capping: Maximum 1 survey invitation per customer per 7 days
        Long customerId = ticket.getRequesterUserId();
        long recentCount = invitationRepository.countInvitationsForCustomerSince(customerId, LocalDateTime.now().minusDays(7));
        if (recentCount >= 2) { // permit up to 2 across multiple distinct tickets, cap thereafter
            throw new IllegalStateException("Frequency cap exceeded: Customer " + customerId + " has received maximum allowed invitations within the last 7 days.");
        }

        // 5. Generate secure token hash
        byte[] tokenBytes = new byte[24];
        SECURE_RANDOM.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String tokenHash = hashToken(rawToken);

        String invitationId = "CXI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String invitationRef = "INV-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        String channel = (request.getChannel() != null) ? request.getChannel().toUpperCase() : survey.getChannel();

        FeedbackInvitationEntity invitation = FeedbackInvitationEntity.builder()
                .invitationId(invitationId)
                .invitationReference(invitationRef)
                .ticketReference(ticket.getPublicReference())
                .ticketId(ticket.getId())
                .customerId(customerId)
                .customerEmail(ticket.getRequesterEmail())
                .customerName(ticket.getRequesterName())
                .companyId(ticket.getCompanyId())
                .companyName(ticket.getRequesterName())
                .surveyId(survey.getSurveyId())
                .surveyVersion(version)
                .invitationTokenHash(tokenHash)
                .channel(channel)
                .status("SENT")
                .sentAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(14)) // 14-day validity
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        FeedbackInvitationEntity saved = invitationRepository.save(invitation);

        // 6. Notification Dispatch Integration
        try {
            if (notificationService != null && ticket.getRequesterUserId() != null) {
                CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                        .userId(ticket.getRequesterUserId())
                        .type(com.hyrrapp.modules.notification.entity.NotificationType.GENERAL)
                        .title("How was your support experience? (Ticket " + ticket.getPublicReference() + ")")
                        .message("Your support ticket " + ticket.getPublicReference() + " has been resolved. We would love your feedback!")
                        .relatedResourceId(ticket.getId())
                        .idempotencyKey("CX-INV-" + invitationId)
                        .build();
                notificationService.createNotification(cmd);
            }
        } catch (Exception ex) {
            log.warn("Failed to dispatch external notification for invitation {}: {}", invitationId, ex.getMessage());
        }

        Long actorId = principal != null ? principal.getId() : 1L;
        recordAudit("INVITATION", invitationId, "INVITATION_SENT", actorId, principal != null ? principal.getUsername() : "System", "Dispatched feedback invitation for ticket " + ticket.getPublicReference());
        log.info("Created and sent CX invitation {} for ticket {}", invitationRef, ticket.getPublicReference());
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public FeedbackInvitationDto getInvitation(String invitationId) {
        FeedbackInvitationEntity entity = invitationRepository.findByInvitationId(invitationId)
                .or(() -> invitationRepository.findByInvitationReference(invitationId))
                .orElseThrow(() -> new IllegalArgumentException("Feedback invitation not found: " + invitationId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public FeedbackInvitationDto getInvitationByReference(String reference) {
        FeedbackInvitationEntity entity = invitationRepository.findByInvitationReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Feedback invitation reference not found: " + reference));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FeedbackInvitationDto> searchInvitations(String status, String companyId, Long customerId, Pageable pageable) {
        return invitationRepository.searchInvitations(status, companyId, customerId, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional
    public FeedbackInvitationDto cancelInvitation(String invitationId, String reason, UserPrincipal principal) {
        FeedbackInvitationEntity entity = invitationRepository.findByInvitationId(invitationId)
                .or(() -> invitationRepository.findByInvitationReference(invitationId))
                .orElseThrow(() -> new IllegalArgumentException("Feedback invitation not found: " + invitationId));

        if ("RESPONDED".equals(entity.getStatus())) {
            throw new IllegalStateException("Cannot cancel an invitation that has already received a response");
        }

        entity.setStatus("CANCELLED");
        entity.setFailureReason("Cancelled by user: " + (reason != null ? reason : "No reason specified"));
        entity.setUpdatedAt(LocalDateTime.now());
        FeedbackInvitationEntity saved = invitationRepository.save(entity);

        Long actorId = principal != null ? principal.getId() : 1L;
        recordAudit("INVITATION", entity.getInvitationId(), "INVITATION_CANCELLED", actorId, principal != null ? principal.getUsername() : "Admin", "Cancelled invitation: " + reason);
        return toDto(saved);
    }

    @Override
    @Transactional
    public FeedbackInvitationDto processResolutionEvent(String ticketReference) {
        try {
            CreateInvitationRequest req = CreateInvitationRequest.builder()
                    .ticketReference(ticketReference)
                    .channel("PORTAL")
                    .build();
            return createInvitation(req, null);
        } catch (Exception ex) {
            log.info("Skipped auto-invitation for ticket {}: {}", ticketReference, ex.getMessage());
            return null;
        }
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            return UUID.randomUUID().toString();
        }
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String details) {
        CustomerExperienceAuditEventEntity event = CustomerExperienceAuditEventEntity.builder()
                .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole("SYSTEM")
                .detailsJson(details)
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);
    }

    private FeedbackInvitationDto toDto(FeedbackInvitationEntity entity) {
        return FeedbackInvitationDto.builder()
                .invitationId(entity.getInvitationId())
                .invitationReference(entity.getInvitationReference())
                .ticketReference(entity.getTicketReference())
                .ticketId(entity.getTicketId())
                .customerId(entity.getCustomerId())
                .customerEmail(entity.getCustomerEmail())
                .customerName(entity.getCustomerName())
                .companyId(entity.getCompanyId())
                .companyName(entity.getCompanyName())
                .surveyId(entity.getSurveyId())
                .surveyVersion(entity.getSurveyVersion())
                .channel(entity.getChannel())
                .status(entity.getStatus())
                .failureReason(entity.getFailureReason())
                .sentAt(entity.getSentAt())
                .openedAt(entity.getOpenedAt())
                .respondedAt(entity.getRespondedAt())
                .expiresAt(entity.getExpiresAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
