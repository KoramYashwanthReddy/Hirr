package com.hyrrapp.modules.support.conversation.controller;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportConversationDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.email.service.SupportEmailChannelService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/support/tickets/{ticketReference}/conversation")
public class SupportConversationController {

    private final SupportConversationService conversationService;
    private final SupportEmailChannelService emailChannelService;

    @Autowired
    public SupportConversationController(
            SupportConversationService conversationService,
            @Autowired(required = false) @Lazy SupportEmailChannelService emailChannelService) {
        this.conversationService = conversationService;
        this.emailChannelService = emailChannelService;
    }

    public SupportConversationController(SupportConversationService conversationService) {
        this(conversationService, null);
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canAccessTicket(#ticketReference)")
    public ResponseEntity<SupportConversationDto> getConversation(
            @PathVariable String ticketReference,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportConversationDto conv = conversationService.getConversationByReference(
                ticketReference, callerUserId, callerEmail, isSupport, companyScope);
        return ResponseEntity.ok(conv);
    }

    @GetMapping("/messages")
    @PreAuthorize("@supportSecurity.canAccessTicket(#ticketReference)")
    public ResponseEntity<SupportMessagePageResponse> getMessages(
            @PathVariable String ticketReference,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportMessagePageResponse response = conversationService.getConversationMessages(
                ticketReference, page, size, callerUserId, callerEmail, isSupport, companyScope);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/messages")
    @PreAuthorize("@supportSecurity.canAccessTicket(#ticketReference)")
    public ResponseEntity<SupportMessageDto> postMessage(
            @PathVariable String ticketReference,
            @Valid @RequestBody CreateSupportMessageRequest request,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        if (authentication != null && authentication.getAuthorities() != null) {
            boolean isAuditor = authentication.getAuthorities().stream().anyMatch(a ->
                    "ROLE_SUPPORT_AUDITOR".equals(a.getAuthority()) || "ROLE_SUPPORT_QUALITY_AUDITOR".equals(a.getAuthority()));
            boolean isPrivileged = authentication.getAuthorities().stream().anyMatch(a ->
                    "ROLE_SUPPORT_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
            if (isAuditor && !isPrivileged) {
                throw new org.springframework.security.access.AccessDeniedException("Auditor zero-mutation guard: Auditors cannot post conversation messages");
            }
        }

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        String callerName = resolveName(authentication);
        String callerRole = resolveRole(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportMessageDto posted = conversationService.postMessage(
                ticketReference, request, callerUserId, callerEmail, callerName, callerRole, isSupport, companyScope);

        // Outbound email synchronization for staff replies (Module 42)
        if (isSupport && posted != null && "PUBLIC".equalsIgnoreCase(posted.getVisibility()) && emailChannelService != null) {
            try {
                emailChannelService.dispatchOutboundTicketReply(ticketReference, posted);
            } catch (Exception e) {
                // Non-blocking: conversation reply remains stored even if provider delivery fails
            }
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(posted);
    }

    @PatchMapping("/messages/{messageId}")
    @PreAuthorize("@supportSecurity.canAccessTicket(#ticketReference)")
    public ResponseEntity<SupportMessageDto> editMessage(
            @PathVariable String ticketReference,
            @PathVariable String messageId,
            @Valid @RequestBody CreateSupportMessageRequest request,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportMessageDto edited = conversationService.editMessage(
                ticketReference, messageId, request.getContent(), callerUserId, isSupport);
        return ResponseEntity.ok(edited);
    }

    private Long resolveUserId(Authentication authentication) {
        UserPrincipal principal = requirePrincipal(authentication);
        if (principal.getId() == null) {
            throw new AccessDeniedException("Authenticated user identity is incomplete");
        }
        return principal.getId();
    }

    private String resolveEmail(Authentication authentication) {
        UserPrincipal principal = requirePrincipal(authentication);
        if (principal.getEmail() == null || principal.getEmail().isBlank()) {
            throw new AccessDeniedException("Authenticated user identity is incomplete");
        }
        return principal.getEmail();
    }

    private UserPrincipal requirePrincipal(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            throw new AccessDeniedException("A valid authenticated user identity is required");
        }
        return principal;
    }

    private String resolveName(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
            String first = up.getFirstName() != null ? up.getFirstName() : "";
            String last = up.getLastName() != null ? up.getLastName() : "";
            String full = (first + " " + last).trim();
            if (!full.isEmpty()) return full;
        }
        String email = resolveEmail(authentication);
        return email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
    }

    private String resolveRole(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) {
            return "ROLE_USER";
        }
        for (GrantedAuthority ga : auth.getAuthorities()) {
            String role = ga.getAuthority();
            if (role.startsWith("ROLE_SUPPORT_") || role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN")) {
                return role;
            }
        }
        for (GrantedAuthority ga : auth.getAuthorities()) {
            return ga.getAuthority();
        }
        return "ROLE_USER";
    }

    private boolean isSupportStaff(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null || auth.getAuthorities().isEmpty()) {
            return false;
        }
        return auth.getAuthorities().stream().anyMatch(a -> {
            String role = a.getAuthority();
            return role.startsWith("ROLE_SUPPORT_") || role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN")
                    || role.endsWith("_SPECIALIST") || role.equals("ROLE_CUSTOMER_SUCCESS_MANAGER") || role.equals("ROLE_ESCALATION_MANAGER");
        });
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(BadRequestException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
    }
}

