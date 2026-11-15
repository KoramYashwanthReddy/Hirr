package com.hyrrapp.modules.support.email.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.email.dto.*;
import com.hyrrapp.modules.support.email.service.SupportEmailChannelService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support")
public class SupportEmailChannelController {

    private final SupportEmailChannelService emailChannelService;

    public SupportEmailChannelController(SupportEmailChannelService emailChannelService) {
        this.emailChannelService = emailChannelService;
    }

    /**
     * Inbound email webhook endpoint. Receives raw parsed email payloads from mail providers,
     * correlates to existing ticket conversations or provisions new support tickets.
     */
    @PostMapping("/email/inbound")
    public ResponseEntity<InboundEmailResultDto> ingestInboundEmail(
            @Valid @RequestBody InboundEmailRequest request) {

        InboundEmailResultDto result = emailChannelService.processInboundEmail(request);
        if ("CREATED_NEW_TICKET".equalsIgnoreCase(result.getStatus())) {
            return ResponseEntity.status(HttpStatus.CREATED).body(result);
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Outbound email delivery receipt webhook endpoint. Receives asynchronous provider status
     * updates (SENT, DELIVERED, FAILED, BOUNCED) with deduplication.
     */
    @PostMapping("/email/delivery-status")
    public ResponseEntity<EmailDeliveryRecordDto> processDeliveryStatus(
            @Valid @RequestBody EmailDeliveryStatusWebhookRequest request) {

        EmailDeliveryRecordDto updated = emailChannelService.updateDeliveryStatus(request);
        if (updated == null) {
            return ResponseEntity.accepted().build();
        }
        return ResponseEntity.ok(updated);
    }

    /**
     * Retrieve all outbound email delivery attempts and statuses for a given ticket reference.
     */
    @GetMapping("/tickets/{ticketReference}/email-deliveries")
    @PreAuthorize("@supportSecurity.canReadEmailDeliveries(#ticketReference)")
    public ResponseEntity<List<EmailDeliveryRecordDto>> getTicketEmailDeliveries(
            @PathVariable String ticketReference) {

        List<EmailDeliveryRecordDto> list = emailChannelService.getDeliveriesForTicket(ticketReference);
        return ResponseEntity.ok(list);
    }

    /**
     * Retry an eligible failed email delivery attempt. Strictly enforces role permissions:
     * Quality Auditors are blocked under zero-mutation invariants.
     */
    @PostMapping("/tickets/{ticketReference}/email-deliveries/{deliveryId}/retry")
    @PreAuthorize("@supportSecurity.canRetryEmailDelivery(#ticketReference)")
    public ResponseEntity<EmailDeliveryRecordDto> retryTicketEmailDelivery(
            @PathVariable String ticketReference,
            @PathVariable String deliveryId,
            Authentication authentication) {

        if (authentication != null && authentication.getAuthorities() != null) {
            boolean isAuditor = authentication.getAuthorities().stream().anyMatch(a ->
                    "ROLE_SUPPORT_AUDITOR".equals(a.getAuthority()) || "ROLE_SUPPORT_QUALITY_AUDITOR".equals(a.getAuthority()));
            boolean isPrivileged = authentication.getAuthorities().stream().anyMatch(a ->
                    "ROLE_SUPPORT_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
            if (isAuditor && !isPrivileged) {
                throw new AccessDeniedException("Auditor zero-mutation guard: Auditors cannot retry email deliveries");
            }
        }

        Long callerUserId = resolveUserId(authentication);
        String callerRole = resolveRole(authentication);

        EmailDeliveryRecordDto retried = emailChannelService.retryEmailDelivery(
                ticketReference, deliveryId, callerUserId, callerRole);
        return ResponseEntity.ok(retried);
    }

    /**
     * Inspect thread correlation state for a support ticket.
     */
    @GetMapping("/tickets/{ticketReference}/email-correlation")
    @PreAuthorize("@supportSecurity.canAccessTicket(#ticketReference)")
    public ResponseEntity<EmailThreadCorrelationDto> getThreadCorrelation(
            @PathVariable String ticketReference) {

        EmailThreadCorrelationDto correlation = emailChannelService.getThreadCorrelation(ticketReference);
        return ResponseEntity.ok(correlation);
    }

    private Long resolveUserId(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
            return up.getId();
        }
        return 101L;
    }

    private String resolveRole(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities() != null && !auth.getAuthorities().isEmpty()) {
            return auth.getAuthorities().iterator().next().getAuthority();
        }
        return "ROLE_SUPPORT_AGENT";
    }
}

