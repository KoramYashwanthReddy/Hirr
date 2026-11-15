package com.hyrrapp.modules.support.identityresolution.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.chat.dto.ChatSessionDto;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import com.hyrrapp.modules.support.email.dto.EmailDeliveryRecordDto;
import com.hyrrapp.modules.support.email.service.SupportEmailChannelService;
import com.hyrrapp.modules.support.identityresolution.dto.*;
import com.hyrrapp.modules.support.identityresolution.service.CrossChannelIdentityResolutionService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CrossChannelIdentityResolutionServiceImpl implements CrossChannelIdentityResolutionService {

    private final SupportTicketService ticketService;
    private final SupportChatService chatService;
    private final SupportEmailChannelService emailChannelService;
    private final UserRepository userRepository;

    private final Map<String, ChannelIdentityDto> identitiesById = new ConcurrentHashMap<>();
    private final Map<String, IdentityConflictDto> conflictsById = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> continuityLinks = new ConcurrentHashMap<>();

    @Autowired
    public CrossChannelIdentityResolutionServiceImpl(
            @Lazy @Autowired(required = false) SupportTicketService ticketService,
            @Lazy @Autowired(required = false) SupportChatService chatService,
            @Lazy @Autowired(required = false) SupportEmailChannelService emailChannelService,
            @Lazy @Autowired(required = false) UserRepository userRepository) {
        this.ticketService = ticketService;
        this.chatService = chatService;
        this.emailChannelService = emailChannelService;
        this.userRepository = userRepository;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/cross-channel-identity-continuity-catalog.json");
            if (resource.exists()) {
                ObjectMapper mapper = new ObjectMapper();
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = mapper.readTree(is);
                    JsonNode seeds = root.path("seedIdentities");
                    if (seeds.isArray()) {
                        for (JsonNode node : seeds) {
                            String identityId = node.path("identityId").asText();
                            Long customerId = node.path("customerId").asLong();
                            String customerEmail = node.path("customerEmail").asText();
                            ChannelType channelType = ChannelType.valueOf(node.path("channelType").asText());
                            String channelIdentifier = node.path("channelIdentifier").asText();
                            ChannelIdentityVerificationStatus status = ChannelIdentityVerificationStatus.valueOf(node.path("verificationStatus").asText("VERIFIED"));
                            String method = node.path("verificationMethod").asText("PRIMARY_AUTHENTICATED_SESSION");
                            boolean isPrimary = node.path("isPrimary").asBoolean(false);
                            String companyId = node.path("companyId").asText("GLOBAL");

                            ChannelIdentityDto dto = ChannelIdentityDto.builder()
                                    .identityId(identityId)
                                    .customerId(customerId)
                                    .customerEmail(customerEmail)
                                    .channelType(channelType)
                                    .channelIdentifier(channelIdentifier)
                                    .verificationStatus(status)
                                    .verificationMethod(method)
                                    .verifiedAt(Instant.now())
                                    .isPrimary(isPrimary)
                                    .companyId(companyId)
                                    .createdAt(Instant.now())
                                    .updatedAt(Instant.now())
                                    .lastUsedAt(Instant.now())
                                    .build();

                            identitiesById.put(identityId, dto);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not load seed identities from catalog: {}. Using programmatic fallback.", e.getMessage());
            initFallback();
        }

        if (identitiesById.isEmpty()) {
            initFallback();
        }
        log.info("Initialized CrossChannelIdentityResolutionService with {} identities", identitiesById.size());
    }

    private void initFallback() {
        ChannelIdentityDto id1 = ChannelIdentityDto.builder()
                .identityId("CHID-A101-EMAIL")
                .customerId(2L)
                .customerEmail("candidate@hirrapp.com")
                .channelType(ChannelType.EMAIL)
                .channelIdentifier("candidate@hirrapp.com")
                .verificationStatus(ChannelIdentityVerificationStatus.VERIFIED)
                .verificationMethod("PRIMARY_AUTHENTICATED_SESSION")
                .verifiedAt(Instant.now())
                .isPrimary(true)
                .companyId("GLOBAL")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .lastUsedAt(Instant.now())
                .build();

        ChannelIdentityDto id2 = ChannelIdentityDto.builder()
                .identityId("CHID-A102-INAPP")
                .customerId(2L)
                .customerEmail("candidate@hirrapp.com")
                .channelType(ChannelType.IN_APP)
                .channelIdentifier("user-2")
                .verificationStatus(ChannelIdentityVerificationStatus.VERIFIED)
                .verificationMethod("PRIMARY_AUTHENTICATED_SESSION")
                .verifiedAt(Instant.now())
                .isPrimary(true)
                .companyId("GLOBAL")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .lastUsedAt(Instant.now())
                .build();

        ChannelIdentityDto id3 = ChannelIdentityDto.builder()
                .identityId("CHID-A103-CHAT")
                .customerId(2L)
                .customerEmail("candidate@hirrapp.com")
                .channelType(ChannelType.LIVE_CHAT)
                .channelIdentifier("CHAT-9K2M4P7X")
                .verificationStatus(ChannelIdentityVerificationStatus.VERIFIED)
                .verificationMethod("LIVE_CHAT_HANDSHAKE")
                .verifiedAt(Instant.now())
                .isPrimary(false)
                .companyId("GLOBAL")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .lastUsedAt(Instant.now())
                .build();

        identitiesById.put(id1.getIdentityId(), id1);
        identitiesById.put(id2.getIdentityId(), id2);
        identitiesById.put(id3.getIdentityId(), id3);
    }

    @Override
    public List<ChannelIdentityDto> getIdentitiesForCustomer(Long customerId) {
        if (customerId == null) {
            return Collections.emptyList();
        }
        return identitiesById.values().stream()
                .filter(id -> customerId.equals(id.getCustomerId()))
                .sorted(Comparator.comparing(ChannelIdentityDto::isPrimary).reversed()
                        .thenComparing(ChannelIdentityDto::getCreatedAt))
                .collect(Collectors.toList());
    }

    @Override
    public ChannelIdentityDto linkIdentity(Long customerId, LinkChannelIdentityRequest request, Long actorUserId, String actorRole) {
        assertNotAuditor(actorRole, "link channel identities");

        if (customerId == null) {
            throw new BadRequestException("customerId is required");
        }
        if (request == null || request.getChannelType() == null || request.getChannelIdentifier() == null || request.getChannelIdentifier().trim().isBlank()) {
            throw new BadRequestException("channelType and channelIdentifier are required");
        }

        String rawIdentifier = request.getChannelIdentifier().trim().toLowerCase();
        ChannelType channelType = request.getChannelType();

        // 1. Conflict Detection: Check if channelIdentifier is already linked to another customer
        Optional<ChannelIdentityDto> existingMatch = identitiesById.values().stream()
                .filter(id -> id.getChannelType() == channelType &&
                              id.getChannelIdentifier().equalsIgnoreCase(rawIdentifier) &&
                              id.getVerificationStatus() == ChannelIdentityVerificationStatus.VERIFIED &&
                              !Objects.equals(id.getCustomerId(), customerId))
                .findFirst();

        if (existingMatch.isPresent()) {
            ChannelIdentityDto existing = existingMatch.get();
            String conflictId = "ICONF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

            IdentityConflictDto conflict = IdentityConflictDto.builder()
                    .conflictId(conflictId)
                    .channelType(channelType)
                    .channelIdentifier(rawIdentifier)
                    .existingCustomerId(existing.getCustomerId())
                    .existingCustomerEmail(existing.getCustomerEmail())
                    .claimedCustomerId(customerId)
                    .claimedCustomerEmail("customer-" + customerId + "@hirrapp.com")
                    .conflictReason("Channel identifier " + rawIdentifier + " is already verified for customer " + existing.getCustomerId())
                    .status(IdentityConflictStatus.DETECTED)
                    .createdAt(Instant.now())
                    .build();

            conflictsById.put(conflictId, conflict);
            log.warn("Cross-channel identity conflict detected: {} claimed by customer {} is already verified for customer {}",
                    rawIdentifier, customerId, existing.getCustomerId());

            // Create claimant record with CONFLICT_DETECTED status (safe against false matches)
            String newId = "CHID-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            ChannelIdentityDto conflictIdentity = ChannelIdentityDto.builder()
                    .identityId(newId)
                    .customerId(customerId)
                    .customerEmail("customer-" + customerId + "@hirrapp.com")
                    .channelType(channelType)
                    .channelIdentifier(rawIdentifier)
                    .verificationStatus(ChannelIdentityVerificationStatus.CONFLICT_DETECTED)
                    .verificationMethod(request.getVerificationMethod() != null ? request.getVerificationMethod() : "PENDING_STAFF_REVIEW")
                    .isPrimary(false)
                    .companyId("GLOBAL")
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            identitiesById.put(newId, conflictIdentity);
            throw new IdentityConflictException("Channel identity " + rawIdentifier + " is already associated with another customer account. A conflict review record has been created (ID: " + conflictId + ").");
        }

        // 2. Check if customer already has this identity linked
        Optional<ChannelIdentityDto> alreadyLinked = identitiesById.values().stream()
                .filter(id -> Objects.equals(id.getCustomerId(), customerId) &&
                              id.getChannelType() == channelType &&
                              id.getChannelIdentifier().equalsIgnoreCase(rawIdentifier))
                .findFirst();

        if (alreadyLinked.isPresent()) {
            return alreadyLinked.get();
        }

        // 3. Verification method evaluation
        ChannelIdentityVerificationStatus initialStatus = ChannelIdentityVerificationStatus.PENDING_VERIFICATION;
        Instant verifiedAt = null;
        String method = request.getVerificationMethod();

        if (channelType == ChannelType.IN_APP && Objects.equals(actorUserId, customerId)) {
            initialStatus = ChannelIdentityVerificationStatus.VERIFIED;
            verifiedAt = Instant.now();
            method = "PRIMARY_AUTHENTICATED_SESSION";
        } else if (channelType == ChannelType.EMAIL) {
            String customerEmail = resolveCustomerEmail(customerId);
            if (rawIdentifier.equalsIgnoreCase(customerEmail)) {
                initialStatus = ChannelIdentityVerificationStatus.VERIFIED;
                verifiedAt = Instant.now();
                method = "PRIMARY_AUTHENTICATED_SESSION";
            } else if (request.getVerificationEvidence() != null && !request.getVerificationEvidence().isBlank()) {
                initialStatus = ChannelIdentityVerificationStatus.VERIFIED;
                verifiedAt = Instant.now();
                method = "EMAIL_CONFIRMATION_PIN";
            }
        } else if (channelType == ChannelType.LIVE_CHAT) {
            if (chatService != null) {
                try {
                    ChatSessionDto session = chatService.getSession(rawIdentifier, customerId, true);
                    if (session != null) {
                        initialStatus = ChannelIdentityVerificationStatus.VERIFIED;
                        verifiedAt = Instant.now();
                        method = "LIVE_CHAT_HANDSHAKE";
                    }
                } catch (Exception ignored) {}
            }
        }

        // If primary flag is set, clear other primary flags for this channel type
        if (request.isSetPrimary()) {
            identitiesById.values().stream()
                    .filter(id -> Objects.equals(id.getCustomerId(), customerId) && id.getChannelType() == channelType)
                    .forEach(id -> id.setPrimary(false));
        }

        String identityId = "CHID-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ChannelIdentityDto identityDto = ChannelIdentityDto.builder()
                .identityId(identityId)
                .customerId(customerId)
                .customerEmail(resolveCustomerEmail(customerId))
                .channelType(channelType)
                .channelIdentifier(rawIdentifier)
                .verificationStatus(initialStatus)
                .verificationMethod(method != null ? method : "UNVERIFIED_INTAKE")
                .verifiedAt(verifiedAt)
                .isPrimary(request.isSetPrimary())
                .companyId(resolveCustomerCompany(customerId))
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .lastUsedAt(Instant.now())
                .build();

        identitiesById.put(identityId, identityDto);
        log.info("Linked channel identity {} for customer {} with status {}", identityId, customerId, initialStatus);
        return identityDto;
    }

    @Override
    public ChannelIdentityDto verifyIdentity(String identityId, VerifyChannelIdentityRequest request, Long actorUserId) {
        ChannelIdentityDto identity = identitiesById.get(identityId);
        if (identity == null) {
            throw new ResourceNotFoundException("Channel identity not found: " + identityId);
        }

        if (identity.getVerificationStatus() == ChannelIdentityVerificationStatus.VERIFIED) {
            return identity;
        }

        if (request == null || request.getVerificationToken() == null || request.getVerificationToken().trim().isBlank()) {
            throw new BadRequestException("Verification token or confirmation evidence is required");
        }

        identity.setVerificationStatus(ChannelIdentityVerificationStatus.VERIFIED);
        identity.setVerifiedAt(Instant.now());
        identity.setVerificationMethod(identity.getVerificationMethod() != null ? identity.getVerificationMethod() : "EMAIL_CONFIRMATION_PIN");
        identity.setUpdatedAt(Instant.now());
        identity.setLastUsedAt(Instant.now());

        log.info("Channel identity {} successfully verified for customer {}", identityId, identity.getCustomerId());
        return identity;
    }

    @Override
    public ChannelIdentityDto revokeIdentity(String identityId, String reason, Long actorUserId, String actorRole) {
        assertNotAuditor(actorRole, "revoke channel identities");

        ChannelIdentityDto identity = identitiesById.get(identityId);
        if (identity == null) {
            throw new ResourceNotFoundException("Channel identity not found: " + identityId);
        }

        identity.setVerificationStatus(ChannelIdentityVerificationStatus.REVOKED);
        identity.setPrimary(false);
        identity.setUpdatedAt(Instant.now());

        log.info("Channel identity {} revoked for customer {}. Reason: {}", identityId, identity.getCustomerId(), reason);
        return identity;
    }

    @Override
    public CustomerContinuitySummaryDto getContinuitySummary(Long customerId) {
        if (customerId == null) {
            throw new BadRequestException("customerId is required");
        }

        List<ChannelIdentityDto> identities = getIdentitiesForCustomer(customerId);
        List<UnifiedConversationTimelineItemDto> timeline = getContinuityTimeline(customerId);

        int activeTickets = (int) timeline.stream()
                .filter(i -> "TICKET".equals(i.getItemType()) && !"CLOSED".equalsIgnoreCase(i.getStatus()) && !"RESOLVED".equalsIgnoreCase(i.getStatus()))
                .count();

        int activeChats = (int) timeline.stream()
                .filter(i -> "LIVE_CHAT_SESSION".equals(i.getItemType()) && "ACTIVE".equalsIgnoreCase(i.getStatus()))
                .count();

        int verifiedCount = (int) identities.stream()
                .filter(i -> i.getVerificationStatus() == ChannelIdentityVerificationStatus.VERIFIED)
                .count();

        boolean hasActiveConflicts = conflictsById.values().stream()
                .anyMatch(c -> (Objects.equals(c.getExistingCustomerId(), customerId) || Objects.equals(c.getClaimedCustomerId(), customerId)) &&
                               (c.getStatus() == IdentityConflictStatus.DETECTED || c.getStatus() == IdentityConflictStatus.PENDING_REVIEW));

        return CustomerContinuitySummaryDto.builder()
                .customerId(customerId)
                .customerEmail(resolveCustomerEmail(customerId))
                .customerName(resolveCustomerName(customerId))
                .companyId(resolveCustomerCompany(customerId))
                .identities(identities)
                .timeline(timeline)
                .activeTicketsCount(activeTickets)
                .activeChatSessionsCount(activeChats)
                .verifiedChannelsCount(verifiedCount)
                .hasActiveConflicts(hasActiveConflicts)
                .build();
    }

    @Override
    public List<UnifiedConversationTimelineItemDto> getContinuityTimeline(Long customerId) {
        if (customerId == null) {
            return Collections.emptyList();
        }

        List<UnifiedConversationTimelineItemDto> items = new ArrayList<>();
        String customerEmail = resolveCustomerEmail(customerId);

        // 1. In-App Support Tickets from SupportTicketService
        if (ticketService != null) {
            try {
                TicketPageResponse<TicketDto> ticketPage = ticketService.getRequesterTickets(customerId, 0, 50, "ALL");
                if (ticketPage != null && ticketPage.getItems() != null) {
                    for (TicketDto ticket : ticketPage.getItems()) {
                        String tckRef = ticket.getPublicReference();
                        items.add(UnifiedConversationTimelineItemDto.builder()
                                .itemId("TL-TCK-" + tckRef)
                                .itemType("TICKET")
                                .channel(ChannelType.IN_APP)
                                .reference(tckRef)
                                .title(ticket.getSubject())
                                .snippet(ticket.getDescription() != null && ticket.getDescription().length() > 100
                                        ? ticket.getDescription().substring(0, 97) + "..."
                                        : ticket.getDescription())
                                .status(ticket.getStatus() != null ? ticket.getStatus() : "OPEN")
                                .timestamp(ticket.getCreatedAt() != null ? ticket.getCreatedAt() : Instant.now())
                                .actorName(ticket.getRequesterName() != null ? ticket.getRequesterName() : "Customer")
                                .actorType("CUSTOMER")
                                .relatedTicketReference(tckRef)
                                .build());

                        // Also query email deliveries for this ticket from SupportEmailChannelService
                        if (emailChannelService != null && tckRef != null) {
                            try {
                                List<EmailDeliveryRecordDto> deliveries = emailChannelService.getDeliveriesForTicket(tckRef);
                                if (deliveries != null) {
                                    for (EmailDeliveryRecordDto del : deliveries) {
                                        items.add(UnifiedConversationTimelineItemDto.builder()
                                                .itemId("TL-DELV-" + del.getId())
                                                .itemType("EMAIL_DELIVERY")
                                                .channel(ChannelType.EMAIL)
                                                .reference(del.getId())
                                                .title("Email Delivery (" + (del.getStatus() != null ? del.getStatus() : "SENT") + ")")
                                                .snippet(del.getSubject() + " -> " + del.getRecipientEmail())
                                                .status(del.getStatus() != null ? del.getStatus() : "SENT")
                                                .timestamp(del.getCreatedAt() != null ? del.getCreatedAt() : Instant.now())
                                                .actorName("Email System")
                                                .actorType("SYSTEM")
                                                .relatedTicketReference(tckRef)
                                                .build());
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to retrieve tickets for continuity timeline: {}", e.getMessage());
            }
        }

        // 2. Live Chat Sessions from SupportChatService
        if (chatService != null) {
            try {
                List<ChatSessionDto> chatSessions = chatService.getCustomerSessions(customerId);
                if (chatSessions != null) {
                    for (ChatSessionDto session : chatSessions) {
                        items.add(UnifiedConversationTimelineItemDto.builder()
                                .itemId("TL-CHAT-" + session.getSessionId())
                                .itemType("LIVE_CHAT_SESSION")
                                .channel(ChannelType.LIVE_CHAT)
                                .reference(session.getSessionId())
                                .title(session.getSubject() != null ? session.getSubject() : "Live Chat Session")
                                .snippet("Live chat in queue " + session.getQueueName() + ". Messages: " + session.getMessageCount())
                                .status(session.getStatus() != null ? session.getStatus().name() : "ACTIVE")
                                .timestamp(session.getCreatedAt() != null ? session.getCreatedAt() : Instant.now())
                                .actorName(session.getCustomerName() != null ? session.getCustomerName() : "Customer")
                                .actorType("CUSTOMER")
                                .relatedTicketReference(session.getConvertedTicketReference())
                                .build());
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to retrieve chat sessions for continuity timeline: {}", e.getMessage());
            }
        }

        // Sort chronologically, newest first
        items.sort(Comparator.comparing(UnifiedConversationTimelineItemDto::getTimestamp).reversed());
        return items;
    }

    @Override
    public List<IdentityConflictDto> getPendingConflicts() {
        return conflictsById.values().stream()
                .filter(c -> c.getStatus() == IdentityConflictStatus.DETECTED || c.getStatus() == IdentityConflictStatus.PENDING_REVIEW)
                .sorted(Comparator.comparing(IdentityConflictDto::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public IdentityConflictDto resolveConflict(String conflictId, ResolveConflictRequest request, Long actorUserId, String actorRole) {
        assertNotAuditor(actorRole, "resolve identity conflicts");

        IdentityConflictDto conflict = conflictsById.get(conflictId);
        if (conflict == null) {
            throw new ResourceNotFoundException("Identity conflict record not found: " + conflictId);
        }

        String action = request.getAction().toUpperCase();
        if ("LINK_TO_CLAIMANT".equals(action)) {
            // Unlink from existing customer, verify for claimant
            identitiesById.values().stream()
                    .filter(id -> Objects.equals(id.getCustomerId(), conflict.getExistingCustomerId()) &&
                                  id.getChannelType() == conflict.getChannelType() &&
                                  id.getChannelIdentifier().equalsIgnoreCase(conflict.getChannelIdentifier()))
                    .forEach(id -> {
                        id.setVerificationStatus(ChannelIdentityVerificationStatus.REVOKED);
                        id.setPrimary(false);
                    });

            identitiesById.values().stream()
                    .filter(id -> Objects.equals(id.getCustomerId(), conflict.getClaimedCustomerId()) &&
                                  id.getChannelType() == conflict.getChannelType() &&
                                  id.getChannelIdentifier().equalsIgnoreCase(conflict.getChannelIdentifier()))
                    .forEach(id -> {
                        id.setVerificationStatus(ChannelIdentityVerificationStatus.VERIFIED);
                        id.setVerifiedAt(Instant.now());
                        id.setVerificationMethod("STAFF_MANUAL_VERIFICATION");
                    });

            conflict.setStatus(IdentityConflictStatus.RESOLVED);
        } else if ("REJECT_CLAIM".equals(action)) {
            identitiesById.values().stream()
                    .filter(id -> Objects.equals(id.getCustomerId(), conflict.getClaimedCustomerId()) &&
                                  id.getChannelType() == conflict.getChannelType() &&
                                  id.getChannelIdentifier().equalsIgnoreCase(conflict.getChannelIdentifier()))
                    .forEach(id -> id.setVerificationStatus(ChannelIdentityVerificationStatus.REVOKED));

            conflict.setStatus(IdentityConflictStatus.REJECTED);
        } else {
            conflict.setStatus(IdentityConflictStatus.RESOLVED);
        }

        conflict.setResolutionNotes(request.getResolutionNotes());
        conflict.setResolvedByUserId(actorUserId);
        conflict.setResolvedAt(Instant.now());

        log.info("Resolved identity conflict {} with action {}. Notes: {}", conflictId, action, request.getResolutionNotes());
        return conflict;
    }

    @Override
    public void associateInteractionToTicket(AssociateInteractionRequest request, Long actorUserId, String actorRole) {
        assertNotAuditor(actorRole, "associate interactions to tickets");

        if (request == null || request.getTargetTicketReference() == null || request.getInteractionReference() == null) {
            throw new BadRequestException("targetTicketReference and interactionReference are required");
        }

        if (ticketService != null) {
            Optional<TicketDto> ticketOpt = ticketService.findTicketByReference(request.getTargetTicketReference());
            if (ticketOpt.isEmpty()) {
                throw new ResourceNotFoundException("Target ticket not found: " + request.getTargetTicketReference());
            }
        }

        String linkId = "CCL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Map<String, Object> record = new HashMap<>();
        record.put("linkId", linkId);
        record.put("interactionType", request.getInteractionType());
        record.put("interactionReference", request.getInteractionReference());
        record.put("targetTicketReference", request.getTargetTicketReference());
        record.put("associationReason", request.getAssociationReason() != null ? request.getAssociationReason() : "Agent cross-channel association");
        record.put("associatedByUserId", actorUserId);
        record.put("createdAt", Instant.now());

        continuityLinks.put(linkId, record);
        log.info("Created cross-channel continuity link between {} ({}) and ticket {}",
                request.getInteractionReference(), request.getInteractionType(), request.getTargetTicketReference());
    }

    @Override
    public CustomerIdentityLookupDto lookupCustomerByChannelIdentifier(ChannelType channelType, String identifier) {
        if (channelType == null || identifier == null || identifier.trim().isBlank()) {
            throw new BadRequestException("channelType and identifier are required");
        }

        String raw = identifier.trim().toLowerCase();
        Optional<ChannelIdentityDto> match = identitiesById.values().stream()
                .filter(id -> id.getChannelType() == channelType &&
                              id.getChannelIdentifier().equalsIgnoreCase(raw) &&
                              id.getVerificationStatus() == ChannelIdentityVerificationStatus.VERIFIED)
                .findFirst();

        if (match.isEmpty()) {
            throw new ResourceNotFoundException("No verified customer found for channel identifier: " + identifier);
        }

        ChannelIdentityDto identity = match.get();
        Long customerId = identity.getCustomerId();
        List<ChannelIdentityDto> allCustomerIdentities = getIdentitiesForCustomer(customerId);

        boolean hasConflict = conflictsById.values().stream()
                .anyMatch(c -> Objects.equals(c.getExistingCustomerId(), customerId) &&
                               (c.getStatus() == IdentityConflictStatus.DETECTED || c.getStatus() == IdentityConflictStatus.PENDING_REVIEW));

        return CustomerIdentityLookupDto.builder()
                .customerId(customerId)
                .email(identity.getCustomerEmail())
                .name(resolveCustomerName(customerId))
                .companyId(identity.getCompanyId())
                .linkedIdentities(allCustomerIdentities)
                .hasConflict(hasConflict)
                .build();
    }

    private void assertNotAuditor(String actorRole, String operation) {
        if (actorRole != null && (actorRole.contains("AUDITOR") || actorRole.contains("QUALITY_AUDITOR"))) {
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot " + operation);
        }
    }

    private String resolveCustomerEmail(Long customerId) {
        if (customerId == null) return "user@hirrapp.com";
        if (userRepository != null) {
            Optional<User> user = userRepository.findById(customerId);
            if (user.isPresent() && user.get().getEmail() != null) {
                return user.get().getEmail();
            }
        }
        return "customer-" + customerId + "@hirrapp.com";
    }

    private String resolveCustomerName(Long customerId) {
        if (customerId == null) return "Customer";
        if (userRepository != null) {
            Optional<User> user = userRepository.findById(customerId);
            if (user.isPresent()) {
                String first = user.get().getFirstName();
                String last = user.get().getLastName();
                if (first != null || last != null) {
                    return ((first != null ? first : "") + " " + (last != null ? last : "")).trim();
                }
            }
        }
        return "Customer #" + customerId;
    }

    private String resolveCustomerCompany(Long customerId) {
        return "GLOBAL";
    }
}
