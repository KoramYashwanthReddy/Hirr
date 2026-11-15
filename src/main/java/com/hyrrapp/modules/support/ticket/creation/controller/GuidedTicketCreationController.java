package com.hyrrapp.modules.support.ticket.creation.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.classification.dto.CustomFieldDefinitionDto;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketFormConfigDto;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionRequest;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionResponse;
import com.hyrrapp.modules.support.ticket.creation.service.GuidedTicketCreationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/ticket-requests")
@RequiredArgsConstructor
public class GuidedTicketCreationController {

    private final GuidedTicketCreationService guidedTicketCreationService;
    private final UserRepository userRepository;
    private final SupportAuthorizationService supportAuthorizationService;

    @GetMapping("/configuration")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<GuidedTicketFormConfigDto> getConfiguration(Authentication authentication) {
        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        String displayName = user != null && user.getName() != null ? user.getName() : email.split("@")[0];
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication, userId);

        GuidedTicketFormConfigDto config = guidedTicketCreationService.getGuidedFormConfiguration(
                userId, email, displayName, isSupportAgent);
        return ResponseEntity.ok(config);
    }

    @GetMapping("/custom-fields")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<CustomFieldDefinitionDto>> getDynamicCustomFields(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long subcategoryId,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication, userId);

        List<CustomFieldDefinitionDto> fields = guidedTicketCreationService.getDynamicCustomFields(
                categoryId, subcategoryId, isSupportAgent);
        return ResponseEntity.ok(fields);
    }

    @PostMapping("/guided-submit")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<GuidedTicketSubmissionResponse> submitGuidedTicket(
            @Valid @RequestBody GuidedTicketSubmissionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        String displayName = user != null && user.getName() != null ? user.getName() : email.split("@")[0];
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication, userId);
        String clientIp = resolveClientIp(servletRequest);

        GuidedTicketSubmissionResponse response = guidedTicketCreationService.submitGuidedTicket(
                request, userId, email, displayName, isSupportAgent, clientIp, idempotencyKeyHeader);

        HttpStatus status = response.isIdempotentReplay() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
    }

    private String resolveEmail(Authentication authentication) {
        if (authentication == null) return "candidate@hirrapp.com";
        return authentication.getName();
    }

    private User resolveUser(String email) {
        if (email == null || userRepository == null) return null;
        try {
            return userRepository.findByEmail(email).orElse(null);
        } catch (Exception ex) {
            log.debug("Error looking up user by email {}: {}", email, ex.getMessage());
            return null;
        }
    }

    private boolean isSupportAgentOrAdmin(Authentication authentication, Long userId) {
        if (authentication != null && authentication.getAuthorities() != null) {
            for (GrantedAuthority auth : authentication.getAuthorities()) {
                String role = auth.getAuthority();
                if ("ROLE_ADMIN".equalsIgnoreCase(role) || "ROLE_SUPER_ADMIN".equalsIgnoreCase(role)
                        || "ROLE_SUPPORT_AGENT".equalsIgnoreCase(role) || "ROLE_SUPPORT_LEAD".equalsIgnoreCase(role)) {
                    return true;
                }
            }
        }
        if (supportAuthorizationService != null && userId != null) {
            return supportAuthorizationService.hasPermission(userId, "PERM-SUPPORT-WRITE")
                    || supportAuthorizationService.hasPermission(userId, "PERM-ADMIN-ACCESS");
        }
        return false;
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isBlank()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}

