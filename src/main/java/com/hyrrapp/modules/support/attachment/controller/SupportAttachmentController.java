package com.hyrrapp.modules.support.attachment.controller;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.attachment.dto.AttachmentSummaryDto;
import com.hyrrapp.modules.support.attachment.dto.SupportAttachmentDto;
import com.hyrrapp.modules.support.attachment.service.SupportAttachmentService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/support")
public class SupportAttachmentController {

    private final SupportAttachmentService attachmentService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator supportSecurity;

    public SupportAttachmentController(SupportAttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public SupportAttachmentController(SupportAttachmentService attachmentService,
                                       @org.springframework.beans.factory.annotation.Autowired(required = false) com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator supportSecurity) {
        this.attachmentService = attachmentService;
        this.supportSecurity = supportSecurity;
    }

    @PostMapping(value = "/tickets/{ticketReference}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@supportSecurity.canUploadAttachment(#ticketReference)")
    public ResponseEntity<SupportAttachmentDto> uploadAttachment(
            @PathVariable String ticketReference,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "messageId", required = false) String messageId,
            @RequestParam(value = "noteId", required = false) String noteId,
            @RequestParam(value = "visibility", required = false, defaultValue = "PUBLIC") String visibility,
            @RequestParam(value = "companyScope", required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        String callerName = resolveDisplayName(authentication);
        String callerRole = resolveRole(authentication);
        boolean isSupport = isSupportStaff(authentication);

        companyScope = resolveTrustedCompanyScope(authentication, isSupport);

        SupportAttachmentDto dto = attachmentService.uploadAttachment(
                ticketReference,
                file,
                messageId,
                noteId,
                visibility,
                callerUserId,
                callerEmail,
                callerName,
                callerRole,
                isSupport,
                companyScope
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @GetMapping("/tickets/{ticketReference}/attachments")
    @PreAuthorize("@supportSecurity.canReadAttachments(#ticketReference)")
    public ResponseEntity<List<SupportAttachmentDto>> getTicketAttachments(
            @PathVariable String ticketReference,
            @RequestParam(value = "messageId", required = false) String messageId,
            @RequestParam(value = "companyScope", required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        companyScope = resolveTrustedCompanyScope(authentication, isSupport);

        List<SupportAttachmentDto> list = attachmentService.getTicketAttachments(
                ticketReference,
                messageId,
                callerUserId,
                callerEmail,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(list);
    }

    @GetMapping("/tickets/{ticketReference}/attachments/summary")
    @PreAuthorize("@supportSecurity.canReadAttachments(#ticketReference)")
    public ResponseEntity<AttachmentSummaryDto> getTicketAttachmentSummary(
            @PathVariable String ticketReference,
            @RequestParam(value = "companyScope", required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        companyScope = resolveTrustedCompanyScope(authentication, isSupport);

        AttachmentSummaryDto summary = attachmentService.getTicketAttachmentSummary(
                ticketReference,
                callerUserId,
                callerEmail,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(summary);
    }

    @GetMapping("/attachments/{attachmentId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SupportAttachmentDto> getAttachmentMetadata(
            @PathVariable String attachmentId,
            @RequestParam(value = "companyScope", required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);
        companyScope = resolveTrustedCompanyScope(authentication, isSupport);

        SupportAttachmentDto metadata = attachmentService.getAttachmentMetadata(
                attachmentId,
                callerUserId,
                callerEmail,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(metadata);
    }

    @GetMapping("/attachments/{attachmentId}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> downloadAttachment(
            @PathVariable String attachmentId,
            @RequestParam(value = "companyScope", required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);
        companyScope = resolveTrustedCompanyScope(authentication, isSupport);

        SupportAttachmentDto metadata = attachmentService.getAttachmentMetadata(
                attachmentId,
                callerUserId,
                callerEmail,
                isSupport,
                companyScope
        );

        byte[] data = attachmentService.downloadAttachment(
                attachmentId,
                callerUserId,
                callerEmail,
                isSupport,
                companyScope
        );

        HttpHeaders headers = new HttpHeaders();
        try {
            headers.setContentType(MediaType.parseMediaType(metadata.getMediaType()));
        } catch (Exception e) {
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        }

        String safeFilename = metadata.getSanitizedFilename().replaceAll("[\\r\\n\"]", "");
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFilename + "\"");
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Cache-Control", "private, no-cache, no-store, must-revalidate");
        headers.set("Pragma", "no-cache");
        headers.setContentLength(data.length);

        return ResponseEntity.ok()
                .headers(headers)
                .body(new ByteArrayResource(data));
    }

    @DeleteMapping("/attachments/{attachmentId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SupportAttachmentDto> deleteAttachment(
            @PathVariable String attachmentId,
            @RequestParam(value = "companyScope", required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);
        companyScope = resolveTrustedCompanyScope(authentication, isSupport);

        SupportAttachmentDto result = attachmentService.deleteAttachment(
                attachmentId,
                callerUserId,
                callerEmail,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(result);
    }

    @PostMapping("/attachments/{attachmentId}/rescan")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN')")
    public ResponseEntity<SupportAttachmentDto> rescanAttachment(
            @PathVariable String attachmentId,
            @RequestParam(value = "companyScope", required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);
        companyScope = resolveTrustedCompanyScope(authentication, isSupport);

        SupportAttachmentDto result = attachmentService.rescanAttachment(
                attachmentId,
                callerUserId,
                callerEmail,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(result);
    }

    private Long resolveUserId(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof UserPrincipal up) {
            return up.getId();
        }
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails ud) {
            try {
                return Long.parseLong(ud.getUsername());
            } catch (NumberFormatException ignored) {}
        }
        if (auth.getName() != null) {
            try {
                return Long.parseLong(auth.getName());
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private String resolveTrustedCompanyScope(Authentication authentication, boolean isSupport) {
        if (!isSupport) return null;
        if (supportSecurity == null || authentication == null
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new AccessDeniedException("Support attachment access requires a resolved support identity and company scope");
        }
        String assignedScope = supportSecurity.resolveUserCompanyScope(principal.getId());
        if (assignedScope == null || assignedScope.isBlank()) {
            throw new AccessDeniedException("No support company scope is assigned to this user");
        }
        return assignedScope;
    }

    private String resolveEmail(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof UserPrincipal up) {
            return up.getEmail();
        }
        return auth.getName();
    }

    private String resolveDisplayName(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
            String first = up.getFirstName() != null ? up.getFirstName() : "";
            String last = up.getLastName() != null ? up.getLastName() : "";
            String full = (first + " " + last).trim();
            if (!full.isEmpty()) return full;
            if (up.getEmail() != null) return up.getEmail();
        }
        String email = resolveEmail(authentication);
        return (email != null && email.contains("@")) ? email.substring(0, email.indexOf('@')) : "User";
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
            return role.startsWith("ROLE_SUPPORT_") || role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN");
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

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", "File size exceeds permitted maximum limit of 10MB"));
    }
}
