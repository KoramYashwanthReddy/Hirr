package com.hyrrapp.messaging.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.messaging.dto.*;
import com.hyrrapp.messaging.entity.*;
import com.hyrrapp.messaging.repository.*;
import com.hyrrapp.messaging.security.ConversationAuthorizationGuard;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import com.hyrrapp.messaging.service.MessageService;
import com.hyrrapp.messaging.service.MessagingOutboxPublisher;
import com.hyrrapp.messaging.service.RelationshipCheckClient;
import com.hyrrapp.messaging.websocket.RealtimeBroadcastService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageAttachmentRepository attachmentRepository;
    private final MessageReadReceiptRepository receiptRepository;
    private final ConversationAuthorizationGuard conversationGuard;
    private final RelationshipCheckClient relationshipCheckClient;
    private final MessagingOutboxPublisher outboxPublisher;
    private final RealtimeBroadcastService broadcastService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> getConversationMessages(Long conversationId, Long userId, Pageable pageable) {
        conversationGuard.validateConversationAccess(conversationId, userId);

        Page<Message> page = messageRepository.findByConversationIdAndIsDeletedFalseOrderByCreatedAtAsc(conversationId, pageable);
        List<Long> msgIds = page.getContent().stream().map(Message::getId).collect(Collectors.toList());
        Map<Long, List<MessageAttachment>> attachmentsMap = attachmentRepository.findByMessageIdIn(msgIds).stream()
                .collect(Collectors.groupingBy(MessageAttachment::getMessageId));

        List<MessageResponse> responses = page.getContent().stream()
                .map(msg -> toMessageResponse(msg, attachmentsMap.getOrDefault(msg.getId(), Collections.emptyList())))
                .collect(Collectors.toList());

        return PageResponse.<MessageResponse>builder()
                .content(responses)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional
    public MessageResponse sendMessage(Long conversationId, MessagingPrincipal principal, SendMessageRequest request) {
        Long senderId = principal.getId();
        conversationGuard.validateConversationAccess(conversationId, senderId);

        if (request.getContent() == null || request.getContent().trim().isEmpty()) {
            throw new BadRequestException("Message content cannot be blank");
        }

        List<ConversationParticipant> participants = participantRepository.findByConversationId(conversationId);
        for (ConversationParticipant p : participants) {
            if (!p.getUserId().equals(senderId) && relationshipCheckClient.isBlocked(senderId, p.getUserId())) {
                throw new AccessDeniedException("Cannot send message: a profile block exists between participants");
            }
        }

        Message message = Message.builder()
                .conversationId(conversationId)
                .senderId(senderId)
                .senderType(principal.getRole())
                .senderName(principal.getUsername())
                .type(request.getType())
                .content(request.getContent().trim())
                .replyToMessageId(request.getReplyToMessageId())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        message = messageRepository.save(message);

        List<MessageAttachment> savedAttachments = new ArrayList<>();
        if (request.getAttachments() != null && !request.getAttachments().isEmpty()) {
            for (MessageAttachmentDto attDto : request.getAttachments()) {
                MessageAttachment att = MessageAttachment.builder()
                        .messageId(message.getId())
                        .fileName(attDto.getFileName())
                        .fileUrl(attDto.getFileUrl())
                        .fileSize(attDto.getFileSize())
                        .contentType(attDto.getContentType())
                        .createdAt(LocalDateTime.now())
                        .build();
                savedAttachments.add(attachmentRepository.save(att));
            }
        }

        Conversation conversation = conversationRepository.findById(conversationId).orElse(null);
        if (conversation != null) {
            String preview = message.getContent().length() > 100
                    ? message.getContent().substring(0, 97) + "..."
                    : message.getContent();
            conversation.setLastMessageAt(message.getCreatedAt());
            conversation.setLastMessagePreview(preview);
            conversationRepository.save(conversation);
        }

        participantRepository.incrementUnreadCountForOtherParticipants(conversationId, senderId);

        MessageResponse response = toMessageResponse(message, savedAttachments);

        outboxPublisher.publishEvent(
                "MESSAGE_SENT",
                String.valueOf(message.getId()),
                Map.of(
                        "messageId", message.getId(),
                        "conversationId", conversationId,
                        "senderId", senderId,
                        "type", message.getType().name()
                ),
                null
        );

        broadcastService.broadcastMessage(conversationId, response);

        return response;
    }

    @Override
    @Transactional
    public MessageResponse editMessage(Long conversationId, Long messageId, MessagingPrincipal principal, String newContent) {
        conversationGuard.validateConversationAccess(conversationId, principal.getId());

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found with ID: " + messageId));

        if (!message.getConversationId().equals(conversationId)) {
            throw new BadRequestException("Message does not belong to specified conversation");
        }

        if (!message.getSenderId().equals(principal.getId())) {
            throw new AccessDeniedException("Only the message sender can edit this message");
        }

        if (message.isDeleted()) {
            throw new BadRequestException("Cannot edit a deleted message");
        }

        if (newContent == null || newContent.trim().isEmpty()) {
            throw new BadRequestException("Message content cannot be blank");
        }

        message.setContent(newContent.trim());
        message.setEdited(true);
        message.setUpdatedAt(LocalDateTime.now());
        message = messageRepository.save(message);

        List<MessageAttachment> attachments = attachmentRepository.findByMessageId(messageId);
        MessageResponse response = toMessageResponse(message, attachments);

        broadcastService.broadcastMessageEdited(conversationId, response);
        return response;
    }

    @Override
    @Transactional
    public void deleteMessage(Long conversationId, Long messageId, MessagingPrincipal principal) {
        conversationGuard.validateConversationAccess(conversationId, principal.getId());

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found with ID: " + messageId));

        if (!message.getConversationId().equals(conversationId)) {
            throw new BadRequestException("Message does not belong to specified conversation");
        }

        if (!message.getSenderId().equals(principal.getId())) {
            throw new AccessDeniedException("Only the message sender can delete this message");
        }

        message.setDeleted(true);
        message.setContent("[This message was deleted]");
        message.setUpdatedAt(LocalDateTime.now());
        messageRepository.save(message);

        broadcastService.broadcastMessageDeleted(conversationId, messageId, principal.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> searchMessages(Long conversationId, Long userId, String query, Pageable pageable) {
        conversationGuard.validateConversationAccess(conversationId, userId);
        if (query == null || query.trim().length() < 2) {
            throw new BadRequestException("Search query must be at least 2 characters");
        }

        Page<Message> page = messageRepository.searchInConversation(conversationId, query.trim(), pageable);
        return PageResponse.of(page, msg -> toMessageResponse(msg, Collections.emptyList()));
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(Long userId) {
        Long totalUnread = participantRepository.sumUnreadCountByUserId(userId);
        return UnreadCountResponse.builder().unreadCount(totalUnread != null ? totalUnread : 0L).build();
    }

    @Override
    @Transactional
    public void markMessageRead(Long conversationId, Long messageId, Long userId) {
        conversationGuard.validateConversationAccess(conversationId, userId);

        if (!receiptRepository.existsByMessageIdAndUserId(messageId, userId)) {
            MessageReadReceipt receipt = MessageReadReceipt.builder()
                    .messageId(messageId)
                    .userId(userId)
                    .readAt(LocalDateTime.now())
                    .build();
            receiptRepository.save(receipt);
        }

        participantRepository.markConversationAsRead(conversationId, userId, LocalDateTime.now());
        broadcastService.broadcastReadReceipt(conversationId, userId);
    }

    private MessageResponse toMessageResponse(Message msg, List<MessageAttachment> attachments) {
        List<MessageAttachmentDto> attDtos = attachments != null
                ? attachments.stream().map(a -> MessageAttachmentDto.builder()
                        .id(a.getId())
                        .fileName(a.getFileName())
                        .fileUrl(a.getFileUrl())
                        .fileSize(a.getFileSize())
                        .contentType(a.getContentType())
                        .build()).collect(Collectors.toList())
                : Collections.emptyList();

        List<Long> readBy = receiptRepository.findByMessageId(msg.getId()).stream()
                .map(MessageReadReceipt::getUserId)
                .collect(Collectors.toList());

        return MessageResponse.builder()
                .id(msg.getId())
                .conversationId(msg.getConversationId())
                .senderId(msg.getSenderId())
                .senderType(msg.getSenderType())
                .senderName(msg.getSenderName())
                .type(msg.getType())
                .content(msg.getContent())
                .isEdited(msg.isEdited())
                .isDeleted(msg.isDeleted())
                .replyToMessageId(msg.getReplyToMessageId())
                .readBy(readBy)
                .attachments(attDtos)
                .createdAt(msg.getCreatedAt())
                .updatedAt(msg.getUpdatedAt())
                .build();
    }
}
