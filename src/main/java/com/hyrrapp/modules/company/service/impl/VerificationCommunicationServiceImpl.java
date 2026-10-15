package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.VerificationCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.websocket.dto.RealtimeEventType;
import com.hyrrapp.modules.websocket.dto.RealtimeMessage;
import com.hyrrapp.modules.websocket.publisher.RealtimePublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationCommunicationServiceImpl implements VerificationCommunicationService {

    public static final String COMPLIANCE_TEAM_DISPLAY_NAME = "Hirr Compliance Team";
    private static final int MAX_MESSAGE_LENGTH = 4000;

    private final VerificationConversationRepository conversationRepository;
    private final VerificationMessageRepository messageRepository;
    private final VerificationMessageReadStateRepository readStateRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final VerificationChangeRequestRepository changeRequestRepository;
    private final CompanyChangeRequestRepository companyChangeRequestRepository;
    private final VerificationDocumentRepository documentRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final CompanyAccessPolicyService accessPolicyService;
    private final NotificationService notificationService;
    private final RealtimePublisher realtimePublisher;
    private final CompanyMemberRepository companyMemberRepository;

    @Override
    @Transactional(readOnly = true)
    public CommunicationOverviewResponse getCommunicationOverview(Long companyId, String userEmail) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);

        CompanyVerificationCase vCase = caseRepository.findByCompanyId(companyId).orElse(null);

        long totalConversations = conversationRepository.countByCompanyId(companyId);
        long unreadConversations = messageRepository.countUnreadConversationsForUserInCompany(companyId, actor.getId());
        long unreadMessages = messageRepository.countTotalUnreadForUserInCompany(companyId, actor.getId());
        long requiresResponse = conversationRepository.countAwaitingCompanyResponse(companyId);

        long openSupportTickets = 0;
        try {
            openSupportTickets = companyChangeRequestRepository.findByCompanyIdAndStatus(companyId, "PENDING_REVIEW").size()
                    + companyChangeRequestRepository.findByCompanyIdAndStatus(companyId, "UNDER_AUDIT").size();
        } catch (Exception ex) {
            log.debug("Support ticket count calculation fallback: {}", ex.getMessage());
        }

        List<VerificationMessage> recentMsgEntities = messageRepository
                .findTop10ByConversationCompanyIdAndIsInternalOnlyFalseOrderByCreatedAtDesc(companyId);
        List<VerificationMessageResponse> recentMessages = recentMsgEntities.stream()
                .map(m -> mapMessageToResponse(m, actor, false))
                .collect(Collectors.toList());

        List<VerificationConversation> recentConvEntities = conversationRepository
                .findByCompanyIdOrderByLastMessageAtDesc(companyId);
        List<VerificationConversationResponse> recentConversations = recentConvEntities.stream()
                .limit(5)
                .map(c -> mapConversationToResponse(c, actor, false))
                .collect(Collectors.toList());

        return CommunicationOverviewResponse.builder()
                .totalConversations(totalConversations)
                .unreadConversations(unreadConversations)
                .unreadMessages(unreadMessages)
                .requiresResponseCount(requiresResponse)
                .openSupportTicketsCount(openSupportTickets)
                .activeCaseNumber(vCase != null ? vCase.getCaseNumber() : null)
                .caseStatus(vCase != null ? vCase.getStatus().name() : null)
                .currentStage(vCase != null && vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : null)
                .recentMessages(recentMessages)
                .recentConversations(recentConversations)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<VerificationConversationResponse> getConversations(
            Long companyId,
            String status,
            VerificationStageType stageType,
            String search,
            String userEmail,
            Pageable pageable
    ) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);
        boolean isStaff = isPlatformAdminOrReviewer(actor);

        String statusFilter = (status != null && !status.isBlank()) ? status.trim().toUpperCase() : null;
        String searchTerm = (search != null && !search.isBlank()) ? search.trim() : null;

        Page<VerificationConversation> page = conversationRepository.searchConversations(
                companyId,
                statusFilter,
                stageType,
                searchTerm,
                pageable
        );

        return PageResponse.of(page, conv -> mapConversationToResponse(conv, actor, isStaff));
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationConversationResponse getConversation(Long companyId, Long conversationId, String userEmail) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);
        boolean isStaff = isPlatformAdminOrReviewer(actor);

        VerificationConversation conv = conversationRepository.findByIdAndCompanyId(conversationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found with ID: " + conversationId));

        return mapConversationToResponse(conv, actor, isStaff);
    }

    @Override
    @Transactional
    public VerificationConversationResponse createConversation(
            Long companyId,
            CreateConversationRequest request,
            String userEmail
    ) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);
        boolean isStaff = isPlatformAdminOrReviewer(actor);

        if (request == null) {
            throw new BadRequestException("Request body cannot be null");
        }
        String topic = validateContent(request.getTopic(), "Topic", 3, 255);
        String initialMsg = validateContent(request.getInitialMessage(), "Initial message", 1, MAX_MESSAGE_LENGTH);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        CompanyVerificationCase vCase;
        if (request.getCaseId() != null) {
            vCase = caseRepository.findById(request.getCaseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + request.getCaseId()));
            if (!vCase.getCompany().getId().equals(companyId)) {
                throw new BadRequestException("Verification case does not belong to the specified company");
            }
        } else {
            vCase = caseRepository.findByCompanyId(companyId)
                    .orElseThrow(() -> new BadRequestException("No active verification case found for company " + companyId));
        }

        VerificationChangeRequest correction = null;
        if (request.getCorrectionRequestId() != null) {
            correction = changeRequestRepository.findById(request.getCorrectionRequestId())
                    .orElseThrow(() -> new ResourceNotFoundException("Correction request not found: " + request.getCorrectionRequestId()));
            if (!correction.getVerificationCase().getId().equals(vCase.getId())) {
                throw new BadRequestException("Correction request does not belong to this verification case");
            }
        }

        VerificationDocument attachmentDoc = null;
        if (request.getAttachmentDocumentId() != null) {
            attachmentDoc = documentRepository.findById(request.getAttachmentDocumentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + request.getAttachmentDocumentId()));
            if (!attachmentDoc.getVerificationCase().getId().equals(vCase.getId())) {
                throw new BadRequestException("Attachment document does not belong to this verification case");
            }
        }

        VerificationStageType targetStage = request.getStageType() != null
                ? request.getStageType()
                : (correction != null ? correction.getStageType() : null);

        // Deduplication check: prevent fragmented duplicate threads
        Optional<VerificationConversation> existingConvOpt = Optional.empty();
        if (correction != null && targetStage != null) {
            existingConvOpt = conversationRepository.findFirstByVerificationCaseIdAndStageTypeAndCorrectionRequestIdAndStatus(
                    vCase.getId(), targetStage, correction.getId(), "ACTIVE");
        }
        if (existingConvOpt.isEmpty()) {
            existingConvOpt = conversationRepository.findFirstByVerificationCaseIdAndTopicIgnoreCaseAndStatus(
                    vCase.getId(), topic, "ACTIVE");
        }

        LocalDateTime now = LocalDateTime.now();
        VerificationConversation savedConv;
        boolean isReused = false;

        if (existingConvOpt.isPresent()) {
            savedConv = existingConvOpt.get();
            savedConv.setLastMessageAt(now);
            savedConv.setUpdatedAt(now);
            conversationRepository.save(savedConv);
            isReused = true;
        } else {
            VerificationConversation conversation = VerificationConversation.builder()
                    .verificationCase(vCase)
                    .company(company)
                    .stageType(targetStage)
                    .correctionRequest(correction)
                    .supportTicketId(request.getSupportTicketId())
                    .supportTicketNumber(request.getSupportTicketNumber())
                    .topic(topic)
                    .status("ACTIVE")
                    .createdByUser(actor)
                    .assignedReviewer(vCase.getAssignedReviewer())
                    .lastMessageAt(now)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            savedConv = conversationRepository.save(conversation);
        }

        String senderRole = isStaff ? "COMPLIANCE_REVIEWER" : "COMPANY_USER";
        String senderDisplayName = isStaff ? COMPLIANCE_TEAM_DISPLAY_NAME : (actor.getFirstName() + " " + actor.getLastName());

        VerificationMessage message = VerificationMessage.builder()
                .conversation(savedConv)
                .senderUser(actor)
                .senderRole(senderRole)
                .senderDisplayName(senderDisplayName)
                .messageType(request.getMessageType() != null ? request.getMessageType() : "MESSAGE")
                .content(initialMsg)
                .isInternalOnly(false)
                .attachmentDocument(attachmentDoc)
                .status("SENT")
                .createdAt(now)
                .build();

        VerificationMessage savedMsg = messageRepository.save(message);

        // Mark as read by author
        markSenderRead(savedConv, actor, savedMsg.getId(), now);

        // Emit audit event
        auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .actorEmail(actor.getEmail())
                .actorId(actor.getId())
                .actorType(senderRole)
                .action(isReused ? "MESSAGE_SENT" : "CONVERSATION_CREATED")
                .stage(savedConv.getStageType() != null ? savedConv.getStageType().name() : null)
                .reason(topic)
                .details(isReused
                        ? "Appended to existing conversation ID: " + savedConv.getId() + ", message ID: " + savedMsg.getId()
                        : "Conversation ID: " + savedConv.getId() + ", message ID: " + savedMsg.getId())
                .build());

        // Dispatch real-time / notification
        dispatchNotifications(vCase, savedConv, savedMsg, actor, isStaff);

        return mapConversationToResponse(savedConv, actor, isStaff);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<VerificationMessageResponse> getConversationMessages(
            Long companyId,
            Long conversationId,
            String userEmail,
            Pageable pageable
    ) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);
        boolean isStaff = isPlatformAdminOrReviewer(actor);

        VerificationConversation conv = conversationRepository.findByIdAndCompanyId(conversationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found with ID: " + conversationId));

        Page<VerificationMessage> page;
        if (isStaff) {
            page = messageRepository.findByConversationIdOrderByCreatedAtAsc(conv.getId(), pageable);
        } else {
            page = messageRepository.findByConversationIdAndIsInternalOnlyFalseOrderByCreatedAtAsc(conv.getId(), pageable);
        }

        return PageResponse.of(page, msg -> mapMessageToResponse(msg, actor, isStaff));
    }

    @Override
    @Transactional
    public VerificationMessageResponse sendMessage(
            Long companyId,
            Long conversationId,
            SendVerificationMessageRequest request,
            String userEmail
    ) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);
        boolean isStaff = isPlatformAdminOrReviewer(actor);

        VerificationConversation conv = conversationRepository.findByIdAndCompanyId(conversationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found with ID: " + conversationId));

        if (request == null) {
            throw new BadRequestException("Request body cannot be null");
        }
        String content = validateContent(request.getContent(), "Message content", 1, MAX_MESSAGE_LENGTH);

        boolean internalOnly = isStaff && Boolean.TRUE.equals(request.getIsInternalOnly());

        VerificationDocument attachmentDoc = null;
        if (request.getAttachmentDocumentId() != null) {
            attachmentDoc = documentRepository.findById(request.getAttachmentDocumentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + request.getAttachmentDocumentId()));
            if (!attachmentDoc.getVerificationCase().getId().equals(conv.getVerificationCase().getId())) {
                throw new BadRequestException("Attachment document does not belong to this verification case");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        String senderRole = isStaff ? "COMPLIANCE_REVIEWER" : "COMPANY_USER";
        String senderDisplayName = isStaff ? COMPLIANCE_TEAM_DISPLAY_NAME : (actor.getFirstName() + " " + actor.getLastName());

        VerificationMessage message = VerificationMessage.builder()
                .conversation(conv)
                .senderUser(actor)
                .senderRole(senderRole)
                .senderDisplayName(senderDisplayName)
                .messageType(request.getMessageType() != null ? request.getMessageType() : "MESSAGE")
                .content(content)
                .isInternalOnly(internalOnly)
                .attachmentDocument(attachmentDoc)
                .status("SENT")
                .createdAt(now)
                .build();

        VerificationMessage savedMsg = messageRepository.save(message);

        // Update conversation last message timestamp & status
        conv.setLastMessageAt(now);
        conv.setUpdatedAt(now);
        if ("RESOLVED".equalsIgnoreCase(conv.getStatus())) {
            conv.setStatus("ACTIVE");
        }
        conversationRepository.save(conv);

        // Mark as read for sender
        markSenderRead(conv, actor, savedMsg.getId(), now);

        // Emits audit log
        auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(conv.getVerificationCase())
                .actorEmail(actor.getEmail())
                .actorId(actor.getId())
                .actorType(senderRole)
                .action(internalOnly ? "INTERNAL_NOTE_ADDED" : "MESSAGE_SENT")
                .stage(conv.getStageType() != null ? conv.getStageType().name() : null)
                .reason(conv.getTopic())
                .details("Conversation ID: " + conv.getId() + ", message ID: " + savedMsg.getId())
                .build());

        // Notifications & WebSocket
        if (!internalOnly) {
            dispatchNotifications(conv.getVerificationCase(), conv, savedMsg, actor, isStaff);
        }

        return mapMessageToResponse(savedMsg, actor, isStaff);
    }

    @Override
    @Transactional
    public void markConversationAsRead(Long companyId, Long conversationId, String userEmail) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);
        boolean isStaff = isPlatformAdminOrReviewer(actor);

        VerificationConversation conv = conversationRepository.findByIdAndCompanyId(conversationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found with ID: " + conversationId));

        Optional<VerificationMessage> latestMsgOpt = isStaff
                ? messageRepository.findTopByConversationIdOrderByCreatedAtDesc(conv.getId())
                : messageRepository.findTopByConversationIdAndIsInternalOnlyFalseOrderByCreatedAtDesc(conv.getId());

        if (latestMsgOpt.isPresent()) {
            VerificationMessage latest = latestMsgOpt.get();
            markSenderRead(conv, actor, latest.getId(), LocalDateTime.now());

            auditEventRepository.save(VerificationAuditEvent.builder()
                    .verificationCase(conv.getVerificationCase())
                    .actorEmail(actor.getEmail())
                    .actorId(actor.getId())
                    .actorType(isStaff ? "COMPLIANCE_REVIEWER" : "COMPANY_USER")
                    .action("MESSAGES_READ")
                    .stage(conv.getStageType() != null ? conv.getStageType().name() : null)
                    .reason("Marked conversation messages as read")
                    .details("Conversation ID: " + conv.getId() + ", up to message ID: " + latest.getId())
                    .build());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long getUnreadMessageCount(Long companyId, String userEmail) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);
        return messageRepository.countTotalUnreadForUserInCompany(companyId, actor.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversationParticipantResponse> getConversationParticipants(
            Long companyId,
            Long conversationId,
            String userEmail
    ) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);
        boolean isStaff = isPlatformAdminOrReviewer(actor);

        VerificationConversation conv = conversationRepository.findByIdAndCompanyId(conversationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found with ID: " + conversationId));

        List<ConversationParticipantResponse> participants = new ArrayList<>();

        // 1. Compliance reviewer (masked for company users)
        User reviewer = conv.getAssignedReviewer() != null ? conv.getAssignedReviewer() : conv.getVerificationCase().getAssignedReviewer();
        if (reviewer != null) {
            participants.add(ConversationParticipantResponse.builder()
                    .userId(isStaff ? reviewer.getId() : null)
                    .displayName(isStaff ? (reviewer.getFirstName() + " " + reviewer.getLastName()) : COMPLIANCE_TEAM_DISPLAY_NAME)
                    .role("COMPLIANCE_REVIEWER")
                    .email(isStaff ? reviewer.getEmail() : null)
                    .isAssignedReviewer(true)
                    .active(reviewer.isEnabled())
                    .build());
        } else {
            participants.add(ConversationParticipantResponse.builder()
                    .userId(null)
                    .displayName(COMPLIANCE_TEAM_DISPLAY_NAME)
                    .role("COMPLIANCE_REVIEWER")
                    .email(null)
                    .isAssignedReviewer(false)
                    .active(true)
                    .build());
        }

        // 2. Company authorized members
        List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId);
        for (CompanyMember cm : members) {
            if (cm.getUser() != null) {
                participants.add(ConversationParticipantResponse.builder()
                        .userId(cm.getUser().getId())
                        .displayName(cm.getUser().getFirstName() + " " + cm.getUser().getLastName())
                        .role(cm.getRole() != null ? cm.getRole().name() : "MEMBER")
                        .email(cm.getUser().getEmail())
                        .isAssignedReviewer(false)
                        .active(cm.getUser().isEnabled() && cm.getStatus() == CompanyMemberStatus.ACTIVE)
                        .build());
            }
        }

        return participants;
    }

    @Override
    @Transactional
    public void deleteMessage(Long companyId, Long conversationId, Long messageId, String userEmail) {
        accessPolicyService.enforceVerificationAccess(companyId, userEmail);
        User actor = getActiveUserOrThrow(userEmail);

        if (!isPlatformAdminOrReviewer(actor)) {
            throw new UnauthorizedException("Only compliance administrators can delete verification messages");
        }

        VerificationConversation conv = conversationRepository.findByIdAndCompanyId(conversationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found with ID: " + conversationId));

        VerificationMessage message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found with ID: " + messageId));

        if (!message.getConversation().getId().equals(conv.getId())) {
            throw new BadRequestException("Message does not belong to specified conversation");
        }

        if (Boolean.TRUE.equals(message.getIsDeleted())) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        message.setIsDeleted(true);
        message.setContent("[This message has been removed by compliance administrator]");
        message.setDeletedAt(now);
        message.setDeletedByEmail(actor.getEmail());
        messageRepository.save(message);

        auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(conv.getVerificationCase())
                .actorEmail(actor.getEmail())
                .actorId(actor.getId())
                .actorType("COMPLIANCE_ADMIN")
                .action("MESSAGE_DELETED")
                .stage(conv.getStageType() != null ? conv.getStageType().name() : null)
                .reason("Message removed by compliance administrator")
                .details("Message ID: " + messageId + ", Conversation ID: " + conversationId + ", Case: " + conv.getVerificationCase().getCaseNumber())
                .build());
    }

    private void markSenderRead(VerificationConversation conv, User user, Long messageId, LocalDateTime timestamp) {
        VerificationMessageReadState readState = readStateRepository
                .findByConversationIdAndUserId(conv.getId(), user.getId())
                .orElse(VerificationMessageReadState.builder()
                        .conversation(conv)
                        .user(user)
                        .build());
        readState.setLastReadMessageId(messageId);
        readState.setLastReadAt(timestamp);
        readStateRepository.save(readState);
    }

    private void dispatchNotifications(
            CompanyVerificationCase vCase,
            VerificationConversation conv,
            VerificationMessage msg,
            User sender,
            boolean senderIsStaff
    ) {
        try {
            String snippet = msg.getContent().length() > 120
                    ? msg.getContent().substring(0, 117) + "..."
                    : msg.getContent();

            if (senderIsStaff) {
                // Staff sent a message -> notify case owner
                User caseOwner = vCase.getOwnerUser();
                if (caseOwner != null && !caseOwner.getId().equals(sender.getId())) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(caseOwner.getId())
                            .type(NotificationType.VERIFICATION_MESSAGE_RECEIVED)
                            .title("New verification message: " + conv.getTopic())
                            .message(snippet)
                            .relatedResourceType(RelatedResourceType.VERIFICATION_CONVERSATION)
                            .relatedResourceId(conv.getId())
                            .idempotencyKey("tenant:" + conv.getCompany().getId() + ":verification-message:"
                                    + msg.getId() + ":user:" + caseOwner.getId())
                            .build());

                    realtimePublisher.publishToUser(caseOwner.getEmail(), RealtimeMessage.builder()
                            .eventType(RealtimeEventType.VERIFICATION_MESSAGE_RECEIVED)
                            .aggregateType("VERIFICATION_CONVERSATION")
                            .aggregateId(conv.getId())
                            .data(mapMessageToResponse(msg, caseOwner, false))
                            .build());
                }
            } else {
                // Company user sent message -> notify assigned reviewer if exists
                User reviewer = vCase.getAssignedReviewer();
                if (reviewer != null && !reviewer.getId().equals(sender.getId())) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(reviewer.getId())
                            .type(NotificationType.VERIFICATION_MESSAGE_RECEIVED)
                            .title("Company message on " + vCase.getCaseNumber() + ": " + conv.getTopic())
                            .message(snippet)
                            .relatedResourceType(RelatedResourceType.VERIFICATION_CONVERSATION)
                            .relatedResourceId(conv.getId())
                            .idempotencyKey("tenant:" + conv.getCompany().getId() + ":verification-message:"
                                    + msg.getId() + ":user:" + reviewer.getId())
                            .build());

                    realtimePublisher.publishToUser(reviewer.getEmail(), RealtimeMessage.builder()
                            .eventType(RealtimeEventType.VERIFICATION_MESSAGE_RECEIVED)
                            .aggregateType("VERIFICATION_CONVERSATION")
                            .aggregateId(conv.getId())
                            .data(mapMessageToResponse(msg, reviewer, true))
                            .build());
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to dispatch communication notification: {}", ex.getMessage());
        }
    }

    private VerificationConversationResponse mapConversationToResponse(
            VerificationConversation conv,
            User actor,
            boolean isStaff
    ) {
        Long lastReadId = readStateRepository
                .findByConversationIdAndUserId(conv.getId(), actor.getId())
                .map(VerificationMessageReadState::getLastReadMessageId)
                .orElse(0L);

        long unreadCount = messageRepository.countUnreadForUserInConversation(conv.getId(), actor.getId(), lastReadId);

        Optional<VerificationMessage> lastMsgOpt = isStaff
                ? messageRepository.findTopByConversationIdOrderByCreatedAtDesc(conv.getId())
                : messageRepository.findTopByConversationIdAndIsInternalOnlyFalseOrderByCreatedAtDesc(conv.getId());

        String preview = lastMsgOpt.map(m -> {
            String c = m.getContent();
            return c.length() > 90 ? c.substring(0, 87) + "..." : c;
        }).orElse("No messages yet");

        String lastSenderRole = lastMsgOpt.map(VerificationMessage::getSenderRole).orElse(null);

        boolean requiresResponse = lastMsgOpt
                .map(m -> ("COMPLIANCE_REVIEWER".equals(m.getSenderRole()) || "SYSTEM".equals(m.getSenderRole())) && !isStaff)
                .orElse(false);

        // Mask reviewer name for company users
        String reviewerDisplay = null;
        if (conv.getAssignedReviewer() != null) {
            reviewerDisplay = isStaff
                    ? (conv.getAssignedReviewer().getFirstName() + " " + conv.getAssignedReviewer().getLastName())
                    : COMPLIANCE_TEAM_DISPLAY_NAME;
        }

        String creatorDisplay = (conv.getCreatedByUser() != null)
                ? (conv.getCreatedByUser().getFirstName() + " " + conv.getCreatedByUser().getLastName())
                : "Unknown";

        return VerificationConversationResponse.builder()
                .id(conv.getId())
                .caseId(conv.getVerificationCase().getId())
                .caseNumber(conv.getVerificationCase().getCaseNumber())
                .companyId(conv.getCompany().getId())
                .companyName(conv.getCompany().getName())
                .stageType(conv.getStageType())
                .stageDisplayName(formatStageType(conv.getStageType()))
                .correctionRequestId(conv.getCorrectionRequest() != null ? conv.getCorrectionRequest().getId() : null)
                .correctionCategory(conv.getCorrectionRequest() != null ? conv.getCorrectionRequest().getCategory() : null)
                .supportTicketId(conv.getSupportTicketId())
                .supportTicketNumber(conv.getSupportTicketNumber())
                .topic(conv.getTopic())
                .status(conv.getStatus())
                .createdByName(creatorDisplay)
                .assignedReviewerName(reviewerDisplay)
                .lastMessagePreview(preview)
                .lastMessageSenderRole(lastSenderRole)
                .lastMessageAt(conv.getLastMessageAt())
                .unreadCount(unreadCount)
                .hasUnread(unreadCount > 0)
                .requiresResponse(requiresResponse)
                .createdAt(conv.getCreatedAt())
                .updatedAt(conv.getUpdatedAt())
                .build();
    }

    private VerificationMessageResponse mapMessageToResponse(
            VerificationMessage msg,
            User actor,
            boolean isStaff
    ) {
        String displayName;
        if ("COMPLIANCE_REVIEWER".equals(msg.getSenderRole()) || "SYSTEM".equals(msg.getSenderRole())) {
            displayName = isStaff
                    ? (msg.getSenderUser() != null ? msg.getSenderUser().getFirstName() + " " + msg.getSenderUser().getLastName() : COMPLIANCE_TEAM_DISPLAY_NAME)
                    : COMPLIANCE_TEAM_DISPLAY_NAME;
        } else {
            displayName = msg.getSenderDisplayName();
        }

        boolean isMine = msg.getSenderUser() != null && msg.getSenderUser().getId().equals(actor.getId());

        return VerificationMessageResponse.builder()
                .id(msg.getId())
                .conversationId(msg.getConversation().getId())
                .senderRole(msg.getSenderRole())
                .senderDisplayName(displayName)
                .messageType(msg.getMessageType())
                .content(msg.getContent())
                .isInternalOnly(msg.getIsInternalOnly())
                .status(msg.getStatus())
                .attachmentDocumentId(msg.getAttachmentDocument() != null ? msg.getAttachmentDocument().getId() : null)
                .attachmentFileName(msg.getAttachmentDocument() != null ? msg.getAttachmentDocument().getOriginalFileName() : null)
                .attachmentDocumentType(msg.getAttachmentDocument() != null && msg.getAttachmentDocument().getDocumentType() != null
                        ? msg.getAttachmentDocument().getDocumentType().name() : null)
                .isMine(isMine)
                .createdAt(msg.getCreatedAt())
                .build();
    }

    private String formatStageType(VerificationStageType type) {
        if (type == null) return "General Case";
        String[] words = type.name().toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!w.isEmpty()) {
                if (!sb.isEmpty()) sb.append(" ");
                sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
        }
        return sb.toString();
    }

    private String validateContent(String text, String fieldName, int min, int max) {
        if (text == null || text.trim().isBlank()) {
            throw new BadRequestException(fieldName + " cannot be blank");
        }
        String trimmed = text.trim();
        if (trimmed.length() < min) {
            throw new BadRequestException(fieldName + " must be at least " + min + " characters");
        }
        if (trimmed.length() > max) {
            throw new BadRequestException(fieldName + " exceeds maximum allowed length of " + max + " characters");
        }
        return trimmed;
    }

    private User getActiveUserOrThrow(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!user.isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }
        return user;
    }

    private boolean isPlatformAdminOrReviewer(User user) {
        return user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN;
    }
}
