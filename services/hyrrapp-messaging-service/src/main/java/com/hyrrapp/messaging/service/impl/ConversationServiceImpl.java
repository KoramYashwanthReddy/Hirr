package com.hyrrapp.messaging.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.messaging.domain.ConversationType;
import com.hyrrapp.messaging.domain.MessageType;
import com.hyrrapp.messaging.domain.ParticipantRole;
import com.hyrrapp.messaging.dto.*;
import com.hyrrapp.messaging.entity.Conversation;
import com.hyrrapp.messaging.entity.ConversationParticipant;
import com.hyrrapp.messaging.entity.Message;
import com.hyrrapp.messaging.repository.ConversationParticipantRepository;
import com.hyrrapp.messaging.repository.ConversationRepository;
import com.hyrrapp.messaging.repository.MessageRepository;
import com.hyrrapp.messaging.security.ConversationAuthorizationGuard;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import com.hyrrapp.messaging.service.ConversationService;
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
public class ConversationServiceImpl implements ConversationService {

    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final MessageRepository messageRepository;
    private final ConversationAuthorizationGuard conversationGuard;
    private final RelationshipCheckClient relationshipCheckClient;
    private final MessagingOutboxPublisher outboxPublisher;
    private final RealtimeBroadcastService broadcastService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ConversationResponse> getUserConversations(Long userId, boolean unreadOnly, Pageable pageable) {
        if (userId == null) {
            throw new BadRequestException("User ID is required");
        }

        Page<Conversation> page = unreadOnly
                ? conversationRepository.findUnreadByParticipantUserId(userId, pageable)
                : conversationRepository.findByParticipantUserId(userId, pageable);

        return PageResponse.of(page, conv -> toConversationResponse(conv, userId));
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationResponse getConversation(Long conversationId, Long userId) {
        conversationGuard.validateConversationAccess(conversationId, userId);
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found with ID: " + conversationId));
        return toConversationResponse(conversation, userId);
    }

    @Override
    @Transactional
    public ConversationResponse createConversation(MessagingPrincipal principal, CreateConversationRequest request) {
        Long creatorId = principal.getId();
        if (request.getType() == ConversationType.DIRECT) {
            Long recipientId = request.getRecipientId();
            if (recipientId == null) {
                throw new BadRequestException("Recipient ID is required for direct conversation");
            }
            if (creatorId.equals(recipientId)) {
                throw new BadRequestException("Cannot create a direct conversation with yourself");
            }
            if (relationshipCheckClient.isBlocked(creatorId, recipientId)) {
                throw new AccessDeniedException("Cannot start conversation: a profile block exists between parties");
            }

            Optional<Conversation> existing = conversationRepository.findDirectConversationBetweenUsers(
                    ConversationType.DIRECT, creatorId, recipientId
            );
            if (existing.isPresent()) {
                return toConversationResponse(existing.get(), creatorId);
            }

            Conversation conversation = Conversation.builder()
                    .type(ConversationType.DIRECT)
                    .title(request.getTitle() != null ? request.getTitle() : "Direct Conversation")
                    .creatorId(creatorId)
                    .companyId(principal.getCompanyId())
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .lastMessageAt(LocalDateTime.now())
                    .lastMessagePreview(request.getInitialMessage() != null ? request.getInitialMessage() : "")
                    .build();

            conversation = conversationRepository.save(conversation);

            ConversationParticipant p1 = ConversationParticipant.builder()
                    .conversationId(conversation.getId())
                    .userId(creatorId)
                    .userType(principal.getRole())
                    .role(ParticipantRole.OWNER)
                    .joinedAt(LocalDateTime.now())
                    .lastReadAt(LocalDateTime.now())
                    .unreadCount(0L)
                    .build();

            ConversationParticipant p2 = ConversationParticipant.builder()
                    .conversationId(conversation.getId())
                    .userId(recipientId)
                    .userType("USER")
                    .role(ParticipantRole.MEMBER)
                    .joinedAt(LocalDateTime.now())
                    .unreadCount(request.getInitialMessage() != null ? 1L : 0L)
                    .build();

            participantRepository.save(p1);
            participantRepository.save(p2);

            if (request.getInitialMessage() != null && !request.getInitialMessage().isBlank()) {
                Message message = Message.builder()
                        .conversationId(conversation.getId())
                        .senderId(creatorId)
                        .senderType(principal.getRole())
                        .senderName(principal.getUsername())
                        .type(MessageType.TEXT)
                        .content(request.getInitialMessage())
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build();
                messageRepository.save(message);
            }

            outboxPublisher.publishEvent(
                    "CONVERSATION_CREATED",
                    String.valueOf(conversation.getId()),
                    Map.of(
                            "conversationId", conversation.getId(),
                            "type", conversation.getType().name(),
                            "creatorId", creatorId,
                            "participantIds", List.of(creatorId, recipientId)
                    ),
                    null
            );

            return toConversationResponse(conversation, creatorId);
        } else if (request.getType() == ConversationType.GROUP) {
            List<Long> participants = request.getParticipantIds() != null
                    ? new ArrayList<>(request.getParticipantIds())
                    : new ArrayList<>();
            if (!participants.contains(creatorId)) {
                participants.add(creatorId);
            }
            if (participants.size() < 2) {
                throw new BadRequestException("Group conversation requires at least 2 participants");
            }

            Conversation conversation = Conversation.builder()
                    .type(ConversationType.GROUP)
                    .title(request.getTitle() != null && !request.getTitle().isBlank() ? request.getTitle() : "Group Chat")
                    .creatorId(creatorId)
                    .companyId(principal.getCompanyId())
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .lastMessageAt(LocalDateTime.now())
                    .build();

            conversation = conversationRepository.save(conversation);

            for (Long pId : participants) {
                ConversationParticipant participant = ConversationParticipant.builder()
                        .conversationId(conversation.getId())
                        .userId(pId)
                        .userType(pId.equals(creatorId) ? principal.getRole() : "USER")
                        .role(pId.equals(creatorId) ? ParticipantRole.OWNER : ParticipantRole.MEMBER)
                        .joinedAt(LocalDateTime.now())
                        .unreadCount(0L)
                        .build();
                participantRepository.save(participant);
            }

            return toConversationResponse(conversation, creatorId);
        }

        throw new BadRequestException("Unsupported conversation creation type: " + request.getType());
    }

    @Override
    @Transactional
    public ConversationResponse getOrCreateDirectConversation(Long user1Id, Long user2Id) {
        if (user1Id.equals(user2Id)) {
            throw new BadRequestException("Cannot create conversation with oneself");
        }

        Optional<Conversation> existing = conversationRepository.findDirectConversationBetweenUsers(
                ConversationType.DIRECT, user1Id, user2Id
        );
        if (existing.isPresent()) {
            return toConversationResponse(existing.get(), user1Id);
        }

        Conversation conversation = Conversation.builder()
                .type(ConversationType.DIRECT)
                .title("Direct Conversation")
                .creatorId(user1Id)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .lastMessageAt(LocalDateTime.now())
                .build();

        conversation = conversationRepository.save(conversation);

        participantRepository.save(ConversationParticipant.builder()
                .conversationId(conversation.getId())
                .userId(user1Id)
                .role(ParticipantRole.OWNER)
                .joinedAt(LocalDateTime.now())
                .build());

        participantRepository.save(ConversationParticipant.builder()
                .conversationId(conversation.getId())
                .userId(user2Id)
                .role(ParticipantRole.MEMBER)
                .joinedAt(LocalDateTime.now())
                .build());

        return toConversationResponse(conversation, user1Id);
    }

    @Override
    @Transactional
    public void markConversationAsRead(Long conversationId, Long userId) {
        conversationGuard.validateConversationAccess(conversationId, userId);
        participantRepository.markConversationAsRead(conversationId, userId, LocalDateTime.now());
        broadcastService.broadcastReadReceipt(conversationId, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversationParticipantDto> getParticipants(Long conversationId, Long userId) {
        conversationGuard.validateConversationAccess(conversationId, userId);
        return participantRepository.findByConversationId(conversationId).stream()
                .map(this::toParticipantDto)
                .collect(Collectors.toList());
    }

    private ConversationResponse toConversationResponse(Conversation conv, Long currentUserId) {
        List<ConversationParticipant> participants = participantRepository.findByConversationId(conv.getId());
        Optional<ConversationParticipant> currentParticipant = participants.stream()
                .filter(p -> p.getUserId().equals(currentUserId))
                .findFirst();

        Long unreadCount = currentParticipant.map(ConversationParticipant::getUnreadCount).orElse(0L);
        boolean isMuted = currentParticipant.map(ConversationParticipant::isMuted).orElse(false);
        boolean isArchived = currentParticipant.map(ConversationParticipant::isArchived).orElse(false);

        List<ConversationParticipantDto> participantDtos = participants.stream()
                .map(this::toParticipantDto)
                .collect(Collectors.toList());

        return ConversationResponse.builder()
                .id(conv.getId())
                .type(conv.getType())
                .title(conv.getTitle())
                .creatorId(conv.getCreatorId())
                .companyId(conv.getCompanyId())
                .lastMessageAt(conv.getLastMessageAt())
                .lastMessagePreview(conv.getLastMessagePreview())
                .unreadCount(unreadCount)
                .isMuted(isMuted)
                .isArchived(isArchived)
                .participants(participantDtos)
                .createdAt(conv.getCreatedAt())
                .updatedAt(conv.getUpdatedAt())
                .build();
    }

    private ConversationParticipantDto toParticipantDto(ConversationParticipant p) {
        return ConversationParticipantDto.builder()
                .id(p.getId())
                .userId(p.getUserId())
                .userType(p.getUserType())
                .role(p.getRole())
                .joinedAt(p.getJoinedAt())
                .lastReadAt(p.getLastReadAt())
                .unreadCount(p.getUnreadCount())
                .isMuted(p.isMuted())
                .isArchived(p.isArchived())
                .build();
    }
}
