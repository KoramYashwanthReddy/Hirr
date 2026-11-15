package com.hyrrapp.modules.support.customer.feedback.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.modules.support.customer.feedback.dto.*;
import com.hyrrapp.modules.support.customer.feedback.service.CustomerSupportFeedbackService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerSupportFeedbackServiceImpl implements CustomerSupportFeedbackService {

    private final SupportTicketService supportTicketService;
    private final TicketHistoryService ticketHistoryService;
    private final ObjectMapper objectMapper;

    // Concurrent in-memory stores for preferences and feedback records
    private final Map<Long, CustomerSupportPreferencesDto> preferencesByUser = new ConcurrentHashMap<>();
    private final Map<String, SupportFeedbackRecordDto> feedbackByRef = new ConcurrentHashMap<>();
    private final Map<String, SupportFeedbackRecordDto> feedbackById = new ConcurrentHashMap<>();

    // Idempotency cache: key -> record
    private final Map<String, SupportFeedbackRecordDto> idempotencyCache = new ConcurrentHashMap<>();

    // Feedback sequential counter
    private final AtomicLong feedbackSeq = new AtomicLong(100);

    // Catalog metadata caches
    private final Map<Integer, String> ratingLabels = new ConcurrentHashMap<>();
    private final Map<String, String> categoryLabels = new ConcurrentHashMap<>();
    private final List<String> securityInvariants = new ArrayList<>();

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private void loadCatalog() {
        ratingLabels.clear();
        categoryLabels.clear();
        securityInvariants.clear();

        try {
            ClassPathResource resource = new ClassPathResource("architecture/customer-support-feedback-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);

                    if (root.has("satisfactionLevels")) {
                        root.path("satisfactionLevels").forEach(node -> {
                            int r = node.path("rating").asInt();
                            String label = node.path("label").asText();
                            ratingLabels.put(r, label);
                        });
                    }

                    if (root.has("feedbackCategories")) {
                        root.path("feedbackCategories").forEach(node -> {
                            String code = node.path("code").asText().toUpperCase();
                            String name = node.path("name").asText();
                            categoryLabels.put(code, name);
                        });
                    }

                    if (root.has("securityInvariants")) {
                        root.path("securityInvariants").forEach(node -> securityInvariants.add(node.asText()));
                    }

                    log.info("Loaded {} satisfaction levels, {} categories, and {} invariants from customer-support-feedback-catalog.json",
                            ratingLabels.size(), categoryLabels.size(), securityInvariants.size());
                }
            } else {
                initFallback();
            }
        } catch (Exception ex) {
            log.warn("Could not load customer-support-feedback-catalog.json, falling back to defaults: {}", ex.getMessage());
            initFallback();
        }
    }

    private void initFallback() {
        ratingLabels.put(1, "Very Dissatisfied");
        ratingLabels.put(2, "Dissatisfied");
        ratingLabels.put(3, "Neutral");
        ratingLabels.put(4, "Satisfied");
        ratingLabels.put(5, "Very Satisfied");

        categoryLabels.put("RESOLUTION_QUALITY", "Resolution Quality");
        categoryLabels.put("RESPONSE_TIME", "Response Time");
        categoryLabels.put("AGENT_HELPFULNESS", "Agent Helpfulness");
        categoryLabels.put("EASE_OF_COMMUNICATION", "Ease of Communication");
        categoryLabels.put("OTHER", "Other");

        securityInvariants.add("Decoupled Feedback & Lifecycle Separation: Submitting satisfaction feedback or CSAT ratings never modifies ticket status, resolution state, or SLA timers");
        securityInvariants.add("Server-Enforced Eligibility: Feedback is strictly limited to tickets in terminal or resolved states (RESOLVED, CLOSED); active tickets reject feedback submissions");
        securityInvariants.add("Strict Anti-IDOR Requester Authorization: Only the verified ticket requester or authorized company member can submit satisfaction feedback");
        securityInvariants.add("Single-Submission & Idempotency Guarantee: Exactly one feedback record is permitted per ticket interaction; duplicate submissions are rejected");
        securityInvariants.add("Mandatory Governance Notice Invariant: Critical security, authentication, and billing notices are non-optional and cannot be disabled by user preferences");
    }

    @Override
    public CustomerSupportPreferencesDto getPreferences(Long userId) {
        if (userId == null) {
            userId = 2L;
        }
        return preferencesByUser.computeIfAbsent(userId, uid -> CustomerSupportPreferencesDto.builder()
                .userId(uid)
                .emailNotificationsEnabled(true)
                .inAppNotificationsEnabled(true)
                .feedbackInvitationsEnabled(true)
                .preferredChannel("IN_APP")
                .mandatorySecurityAlertsEnabled(true)
                .updatedAt(Instant.now())
                .build());
    }

    @Override
    public CustomerSupportPreferencesDto updatePreferences(Long userId, UpdateCustomerSupportPreferencesRequest request) {
        if (userId == null) {
            userId = 2L;
        }
        CustomerSupportPreferencesDto current = getPreferences(userId);

        if (request == null) {
            return current;
        }

        if (request.getPreferredChannel() != null && !request.getPreferredChannel().isBlank()) {
            String channel = request.getPreferredChannel().trim().toUpperCase();
            if (!"IN_APP".equals(channel) && !"EMAIL".equals(channel)) {
                throw new BadRequestException("preferredChannel must be either 'IN_APP' or 'EMAIL'");
            }
            current.setPreferredChannel(channel);
        }

        if (request.getEmailNotificationsEnabled() != null) {
            current.setEmailNotificationsEnabled(request.getEmailNotificationsEnabled());
        }

        if (request.getInAppNotificationsEnabled() != null) {
            current.setInAppNotificationsEnabled(request.getInAppNotificationsEnabled());
        }

        if (request.getFeedbackInvitationsEnabled() != null) {
            current.setFeedbackInvitationsEnabled(request.getFeedbackInvitationsEnabled());
        }

        // Security Invariant: Mandatory security/account alerts cannot be disabled
        current.setMandatorySecurityAlertsEnabled(true);
        current.setUpdatedAt(Instant.now());

        preferencesByUser.put(userId, current);
        log.info("Updated support communication preferences for user {}: channel={}, email={}, inApp={}, feedback={}",
                userId, current.getPreferredChannel(), current.isEmailNotificationsEnabled(),
                current.isInAppNotificationsEnabled(), current.isFeedbackInvitationsEnabled());

        return current;
    }

    @Override
    public SupportFeedbackEligibilityDto checkFeedbackEligibility(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent) {
        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Ticket public reference is required.");
        }
        String normRef = publicReference.trim().toUpperCase();

        TicketDto ticket = supportTicketService.getTicketByReference(normRef, callerUserId, callerEmail, isSupportAgent, null);
        String status = ticket.getStatus() != null ? ticket.getStatus().toUpperCase() : "OPEN";

        SupportFeedbackRecordDto existing = feedbackByRef.get(normRef);
        if (existing != null) {
            return SupportFeedbackEligibilityDto.builder()
                    .publicReference(normRef)
                    .ticketStatus(status)
                    .eligible(false)
                    .ineligibleReason("Feedback has already been submitted for ticket " + normRef + ".")
                    .alreadySubmitted(true)
                    .existingFeedback(existing)
                    .build();
        }

        boolean isTerminalOrResolved = "RESOLVED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status);
        if (!isTerminalOrResolved) {
            return SupportFeedbackEligibilityDto.builder()
                    .publicReference(normRef)
                    .ticketStatus(status)
                    .eligible(false)
                    .ineligibleReason("Feedback can only be submitted once the ticket has been resolved or closed. Current status: " + status)
                    .alreadySubmitted(false)
                    .existingFeedback(null)
                    .build();
        }

        boolean isRequester = callerUserId != null && callerUserId.equals(ticket.getRequesterUserId());
        if (!isSupportAgent && !isRequester) {
            return SupportFeedbackEligibilityDto.builder()
                    .publicReference(normRef)
                    .ticketStatus(status)
                    .eligible(false)
                    .ineligibleReason("Only the ticket requester is authorized to submit satisfaction feedback.")
                    .alreadySubmitted(false)
                    .existingFeedback(null)
                    .build();
        }

        return SupportFeedbackEligibilityDto.builder()
                .publicReference(normRef)
                .ticketStatus(status)
                .eligible(true)
                .ineligibleReason(null)
                .alreadySubmitted(false)
                .existingFeedback(null)
                .build();
    }

    @Override
    public SupportFeedbackRecordDto submitFeedback(String publicReference, SubmitSupportFeedbackRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp) {
        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Ticket public reference is required.");
        }
        String normRef = publicReference.trim().toUpperCase();

        if (request == null || request.getRating() == null) {
            throw new BadRequestException("Satisfaction rating (1 to 5) is required.");
        }
        int rating = request.getRating();
        if (rating < 1 || rating > 5) {
            throw new BadRequestException("Rating must be an integer between 1 and 5.");
        }

        if (request.getComment() != null && request.getComment().length() > 1000) {
            throw new BadRequestException("Feedback comment cannot exceed 1000 characters.");
        }

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            String ikey = "FEEDBACK:" + normRef + ":" + request.getIdempotencyKey().trim();
            if (idempotencyCache.containsKey(ikey)) {
                log.info("Returning cached feedback submission for idempotency key: {}", ikey);
                return idempotencyCache.get(ikey);
            }
        }

        TicketDto ticket = supportTicketService.getTicketByReference(normRef, callerUserId, callerEmail, isSupportAgent, clientIp);

        // Anti-IDOR Authorization: only ticket requester (or support agent) can submit feedback
        boolean isRequester = callerUserId != null && callerUserId.equals(ticket.getRequesterUserId());
        if (!isSupportAgent && !isRequester) {
            throw new AccessDeniedException("Only the ticket requester is authorized to submit satisfaction feedback.");
        }

        // Lifecycle state enforcement: must be RESOLVED or CLOSED
        String status = ticket.getStatus() != null ? ticket.getStatus().toUpperCase() : "OPEN";
        if (!"RESOLVED".equals(status) && !"CLOSED".equals(status)) {
            throw new BadRequestException("Feedback can only be submitted for tickets that are RESOLVED or CLOSED. Current status: " + status);
        }

        // Duplicate submission prevention
        if (feedbackByRef.containsKey(normRef)) {
            throw new DuplicateResourceException("Satisfaction feedback has already been recorded for ticket " + normRef);
        }

        String ratingLabel = ratingLabels.getOrDefault(rating, resolveDefaultRatingLabel(rating));

        String categoryCode = request.getFeedbackCategory() != null && !request.getFeedbackCategory().isBlank()
                ? request.getFeedbackCategory().trim().toUpperCase()
                : "OTHER";
        String categoryLabel = categoryLabels.getOrDefault(categoryCode, categoryCode);

        String trimmedComment = request.getComment() != null ? request.getComment().trim() : null;
        if (trimmedComment != null && trimmedComment.isEmpty()) {
            trimmedComment = null;
        }

        String feedbackId = "FB-" + normRef + "-" + feedbackSeq.incrementAndGet();

        SupportFeedbackRecordDto record = SupportFeedbackRecordDto.builder()
                .feedbackId(feedbackId)
                .ticketId(ticket.getId())
                .publicReference(normRef)
                .requesterUserId(callerUserId != null ? callerUserId : ticket.getRequesterUserId())
                .requesterEmail(callerEmail != null ? callerEmail : ticket.getRequesterEmail())
                .requesterName(callerName != null ? callerName : ticket.getRequesterName())
                .rating(rating)
                .ratingLabel(ratingLabel)
                .feedbackCategory(categoryCode)
                .feedbackCategoryLabel(categoryLabel)
                .comment(trimmedComment)
                .createdAt(Instant.now())
                .build();

        feedbackByRef.put(normRef, record);
        feedbackById.put(feedbackId, record);

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            idempotencyCache.put("FEEDBACK:" + normRef + ":" + request.getIdempotencyKey().trim(), record);
        }

        // Record auditable event in ticket history timeline
        if (ticketHistoryService != null) {
            try {
                ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                        .historyId("HIST-" + feedbackId)
                        .ticketId(ticket.getId())
                        .publicReference(normRef)
                        .activityType("FEEDBACK_SUBMITTED")
                        .summary("Customer satisfaction feedback submitted: " + rating + "/5 (" + ratingLabel + ")")
                        .description("Rating: " + rating + "/5 (" + ratingLabel + ") | Aspect: " + categoryLabel +
                                (trimmedComment != null ? " | Comment: " + trimmedComment : ""))
                        .actorUserId(callerUserId)
                        .actorEmail(callerEmail)
                        .actorDisplayName(callerName)
                        .actorType(isSupportAgent ? "SUPPORT_AGENT" : "CUSTOMER")
                        .visibility("CUSTOMER_VISIBLE")
                        .createdAt(Instant.now())
                        .build());
            } catch (Exception ex) {
                log.warn("Could not log feedback activity into TicketHistoryService: {}", ex.getMessage());
            }
        }

        log.info("Recorded customer feedback {} for ticket {}: rating={}/5, category={}",
                feedbackId, normRef, rating, categoryCode);

        return record;
    }

    @Override
    public SupportFeedbackRecordDto getFeedbackForTicket(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent) {
        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Ticket public reference is required.");
        }
        String normRef = publicReference.trim().toUpperCase();

        // Verify ticket access permissions
        supportTicketService.getTicketByReference(normRef, callerUserId, callerEmail, isSupportAgent, null);

        return feedbackByRef.get(normRef);
    }

    private String resolveDefaultRatingLabel(int rating) {
        return switch (rating) {
            case 1 -> "Very Dissatisfied";
            case 2 -> "Dissatisfied";
            case 3 -> "Neutral";
            case 4 -> "Satisfied";
            case 5 -> "Very Satisfied";
            default -> "Rated " + rating;
        };
    }
}

