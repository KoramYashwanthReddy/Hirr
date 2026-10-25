package com.hyrrapp.messaging.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.messaging.domain.ConversationType;
import com.hyrrapp.messaging.domain.InMailStatus;
import com.hyrrapp.messaging.domain.MessageType;
import com.hyrrapp.messaging.domain.ParticipantRole;
import com.hyrrapp.messaging.dto.*;
import com.hyrrapp.messaging.entity.*;
import com.hyrrapp.messaging.repository.*;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import com.hyrrapp.messaging.service.InMailService;
import com.hyrrapp.messaging.service.MessagingOutboxPublisher;
import com.hyrrapp.messaging.service.RelationshipCheckClient;
import com.hyrrapp.messaging.websocket.RealtimeBroadcastService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class InMailServiceImpl implements InMailService {

    private final InMailMessageRepository inMailRepository;
    private final InMailQuotaRepository quotaRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageRepository messageRepository;
    private final RelationshipCheckClient relationshipCheckClient;
    private final MessagingOutboxPublisher outboxPublisher;
    private final RealtimeBroadcastService broadcastService;

    @Value("${hyrrapp.inmail.default-free-quota:5}")
    private int defaultFreeQuota;

    @Value("${hyrrapp.inmail.default-pro-quota:30}")
    private int defaultProQuota;

    @Value("${hyrrapp.inmail.default-expiry-days:14}")
    private int defaultExpiryDays;

    @Override
    @Transactional
    public InMailResponse sendInMail(MessagingPrincipal sender, SendInMailRequest request) {
        Long senderId = sender.getId();
        Long recipientId = request.getRecipientId();

        if (senderId.equals(recipientId)) {
            throw new BadRequestException("Cannot send InMail to yourself");
        }

        if (relationshipCheckClient.isBlocked(senderId, recipientId)) {
            throw new AccessDeniedException("Cannot send InMail: a profile block exists between parties");
        }

        String currentCycle = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        InMailQuota quota = getOrCreateQuota(senderId, request.getCompanyId(), sender.getRole(), currentCycle);

        if (quota.getRemainingAllowance() <= 0) {
            throw new BadRequestException("InMail quota exceeded for the current billing cycle (" + currentCycle + "). Remaining: 0");
        }

        quota.setUsedCount(quota.getUsedCount() + 1);
        quotaRepository.save(quota);

        Conversation conversation = Conversation.builder()
                .type(ConversationType.INMAIL)
                .title("InMail: " + request.getSubject())
                .creatorId(senderId)
                .companyId(request.getCompanyId() != null ? request.getCompanyId() : sender.getCompanyId())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .lastMessageAt(LocalDateTime.now())
                .lastMessagePreview(request.getContent().length() > 100 ? request.getContent().substring(0, 97) + "..." : request.getContent())
                .build();
        conversation = conversationRepository.save(conversation);

        participantRepository.save(ConversationParticipant.builder()
                .conversationId(conversation.getId())
                .userId(senderId)
                .userType(sender.getRole())
                .role(ParticipantRole.OWNER)
                .joinedAt(LocalDateTime.now())
                .unreadCount(0L)
                .build());

        participantRepository.save(ConversationParticipant.builder()
                .conversationId(conversation.getId())
                .userId(recipientId)
                .userType("USER")
                .role(ParticipantRole.MEMBER)
                .joinedAt(LocalDateTime.now())
                .unreadCount(1L)
                .build());

        Message message = Message.builder()
                .conversationId(conversation.getId())
                .senderId(senderId)
                .senderType(sender.getRole())
                .senderName(sender.getUsername())
                .type(MessageType.INMAIL)
                .content(request.getContent().trim())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        message = messageRepository.save(message);

        InMailMessage inMail = InMailMessage.builder()
                .conversationId(conversation.getId())
                .messageId(message.getId())
                .senderId(senderId)
                .recipientId(recipientId)
                .companyId(request.getCompanyId() != null ? request.getCompanyId() : sender.getCompanyId())
                .subject(request.getSubject().trim())
                .status(InMailStatus.PENDING)
                .creditRefunded(false)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(defaultExpiryDays))
                .build();
        inMail = inMailRepository.save(inMail);

        outboxPublisher.publishEvent(
                "INMAIL_RECEIVED",
                String.valueOf(inMail.getId()),
                Map.of(
                        "inmailId", inMail.getId(),
                        "conversationId", conversation.getId(),
                        "senderId", senderId,
                        "recipientId", recipientId,
                        "subject", inMail.getSubject()
                ),
                null
        );

        MessageResponse msgResponse = MessageResponse.builder()
                .id(message.getId())
                .conversationId(conversation.getId())
                .senderId(senderId)
                .senderType(sender.getRole())
                .senderName(sender.getUsername())
                .type(MessageType.INMAIL)
                .content(message.getContent())
                .createdAt(message.getCreatedAt())
                .updatedAt(message.getUpdatedAt())
                .build();

        broadcastService.broadcastMessage(conversation.getId(), msgResponse);

        return toInMailResponse(inMail, message.getContent());
    }

    @Override
    @Transactional
    public InMailResponse respondToInMail(Long inmailId, MessagingPrincipal recipient, RespondInMailRequest request) {
        InMailMessage inMail = inMailRepository.findById(inmailId)
                .orElseThrow(() -> new ResourceNotFoundException("InMail message not found with ID: " + inmailId));

        if (!inMail.getRecipientId().equals(recipient.getId())) {
            throw new AccessDeniedException("Only the designated InMail recipient can respond to this message");
        }

        if (inMail.getStatus() != InMailStatus.PENDING) {
            throw new BadRequestException("InMail has already been processed with status: " + inMail.getStatus());
        }

        if (LocalDateTime.now().isAfter(inMail.getExpiresAt())) {
            inMail.setStatus(InMailStatus.EXPIRED);
            inMailRepository.save(inMail);
            throw new BadRequestException("InMail has expired and can no longer be accepted or declined");
        }

        inMail.setStatus(request.getStatus());
        inMail.setResponseNote(request.getResponseNote());
        inMail.setRespondedAt(LocalDateTime.now());

        if (request.getStatus() == InMailStatus.DECLINED && !inMail.isCreditRefunded()) {
            inMail.setCreditRefunded(true);
            refundSenderCredit(inMail.getSenderId(), inMail.getCreatedAt());
        }

        inMail = inMailRepository.save(inMail);

        Message reply = Message.builder()
                .conversationId(inMail.getConversationId())
                .senderId(recipient.getId())
                .senderType(recipient.getRole())
                .senderName(recipient.getUsername())
                .type(MessageType.SYSTEM)
                .content("InMail " + request.getStatus().name() + (request.getResponseNote() != null ? ": " + request.getResponseNote() : ""))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        messageRepository.save(reply);

        participantRepository.incrementUnreadCountForOtherParticipants(inMail.getConversationId(), recipient.getId());

        outboxPublisher.publishEvent(
                "INMAIL_RESPONDED",
                String.valueOf(inMail.getId()),
                Map.of(
                        "inmailId", inMail.getId(),
                        "status", inMail.getStatus().name(),
                        "creditRefunded", inMail.isCreditRefunded(),
                        "recipientId", recipient.getId(),
                        "senderId", inMail.getSenderId()
                ),
                null
        );

        MessageResponse replyResponse = MessageResponse.builder()
                .id(reply.getId())
                .conversationId(inMail.getConversationId())
                .senderId(recipient.getId())
                .senderType(recipient.getRole())
                .senderName(recipient.getUsername())
                .type(MessageType.SYSTEM)
                .content(reply.getContent())
                .createdAt(reply.getCreatedAt())
                .updatedAt(reply.getUpdatedAt())
                .build();

        broadcastService.broadcastMessage(inMail.getConversationId(), replyResponse);

        Message originalMsg = messageRepository.findById(inMail.getMessageId()).orElse(null);
        return toInMailResponse(inMail, originalMsg != null ? originalMsg.getContent() : "");
    }

    @Override
    @Transactional(readOnly = true)
    public InMailQuotaResponse getQuota(Long userId, Long companyId) {
        String currentCycle = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        InMailQuota quota = quotaRepository.findByUserIdAndBillingCycleMonth(userId, currentCycle)
                .orElse(InMailQuota.builder()
                        .userId(userId)
                        .companyId(companyId)
                        .billingCycleMonth(currentCycle)
                        .totalAllowance(defaultFreeQuota)
                        .usedCount(0)
                        .refundedCount(0)
                        .updatedAt(LocalDateTime.now())
                        .build());

        return InMailQuotaResponse.builder()
                .userId(userId)
                .companyId(companyId)
                .billingCycleMonth(currentCycle)
                .totalAllowance(quota.getTotalAllowance())
                .usedCount(quota.getUsedCount())
                .refundedCount(quota.getRefundedCount())
                .remainingAllowance(quota.getRemainingAllowance())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InMailResponse> getSentInMails(Long senderId, Pageable pageable) {
        Page<InMailMessage> page = inMailRepository.findBySenderIdOrderByCreatedAtDesc(senderId, pageable);
        return toInMailPageResponse(page);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InMailResponse> getReceivedInMails(Long recipientId, Pageable pageable) {
        Page<InMailMessage> page = inMailRepository.findByRecipientIdOrderByCreatedAtDesc(recipientId, pageable);
        return toInMailPageResponse(page);
    }

    private InMailQuota getOrCreateQuota(Long userId, Long companyId, String role, String currentCycle) {
        return quotaRepository.findByUserIdAndBillingCycleMonth(userId, currentCycle)
                .orElseGet(() -> {
                    int allowance = ("RECRUITER".equalsIgnoreCase(role) || "COMPANY_ADMIN".equalsIgnoreCase(role) || "PRO".equalsIgnoreCase(role))
                            ? defaultProQuota
                            : defaultFreeQuota;
                    InMailQuota newQuota = InMailQuota.builder()
                            .userId(userId)
                            .companyId(companyId)
                            .billingCycleMonth(currentCycle)
                            .totalAllowance(allowance)
                            .usedCount(0)
                            .refundedCount(0)
                            .updatedAt(LocalDateTime.now())
                            .build();
                    return quotaRepository.save(newQuota);
                });
    }

    private void refundSenderCredit(Long senderId, LocalDateTime inmailCreatedAt) {
        String cycleMonth = inmailCreatedAt.format(DateTimeFormatter.ofPattern("yyyy-MM"));
        quotaRepository.findByUserIdAndBillingCycleMonth(senderId, cycleMonth)
                .ifPresent(q -> {
                    q.setRefundedCount(q.getRefundedCount() + 1);
                    quotaRepository.save(q);
                    log.info("Refunded InMail credit to sender {} for cycle {}", senderId, cycleMonth);
                });
    }

    private PageResponse<InMailResponse> toInMailPageResponse(Page<InMailMessage> page) {
        var responses = page.getContent().stream()
                .map(im -> {
                    Message msg = messageRepository.findById(im.getMessageId()).orElse(null);
                    return toInMailResponse(im, msg != null ? msg.getContent() : "");
                })
                .collect(java.util.stream.Collectors.toList());
        return PageResponse.<InMailResponse>builder()
                .content(responses)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    private InMailResponse toInMailResponse(InMailMessage im, String content) {
        return InMailResponse.builder()
                .id(im.getId())
                .conversationId(im.getConversationId())
                .messageId(im.getMessageId())
                .senderId(im.getSenderId())
                .recipientId(im.getRecipientId())
                .companyId(im.getCompanyId())
                .subject(im.getSubject())
                .content(content)
                .status(im.getStatus())
                .responseNote(im.getResponseNote())
                .creditRefunded(im.isCreditRefunded())
                .respondedAt(im.getRespondedAt())
                .expiresAt(im.getExpiresAt())
                .createdAt(im.getCreatedAt())
                .build();
    }
}
