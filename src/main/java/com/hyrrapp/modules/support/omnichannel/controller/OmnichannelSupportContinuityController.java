package com.hyrrapp.modules.support.omnichannel.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.omnichannel.dto.*;
import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelVerifiedIdentityEntity;
import com.hyrrapp.modules.support.omnichannel.service.OmnichannelSupportContinuityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/omnichannel")
@RequiredArgsConstructor
public class OmnichannelSupportContinuityController {

    private final OmnichannelSupportContinuityService omnichannelService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<OmnichannelCatalogDto>> getCatalog() {
        return ResponseEntity.ok(ApiResponse.success(
                "Omnichannel Support Communication architecture catalog retrieved successfully",
                omnichannelService.getCatalog()));
    }

    @GetMapping("/channels")
    public ResponseEntity<ApiResponse<List<OmnichannelChannelCapabilityDto>>> getChannelCapabilities() {
        return ResponseEntity.ok(ApiResponse.success(
                "Supported & unconfigured communication channel capabilities retrieved successfully",
                omnichannelService.getChannelCapabilities()));
    }

    @GetMapping("/conversations/{ticketReference}")
    @PreAuthorize("@supportSecurity.canAccessOmnichannelConversation(#ticketReference)")
    public ResponseEntity<ApiResponse<OmnichannelConversationViewDto>> getConversationContinuityView(
            @PathVariable String ticketReference,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        OmnichannelAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Unified omnichannel conversation continuity view retrieved successfully",
                omnichannelService.getConversationContinuityView(ticketReference, auth)));
    }

    @PostMapping("/conversations/{ticketReference}/messages")
    @PreAuthorize("@supportSecurity.canSendOmnichannelMessage(#ticketReference)")
    public ResponseEntity<ApiResponse<OmnichannelMessageDto>> sendOutboundMessage(
            @PathVariable String ticketReference,
            @Valid @RequestBody SendOmnichannelMessageRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        OmnichannelAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Omnichannel support message processed",
                omnichannelService.sendOutboundMessage(ticketReference, request, auth)));
    }

    @PostMapping("/conversations/{ticketReference}/handoff")
    @PreAuthorize("@supportSecurity.canInitiateChannelHandoff(#ticketReference)")
    public ResponseEntity<ApiResponse<OmnichannelHandoffDto>> initiateChannelHandoff(
            @PathVariable String ticketReference,
            @Valid @RequestBody InitiateChannelHandoffRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        OmnichannelAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Cross-channel conversation handoff completed safely",
                omnichannelService.initiateChannelHandoff(ticketReference, request, auth)));
    }

    @PostMapping("/webhooks/inbound")
    public ResponseEntity<ApiResponse<InboundOmnichannelWebhookResponseDto>> processInboundWebhook(
            @Valid @RequestBody InboundOmnichannelWebhookRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Inbound provider webhook processed",
                omnichannelService.processInboundWebhook(request)));
    }

    @PostMapping("/webhooks/delivery-status")
    public ResponseEntity<ApiResponse<OmnichannelMessageDto>> processDeliveryStatusCallback(
            @Valid @RequestBody OmnichannelDeliveryStatusCallbackRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Delivery status callback processed",
                omnichannelService.processDeliveryStatusCallback(request)));
    }

    @PostMapping("/messages/{messageId}/retry")
    @PreAuthorize("@supportSecurity.canManageOmnichannelDelivery()")
    public ResponseEntity<ApiResponse<OmnichannelMessageDto>> reconcileAndRetryDelivery(
            @PathVariable String messageId,
            @RequestParam(defaultValue = "true") boolean providerConfirmedNotReceived,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        OmnichannelAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Message delivery reconciliation and retry processed",
                omnichannelService.reconcileAndRetryDelivery(messageId, providerConfirmedNotReceived, auth)));
    }

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<OmnichannelPreferenceDto>> getCustomerPreferences(
            @RequestParam(required = false) Long targetUserId,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        OmnichannelAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Customer communication preferences retrieved",
                omnichannelService.getCustomerPreferences(targetUserId, auth)));
    }

    @PutMapping("/preferences")
    @PreAuthorize("@supportSecurity.canUpdateOmnichannelPreferences()")
    public ResponseEntity<ApiResponse<OmnichannelPreferenceDto>> updateCustomerPreferences(
            @Valid @RequestBody UpdateOmnichannelPreferenceRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        OmnichannelAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Customer communication preferences updated",
                omnichannelService.updateCustomerPreferences(request, auth)));
    }

    @PostMapping("/identities")
    @PreAuthorize("@supportSecurity.canUpdateOmnichannelPreferences()")
    public ResponseEntity<ApiResponse<OmnichannelVerifiedIdentityEntity>> registerVerifiedIdentity(
            @Valid @RequestBody RegisterVerifiedIdentityRequest request,
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        OmnichannelAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Verified channel identity registered",
                omnichannelService.registerVerifiedIdentity(request, auth)));
    }

    @GetMapping("/metrics")
    @PreAuthorize("@supportSecurity.canViewOmnichannelMetrics()")
    public ResponseEntity<ApiResponse<OmnichannelOperationalMetricsDto>> getOperationalMetrics(
            @RequestHeader(value = "X-Company-Scope", required = false) String companyScopeHeader,
            Authentication authentication) {
        OmnichannelAuthContext auth = buildAuthContext(companyScopeHeader, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Omnichannel operational reliability metrics retrieved",
                omnichannelService.getOperationalMetrics(auth)));
    }

    private OmnichannelAuthContext buildAuthContext(String companyScopeHeader, Authentication authentication) {
        String cleanScope = (companyScopeHeader != null && !companyScopeHeader.isBlank()) ? companyScopeHeader.trim() : null;
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return OmnichannelAuthContext.builder()
                    .userRole("ROLE_ANONYMOUS")
                    .companyId(cleanScope)
                    .authenticated(false)
                    .build();
        }

        Set<String> roles = authentication.getAuthorities() != null
                ? authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .map(r -> r.toUpperCase(Locale.ROOT))
                        .collect(Collectors.toSet())
                : Set.of();

        String primaryRole = roles.stream().findFirst().orElse("ROLE_CANDIDATE");
        boolean isAdmin = roles.contains("ROLE_SUPER_ADMIN") || roles.contains("ROLE_ADMIN");
        boolean isAuditor = (roles.contains("ROLE_SUPPORT_AUDITOR") || roles.contains("ROLE_SUPPORT_QUALITY_AUDITOR") || roles.contains("ROLE_AUDITOR"))
                && !isAdmin;
        boolean isSupportStaff = isAdmin || roles.stream().anyMatch(r ->
                r.equals("ROLE_SUPPORT_ADMIN") || r.equals("ROLE_SUPPORT_MANAGER")
                        || r.equals("ROLE_SUPPORT_TEAM_LEAD") || r.equals("ROLE_SUPPORT_SPECIALIST")
                        || r.equals("ROLE_SUPPORT_AGENT") || r.equals("ROLE_TECHNICAL_SPECIALIST")
                        || r.equals("ROLE_BILLING_SUPPORT_SPECIALIST") || r.equals("ROLE_TRUST_SAFETY_SPECIALIST"));

        Long userId = null;
        String email = authentication.getName();
        String name = authentication.getName();
        if (authentication.getPrincipal() instanceof UserPrincipal up) {
            userId = up.getId();
            email = up.getEmail();
            name = ((up.getFirstName() != null ? up.getFirstName() : "") + " "
                    + (up.getLastName() != null ? up.getLastName() : "")).trim();
            if (name.isEmpty()) {
                name = email;
            }
        }

        return OmnichannelAuthContext.builder()
                .userId(userId)
                .userEmail(email)
                .userName(name)
                .userRole(primaryRole)
                .companyId(cleanScope)
                .authenticated(true)
                .supportStaff(isSupportStaff)
                .admin(isAdmin)
                .auditor(isAuditor)
                .build();
    }
}

