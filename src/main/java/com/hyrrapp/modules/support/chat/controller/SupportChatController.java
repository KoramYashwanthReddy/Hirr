package com.hyrrapp.modules.support.chat.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.security.TicketActorResolver;
import com.hyrrapp.modules.support.chat.dto.*;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/chat")
public class SupportChatController {

    private final SupportChatService chatService;
    private final UserRepository userRepository;

    public SupportChatController(SupportChatService chatService, UserRepository userRepository) {
        this.chatService = chatService;
        this.userRepository = userRepository;
    }

    /**
     * Authenticated customer initiates a new live-chat support session.
     */
    @PostMapping("/sessions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ChatSessionDto> createSession(
            @Valid @RequestBody CreateChatSessionRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "create chat sessions");

        Long customerId = resolveUserId(authentication);
        String customerEmail = resolveEmail(authentication);
        String customerName = resolveName(authentication);

        ChatSessionDto session = chatService.createSession(request, customerId, customerEmail, customerName);
        return ResponseEntity.status(HttpStatus.CREATED).body(session);
    }

    /**
     * Retrieve details of a specific chat session with access control.
     */
    @GetMapping("/sessions/{sessionId}")
    @PreAuthorize("@supportSecurity.canAccessChatSession(#sessionId)")
    public ResponseEntity<ChatSessionDto> getSession(
            @PathVariable String sessionId,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        boolean isStaff = isSupportStaff(authentication);

        ChatSessionDto session = chatService.getSession(sessionId, callerUserId, isStaff);
        return ResponseEntity.ok(session);
    }

    /**
     * Retrieve paginated message history for an active or completed chat session.
     */
    @GetMapping("/sessions/{sessionId}/messages")
    @PreAuthorize("@supportSecurity.canAccessChatSession(#sessionId)")
    public ResponseEntity<List<ChatMessageDto>> getSessionMessages(
            @PathVariable String sessionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        boolean isStaff = isSupportStaff(authentication);

        List<ChatMessageDto> messages = chatService.getSessionMessages(sessionId, page, size, callerUserId, isStaff);
        return ResponseEntity.ok(messages);
    }

    /**
     * Submit a chat message (REST fallback and reconnect sync).
     */
    @PostMapping("/sessions/{sessionId}/messages")
    @PreAuthorize("@supportSecurity.canAccessChatSession(#sessionId)")
    public ResponseEntity<ChatMessageDto> postMessage(
            @PathVariable String sessionId,
            @Valid @RequestBody SendChatMessageRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "send chat messages");

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        String callerName = resolveName(authentication);
        String callerRole = resolveRole(authentication);
        boolean isStaff = isSupportStaff(authentication);
        String senderType = isStaff ? "AGENT" : "CUSTOMER";

        ChatMessageDto message = chatService.postMessage(
                sessionId, request, callerUserId, callerEmail, callerName, callerRole, senderType);
        return ResponseEntity.status(HttpStatus.CREATED).body(message);
    }

    /**
     * Support agent accepts and binds an unassigned/queued chat session.
     */
    @PostMapping("/sessions/{sessionId}/accept")
    @PreAuthorize("@supportSecurity.canAcceptChatSession(#sessionId)")
    public ResponseEntity<ChatSessionDto> acceptSession(
            @PathVariable String sessionId,
            @RequestBody(required = false) AcceptChatSessionRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "accept chat sessions");

        Long agentUserId = resolveUserId(authentication);
        String agentEmail = resolveEmail(authentication);
        String agentName = resolveName(authentication);
        String agentRole = resolveRole(authentication);

        ChatSessionDto session = chatService.acceptSession(sessionId, agentUserId, agentEmail, agentName, agentRole);
        return ResponseEntity.ok(session);
    }

    /**
     * Transfer session to another queue or specialist agent.
     */
    @PostMapping("/sessions/{sessionId}/transfer")
    @PreAuthorize("@supportSecurity.canAcceptChatSession(#sessionId)")
    public ResponseEntity<ChatSessionDto> transferSession(
            @PathVariable String sessionId,
            @Valid @RequestBody TransferChatSessionRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "transfer chat sessions");

        Long callerUserId = resolveUserId(authentication);
        String callerRole = resolveRole(authentication);

        ChatSessionDto transferred = chatService.transferSession(sessionId, request, callerUserId, callerRole);
        return ResponseEntity.ok(transferred);
    }

    /**
     * Cleanly terminate/end an active chat session.
     */
    @PostMapping("/sessions/{sessionId}/end")
    @PreAuthorize("@supportSecurity.canAccessChatSession(#sessionId)")
    public ResponseEntity<ChatSessionDto> endSession(
            @PathVariable String sessionId,
            @RequestBody(required = false) EndChatSessionRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "end chat sessions");

        Long callerUserId = resolveUserId(authentication);
        String callerRole = resolveRole(authentication);
        boolean isStaff = isSupportStaff(authentication);
        String reason = request != null ? request.getReason() : null;

        ChatSessionDto ended = chatService.endSession(sessionId, reason, callerUserId, callerRole, isStaff);
        return ResponseEntity.ok(ended);
    }

    /**
     * Convert an active or completed chat session into a canonical support ticket.
     */
    @PostMapping("/sessions/{sessionId}/convert-to-ticket")
    @PreAuthorize("@supportSecurity.canConvertChatToTicket(#sessionId)")
    public ResponseEntity<ChatToTicketResultDto> convertChatToTicket(
            @PathVariable String sessionId,
            @RequestBody(required = false) ConvertChatToTicketRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "convert chat sessions to tickets");

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        String callerName = resolveName(authentication);
        String callerRole = resolveRole(authentication);
        boolean isStaff = isSupportStaff(authentication);

        ChatToTicketResultDto result = chatService.convertChatToTicket(
                sessionId, request, callerUserId, callerEmail, callerName, callerRole, isStaff);
        return ResponseEntity.ok(result);
    }

    /**
     * Support agent view of queued/unassigned chat sessions.
     */
    @GetMapping("/queue")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<ChatSessionDto>> getChatQueue(
            @RequestParam(required = false) String queueId,
            Authentication authentication) {

        Long agentUserId = resolveUserId(authentication);
        List<ChatSessionDto> queue = chatService.getQueuedSessions(queueId, agentUserId, "GLOBAL");
        return ResponseEntity.ok(queue);
    }

    /**
     * Support agent's currently assigned active chat sessions.
     */
    @GetMapping("/agent/active")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<ChatSessionDto>> getAgentActiveSessions(
            Authentication authentication) {

        Long agentUserId = resolveUserId(authentication);
        List<ChatSessionDto> active = chatService.getAgentActiveSessions(agentUserId);
        return ResponseEntity.ok(active);
    }

    /**
     * Customer's past and current chat sessions.
     */
    @GetMapping("/customer/my-sessions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ChatSessionDto>> getCustomerSessions(
            Authentication authentication) {

        Long customerId = resolveUserId(authentication);
        List<ChatSessionDto> sessions = chatService.getCustomerSessions(customerId);
        return ResponseEntity.ok(sessions);
    }

    /**
     * Real-time availability check (online agents, wait time).
     */
    @GetMapping("/availability")
    public ResponseEntity<ChatAvailabilityDto> getAvailability(
            @RequestParam(required = false) String queueId) {

        ChatAvailabilityDto availability = chatService.getAvailability(queueId);
        return ResponseEntity.ok(availability);
    }

    // Helper methods
    private Long resolveUserId(Authentication authentication) {
        return requireActiveUser(authentication).getId();
    }

    private String resolveEmail(Authentication authentication) {
        return requireActiveUser(authentication).getEmail();
    }

    private String resolveName(Authentication authentication) {
        User user = requireActiveUser(authentication);
        if (user.getName() != null && !user.getName().isBlank()) return user.getName().trim();
        return (user.getFirstName() + " " + user.getLastName()).trim();
    }

    private String resolveRole(Authentication authentication) {
        Authentication auth = authentication;
        if (auth != null && auth.getAuthorities() != null && !auth.getAuthorities().isEmpty()) {
            return auth.getAuthorities().stream().map(org.springframework.security.core.GrantedAuthority::getAuthority)
                    .filter(role -> role.startsWith("ROLE_SUPPORT_") || "ROLE_ADMIN".equals(role) || "ROLE_SUPER_ADMIN".equals(role))
                    .findFirst().orElseGet(() -> auth.getAuthorities().iterator().next().getAuthority());
        }
        return "ROLE_USER";
    }

    private boolean isSupportStaff(Authentication authentication) {
        Authentication auth = authentication;
        if (auth == null || auth.getAuthorities() == null) return false;
        return auth.getAuthorities().stream().anyMatch(a -> {
            String role = a.getAuthority();
            return role.startsWith("ROLE_SUPPORT_") || role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN");
        });
    }

    private void assertNotAuditor(Authentication authentication, String operation) {
        if (authentication == null || authentication.getAuthorities() == null) return;
        boolean isAuditor = authentication.getAuthorities().stream().anyMatch(a ->
                "ROLE_SUPPORT_AUDITOR".equals(a.getAuthority()) || "ROLE_SUPPORT_QUALITY_AUDITOR".equals(a.getAuthority()));
        boolean isPrivileged = authentication.getAuthorities().stream().anyMatch(a ->
                "ROLE_SUPPORT_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        if (isAuditor && !isPrivileged) {
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot " + operation);
        }
    }

    private User requireActiveUser(Authentication authentication) {
        User user = TicketActorResolver.requireUser(authentication, userRepository);
        if (!user.isActive() || user.isDeleted()) {
            throw new AccessDeniedException("An active persisted user is required for chat operations");
        }
        if (authentication.getPrincipal() instanceof org.springframework.security.core.userdetails.UserDetails principal
                && principal.getUsername() != null && principal.getUsername().contains("@")
                && !principal.getUsername().equalsIgnoreCase(user.getEmail())) {
            throw new AccessDeniedException("Authenticated identity does not match the persisted chat user");
        }
        return user;
    }
}
