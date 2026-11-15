package com.hyrrapp.modules.support.notes.controller;

import com.hyrrapp.modules.support.notes.dto.CreateInternalNoteRequest;
import com.hyrrapp.modules.support.notes.dto.InternalNoteDto;
import com.hyrrapp.modules.support.notes.dto.InternalNotesSummaryDto;
import com.hyrrapp.modules.support.notes.service.SupportInternalNoteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/tickets/{ticketReference}/internal-notes")
public class SupportInternalNoteController {

    private final SupportInternalNoteService internalNoteService;

    public SupportInternalNoteController(SupportInternalNoteService internalNoteService) {
        this.internalNoteService = internalNoteService;
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canReadInternalNotes(#ticketReference)")
    public ResponseEntity<List<InternalNoteDto>> getInternalNotes(
            @PathVariable String ticketReference,
            @RequestParam(required = false) String companyId,
            Authentication authentication) {

        String callerEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "agent@hyrrapp.com";
        Long callerUserId = 101L;
        boolean isSupport = isSupportStaff(authentication);

        List<InternalNoteDto> notes = internalNoteService.getInternalNotes(
                ticketReference, callerUserId, callerEmail, isSupport, companyId);
        return ResponseEntity.ok(notes);
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurity.canReadInternalNotes(#ticketReference)")
    public ResponseEntity<InternalNotesSummaryDto> getInternalNotesSummary(
            @PathVariable String ticketReference,
            @RequestParam(required = false) String companyId,
            Authentication authentication) {

        String callerEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "agent@hyrrapp.com";
        Long callerUserId = 101L;
        boolean isSupport = isSupportStaff(authentication);

        InternalNotesSummaryDto summary = internalNoteService.getInternalNotesSummary(
                ticketReference, callerUserId, callerEmail, isSupport, companyId);
        return ResponseEntity.ok(summary);
    }

    @PostMapping
    @PreAuthorize("@supportSecurity.canCreateInternalNote(#ticketReference)")
    public ResponseEntity<InternalNoteDto> createInternalNote(
            @PathVariable String ticketReference,
            @Valid @RequestBody CreateInternalNoteRequest request,
            @RequestParam(required = false) String companyId,
            Authentication authentication) {

        String callerEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "agent@hyrrapp.com";
        String callerName = callerEmail.contains("@") ? callerEmail.substring(0, callerEmail.indexOf('@')) : callerEmail;
        Long callerUserId = 101L;
        String role = resolveRole(authentication);

        InternalNoteDto created = internalNoteService.createInternalNote(
                ticketReference, request, callerUserId, callerEmail, callerName, role, companyId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{noteId}")
    @PreAuthorize("@supportSecurity.canReadInternalNotes(#ticketReference)")
    public ResponseEntity<InternalNoteDto> getInternalNoteById(
            @PathVariable String ticketReference,
            @PathVariable Long noteId,
            @RequestParam(required = false) String companyId,
            Authentication authentication) {

        String callerEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "agent@hyrrapp.com";
        Long callerUserId = 101L;
        boolean isSupport = isSupportStaff(authentication);

        InternalNoteDto note = internalNoteService.getInternalNoteById(
                ticketReference, noteId, callerUserId, callerEmail, isSupport, companyId);
        return ResponseEntity.ok(note);
    }

    @PostMapping("/{noteId}/replies")
    @PreAuthorize("@supportSecurity.canCreateInternalNote(#ticketReference)")
    public ResponseEntity<InternalNoteDto> replyToInternalNote(
            @PathVariable String ticketReference,
            @PathVariable Long noteId,
            @Valid @RequestBody CreateInternalNoteRequest request,
            @RequestParam(required = false) String companyId,
            Authentication authentication) {

        String callerEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "agent@hyrrapp.com";
        String callerName = callerEmail.contains("@") ? callerEmail.substring(0, callerEmail.indexOf('@')) : callerEmail;
        Long callerUserId = 101L;
        String role = resolveRole(authentication);

        InternalNoteDto reply = internalNoteService.replyToInternalNote(
                ticketReference, noteId, request, callerUserId, callerEmail, callerName, role, companyId);
        return ResponseEntity.status(HttpStatus.CREATED).body(reply);
    }

    private boolean isSupportStaff(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null || auth.getAuthorities().isEmpty()) {
            return true;
        }
        return auth.getAuthorities().stream().anyMatch(a -> {
            String role = a.getAuthority();
            return role.startsWith("ROLE_SUPPORT_") || role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN");
        });
    }

    private String resolveRole(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) {
            return "ROLE_SUPPORT_AGENT";
        }
        for (GrantedAuthority ga : auth.getAuthorities()) {
            String role = ga.getAuthority();
            if (role.startsWith("ROLE_SUPPORT_") || role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN")) {
                return role;
            }
        }
        return "ROLE_SUPPORT_AGENT";
    }

    @ExceptionHandler(com.hyrrapp.common.exception.ResourceNotFoundException.class)
    public ResponseEntity<java.util.Map<String, String>> handleNotFound(com.hyrrapp.common.exception.ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(java.util.Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(com.hyrrapp.common.exception.BadRequestException.class)
    public ResponseEntity<java.util.Map<String, String>> handleBadRequest(com.hyrrapp.common.exception.BadRequestException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(java.util.Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<java.util.Map<String, String>> handleAccessDenied(org.springframework.security.access.AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(java.util.Map.of("message", ex.getMessage()));
    }
}

