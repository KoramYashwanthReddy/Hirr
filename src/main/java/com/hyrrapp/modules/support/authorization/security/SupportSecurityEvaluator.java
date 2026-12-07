package com.hyrrapp.modules.support.authorization.security;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.entity.SupportPermission;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Primary
@Component("supportSecurity")
public class SupportSecurityEvaluator {

    private final SupportAuthorizationService authorizationService;
    private final SupportTicketService ticketService;
    private final SupportIdentityService identityService;
    private final SupportTeamService teamService;

    @Autowired
    public SupportSecurityEvaluator(
            SupportAuthorizationService authorizationService,
            @Lazy @Autowired(required = false) SupportTicketService ticketService,
            @Lazy @Autowired(required = false) SupportIdentityService identityService,
            @Lazy @Autowired(required = false) SupportTeamService teamService) {
        this.authorizationService = authorizationService;
        this.ticketService = ticketService;
        this.identityService = identityService;
        this.teamService = teamService;
    }

    public SupportSecurityEvaluator(SupportAuthorizationService authorizationService) {
        this(authorizationService, null, null, null);
    }

    // =========================================================================
    // Core Permission Checks
    // =========================================================================

    public boolean hasPermission(String permissionId) {
        return hasPermission(permissionId, "GLOBAL", null);
    }

    public boolean hasPermission(SupportPermission permission) {
        return permission != null && hasPermission(permission.getPermissionId(), "GLOBAL", null);
    }

    public boolean hasPermission(String permissionId, String scopeId) {
        return hasPermission(permissionId, "COMPANY", scopeId);
    }

    public boolean hasPermission(SupportPermission permission, String scopeId) {
        return permission != null && hasPermission(permission.getPermissionId(), "COMPANY", scopeId);
    }

    public boolean hasPermission(SupportPermission permission, String scopeType, String scopeId) {
        return permission != null && hasPermission(permission.getPermissionId(), scopeType, scopeId);
    }

    public boolean hasPermission(String permissionId, String scopeType, String scopeId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) {
            log.debug("Support authorization denied: No authenticated principal");
            return false;
        }

        // Platform administrators inherit full support permissions
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return true;
        }

        // Invariant: Auditor has ZERO mutation privileges
        Optional<SupportPermission> permOpt = SupportPermission.fromPermissionId(permissionId);
        if (permOpt.isPresent() && permOpt.get().isMutation() && isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: User {} attempted mutation permission {}", principal.getId(), permissionId);
            return false;
        }

        return authorizationService.hasPermission(principal.getId(), permissionId, scopeType, scopeId);
    }

    // =========================================================================
    // Scope Resolution
    // =========================================================================

    public String resolveUserCompanyScope(Long userId) {
        if (userId == null) return null;
        UserPrincipal principal = getCurrentPrincipal();
        if (principal != null && hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return "GLOBAL";
        }
        if (identityService != null) {
            try {
                List<SupportRoleAssignmentDto> assignments = identityService.getAssignments("ACTIVE", null, null);
                for (SupportRoleAssignmentDto a : assignments) {
                    if (Objects.equals(a.getUserId(), userId)) {
                        if ("GLOBAL".equalsIgnoreCase(a.getScopeType())) {
                            return "GLOBAL";
                        }
                        if ("COMPANY".equalsIgnoreCase(a.getScopeType())) {
                            return a.getScopeId();
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to resolve user company scope from identity service: {}", e.getMessage());
            }
        }
        return null;
    }

    // =========================================================================
    // Resource-Level Ticket Authorization (Anti-IDOR & Tenant Isolation)
    // =========================================================================

    public boolean canAccessTicket(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return true;
        }

        Optional<TicketDto> ticketOpt = findTicketForAuthorization(ticketReference);
        if (ticketOpt.isEmpty()) {
            return false;
        }

        TicketDto ticket = ticketOpt.get();

        // 1. Is caller the ticket requester? Requesters own their tickets.
        if (principal.getId().equals(ticket.getRequesterUserId())) {
            return true;
        }

        // 2. Is caller support staff? Must possess ticket read permission.
        if (!hasPermission("support.ticket.read")) {
            return false;
        }

        // 3. Tenant Boundary Isolation
        if (ticket.getCompanyId() != null && !ticket.getCompanyId().isBlank()) {
            String userScope = resolveUserCompanyScope(principal.getId());
            if ("GLOBAL".equalsIgnoreCase(userScope)) {
                return true;
            }
            if (userScope != null && userScope.equalsIgnoreCase(ticket.getCompanyId())) {
                return true;
            }
            // Cross-tenant access denied
            log.warn("Cross-tenant ticket read blocked: User {} (scope: {}) attempted access to ticket {} (company: {})",
                    principal.getId(), userScope, ticketReference, ticket.getCompanyId());
            return false;
        }

        // Personal ticket (no company) accessible to support personnel with ticket read permission
        return true;
    }

    public boolean canModifyTicket(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor cannot mutate tickets
        if (isAuditorOnly(principal)) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return true;
        }

        Optional<TicketDto> ticketOpt = findTicketForAuthorization(ticketReference);
        if (ticketOpt.isEmpty()) return false;

        TicketDto ticket = ticketOpt.get();
        if (principal.getId().equals(ticket.getRequesterUserId())) {
            return true; // Requesters can update their own ticket (e.g., add clarification)
        }

        if (!hasPermission("support.ticket.update")) {
            return false;
        }

        return checkCompanyScopeMatch(principal.getId(), ticket.getCompanyId());
    }

    public boolean canCloseTicket(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return true;
        }

        Optional<TicketDto> ticketOpt = findTicketForAuthorization(ticketReference);
        if (ticketOpt.isEmpty()) return false;

        TicketDto ticket = ticketOpt.get();
        if (principal.getId().equals(ticket.getRequesterUserId())) {
            return true; // Requesters can resolve/close their own tickets
        }

        // SUPPORT_AGENT cannot close tickets directly (only SPECIALIST, MANAGER, ADMIN)
        if (!hasPermission("support.ticket.close")) {
            return false;
        }

        return checkCompanyScopeMatch(principal.getId(), ticket.getCompanyId());
    }

    public boolean canAssignTicket(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return true;
        }

        // Requires support.ticket.assign (Manager/Admin) or support.ticket.self_assign (Agent/Specialist)
        if (!hasPermission("support.ticket.assign") && !hasPermission("support.ticket.self_assign")) {
            return false;
        }

        Optional<TicketDto> ticketOpt = findTicketForAuthorization(ticketReference);
        if (ticketOpt.isPresent()) {
            return checkCompanyScopeMatch(principal.getId(), ticketOpt.get().getCompanyId());
        }
        return false;
    }

    // =========================================================================
    // Child-Resource Protection (Internal Notes, Attachments)
    // =========================================================================

    public boolean canReadInternalNotes(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return true;
        }

        // Requesters / Customers CANNOT read internal notes under any circumstance
        if (!isAnySupportRole(principal)) {
            log.warn("Customer attempted to read internal notes on ticket {}: User {}", ticketReference, principal.getId());
            return false;
        }

        // Requires support.internal_note.read (Agents, Specialists, Managers, Admins, Auditors)
        if (!hasPermission("support.internal_note.read")) {
            return false;
        }

        Optional<TicketDto> ticketOpt = findTicketForAuthorization(ticketReference);
        if (ticketOpt.isPresent()) {
            return checkCompanyScopeMatch(principal.getId(), ticketOpt.get().getCompanyId());
        }

        return false;
    }

    public boolean canCreateInternalNote(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor has zero mutation privileges
        if (isAuditorOnly(principal)) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return true;
        }

        // Customers cannot create internal notes
        if (!isAnySupportRole(principal)) {
            return false;
        }

        // Requires support.internal_note.create
        if (!hasPermission("support.internal_note.create")) {
            return false;
        }

        Optional<TicketDto> ticketOpt = findTicketForAuthorization(ticketReference);
        if (ticketOpt.isPresent()) {
            return checkCompanyScopeMatch(principal.getId(), ticketOpt.get().getCompanyId());
        }

        return false;
    }

    public boolean canReadAttachments(String ticketReference) {
        return canAccessTicket(ticketReference);
    }

    public boolean canReadEmailDeliveries(String ticketReference) {
        return canAccessTicket(ticketReference);
    }

    public boolean canRetryEmailDelivery(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted to retry email delivery on {}", ticketReference);
            return false;
        }
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT")) {
            return canAccessTicket(ticketReference);
        }
        return (hasPermission("support.ticket.update") || hasPermission("support.ticket.create")) && canAccessTicket(ticketReference);
    }

    public boolean canAccessChatSession(String sessionId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return true; // Detailed ownership verified in SupportChatService
    }

    public boolean canAcceptChatSession(String sessionId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted to accept chat session {}", sessionId);
            return false;
        }
        return isAnySupportRole(principal);
    }



    public boolean canConvertChatToTicket(String sessionId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted to convert chat session {}", sessionId);
            return false;
        }
        return true;
    }

    public boolean canViewIdentityResolution(Long customerId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Customer viewing their own identity resolution
        if (customerId != null && principal.getId().equals(customerId)) {
            return true;
        }

        // Support staff or auditor can view if they have support role
        return isAnySupportRole(principal);
    }



    public boolean canManageIdentityLinks(Long customerId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted to manage identity links for customer {}", customerId);
            return false;
        }

        // Customer managing their own identity links
        if (customerId != null && principal.getId().equals(customerId)) {
            return true;
        }

        // Support staff
        return isAnySupportRole(principal);
    }



    public boolean canViewDeliveryTracking() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canManageDeliveryRecovery() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted delivery recovery action");
            return false;
        }

        return isAnySupportRole(principal);
    }



    public boolean canViewSlaPolicies() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_ADMIN") || isAnySupportRole(principal);
    }



    public boolean canManageSlaPolicies() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted SLA policy mutation");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canViewBusinessHours() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canManageBusinessHours() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted business hours mutation");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canManageSlaClocks() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted SLA clock mutation");
            return false;
        }

        return isAnySupportRole(principal);
    }



    public boolean canViewSlaDeadlines() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canRecalculateSlaDeadlines() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted SLA deadline recalculation");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canViewSlaBreaches() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canEvaluateSlaBreaches() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted SLA breach evaluation");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canViewEscalationPolicies() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canManageEscalationPolicies() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted escalation policy mutation");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canViewEscalations() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canTriggerEscalation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted escalation trigger");
            return false;
        }

        return isAnySupportRole(principal);
    }



    public boolean canAcknowledgeEscalation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted escalation acknowledgement");
            return false;
        }

        return isAnySupportRole(principal);
    }



    public boolean canAdvanceEscalation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted escalation advancement");
            return false;
        }

        return isAnySupportRole(principal);
    }



    public boolean canCancelEscalation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted escalation cancellation");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canViewSlaCompliance() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canExportSlaCompliance() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted SLA compliance export");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canViewBreachInvestigations() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canManageBreachInvestigations() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted breach investigation mutation");
            return false;
        }

        return isAnySupportRole(principal);
    }



    public boolean canReviewBreachInvestigations() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted breach investigation review");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canViewCorrectiveActions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canManageCorrectiveActions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted corrective action mutation");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD", "ROLE_ESCALATION_MANAGER");
    }

    public boolean canManageCorrectiveActions() {
        return canManageCorrectiveActions(getCurrentPrincipal());
    }

    public boolean canVerifyCorrectiveAction(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted corrective action verification");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD", "ROLE_ESCALATION_MANAGER");
    }

    public boolean canVerifyCorrectiveAction() {
        return canVerifyCorrectiveAction(getCurrentPrincipal());
    }

    public boolean canVerifyCorrectiveActions() {
        return canVerifyCorrectiveAction();
    }

    // =========================================================================
    // Module 51: Support Administration & Centralized Configuration Governance
    // =========================================================================

    public boolean canViewSupportAdmin() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canManageSupportAdmin() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted support administration mutation");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canValidateSupportConfig() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted configuration validation test");
            return false;
        }

        return isAnySupportRole(principal);
    }



    public boolean canExecuteSupportAdminOperation(String domainCode) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted admin operation on {}", domainCode);
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canUploadAttachment(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN")) {
            return true;
        }

        Optional<TicketDto> ticketOpt = findTicketForAuthorization(ticketReference);
        if (ticketOpt.isEmpty()) return false;

        TicketDto ticket = ticketOpt.get();
        if (principal.getId().equals(ticket.getRequesterUserId())) {
            return true; // Requester can upload attachment
        }

        if (!hasPermission("support.attachment.upload")) {
            return false;
        }

        return checkCompanyScopeMatch(principal.getId(), ticket.getCompanyId());
    }

    // =========================================================================
    // Domain Operation Boundaries
    // =========================================================================

    public boolean canReadDepartments() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return isAnySupportRole(principal) || hasPermission("support.department.read") || hasPermission("support.team.read");
    }

    public boolean canManageDepartments() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null || isAuditorOnly(principal)) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER")) {
            return true;
        }
        return hasPermission("support.department.manage") || hasPermission("support.team.manage");
    }

    public boolean canViewManagerDashboard() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_ESCALATION_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.manager.read") || hasPermission("support.ticket.read");
    }

    public boolean canManageManagerWorkspace() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted manager workspace configuration change");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER")) {
            return true;
        }
        return hasPermission("support.manager.manage");
    }

    public boolean canViewCapacityAndRouting() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_ESCALATION_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.capacity.read") || hasPermission("support.routing.read") || isAnySupportRole(principal);
    }

    public boolean canManageCapacityAndRouting() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor zero-mutation guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor zero-mutation guard: Auditor attempted capacity or routing policy mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER")) {
            return true;
        }
        return hasPermission("support.capacity.manage") || hasPermission("support.routing.manage");
    }

    public boolean canViewWorkflowConfiguration() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_ESCALATION_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.workflow.read") || hasPermission("support.config.read") || isAnySupportRole(principal);
    }

    public boolean canManageWorkflowConfiguration() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Quality Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted workflow configuration mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER")) {
            return true;
        }
        return hasPermission("support.workflow.manage") || hasPermission("support.config.manage");
    }

    public boolean canReadKnowledgeArticles() {
        // All authenticated users, agents, managers, and auditors can read knowledge articles (visibility scoping applies)
        return true;
    }

    public boolean canManageKnowledgeArticles() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted knowledge article mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AGENT",
                "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST")) {
            return true;
        }
        return hasPermission("support.knowledge.manage");
    }

    public boolean canPublishKnowledgeArticles() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted knowledge article publication");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER")) {
            return true;
        }
        return hasPermission("support.knowledge.publish");
    }

    public boolean canManageKnowledgeCategories() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted knowledge category mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER")) {
            return true;
        }
        return hasPermission("support.knowledge.categories.manage");
    }

    public boolean canReviewKnowledgeApprovals() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted publishing approval decision");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER")) {
            return true;
        }
        return hasPermission("support.knowledge.approvals.review");
    }

    public boolean canManageContextMappings() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted context mapping mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER")) {
            return true;
        }
        return hasPermission("support.knowledge.context.manage");
    }

    public boolean canManageTroubleshootingFlows() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted troubleshooting flow mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER")) {
            return true;
        }
        return hasPermission("support.selfservice.flows.manage");
    }

    public boolean canViewKnowledgeQuality() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER", "ROLE_SUPPORT_QUALITY_AUDITOR", "ROLE_SUPPORT_AGENT",
                "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_SUPPORT_LEAD")) {
            return true;
        }
        return hasPermission("support.knowledge.quality.view");
    }

    public boolean canManageKnowledgeQualityAudits() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.knowledge.quality.audit");
    }

    public boolean canModerateFeedback() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted feedback moderation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER")) {
            return true;
        }
        return hasPermission("support.knowledge.feedback.moderate");
    }

    public boolean canManageContentGapsAndActions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted content gap/action mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_BASE_MANAGER")) {
            return true;
        }
        return hasPermission("support.knowledge.actions.manage");
    }

    public boolean canReadTeams() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD")) {
            return true;
        }
        return hasPermission("support.identity.read") || hasPermission("support.queue.read") || hasPermission("support.team.read");
    }

    public boolean canManageTeams() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null || isAuditorOnly(principal)) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN")) {
            return true;
        }
        return hasPermission("support.identity.manage") || hasPermission("support.team.manage");
    }

    public boolean canReadAudits() {
        return hasPermission("support.audit.read");
    }

    public boolean canReadIdentity() {
        return hasPermission("support.identity.read");
    }

    public boolean canManageIdentity() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal != null && isAuditorOnly(principal)) return false;
        return hasPermission("support.identity.manage");
    }

    public boolean canReadAuthorization() {
        return hasPermission("support.authorization.read");
    }

    public boolean canManageAuthorization() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal != null && isAuditorOnly(principal)) return false;
        return hasPermission("support.authorization.manage");
    }

    public boolean canManageQueues() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal != null && isAuditorOnly(principal)) return false;
        return hasPermission("support.queue.manage");
    }

    public boolean canManageRoutingRules() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal != null && isAuditorOnly(principal)) return false;
        return hasPermission("support.routing_rule.manage");
    }

    // =========================================================================
    // Module 61: Technical Support Workspace & Diagnostic Case Management
    // =========================================================================

    public boolean canViewTechnicalSupportWorkspace() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.technical.workspace.view") || hasPermission("support.ticket.read");
    }

    public boolean canManageDiagnosticCases() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted diagnostic case mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.technical.case.manage");
    }

    public boolean canResolveDiagnosticCase() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted diagnostic case resolution");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.technical.case.resolve");
    }

    public boolean canReopenDiagnosticCase() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted diagnostic case reopening");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.technical.case.reopen");
    }

    // =========================================================================
    // Module 62: Application Errors, API Failures & Authentication Troubleshooting
    // =========================================================================

    public boolean canViewDiagnosticTroubleshooting() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.troubleshooting.view") || hasPermission("support.technical.workspace.view");
    }

    public boolean canManageDiagnosticTroubleshooting() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted diagnostic troubleshooting mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.troubleshooting.manage");
    }

    public boolean canRecordTroubleshootingOutcome() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted recording troubleshooting outcome");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.troubleshooting.outcome");
    }

    // =========================================================================
    // Module 63: Diagnostic Evidence, Bug Reproduction & Engineering Handoffs
    // =========================================================================

    public boolean canViewDiagnosticEvidence() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.evidence.view") || hasPermission("support.technical.workspace.view");
    }

    public boolean canManageDiagnosticEvidence() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted diagnostic evidence mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.evidence.manage");
    }

    public boolean canViewReproductionReports() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.reproduction.view") || hasPermission("support.technical.workspace.view");
    }

    public boolean canManageReproductionReports() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted bug reproduction report mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.reproduction.manage");
    }

    public boolean canViewEngineeringHandoffs() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.handoff.view") || hasPermission("support.technical.workspace.view");
    }

    public boolean canManageEngineeringHandoffs() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted engineering handoff mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.handoff.manage");
    }

    public boolean canAcceptOrRespondEngineeringHandoff() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted engineering handoff response");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_ENGINEER", "ROLE_DEVELOPER")) {
            return true;
        }
        return hasPermission("support.handoff.respond");
    }

    // =========================================================================
    // Module 64: Problem Management, Root Cause Analysis & Recurring Issue Detection
    // =========================================================================

    public boolean canViewProblems() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.problem.view") || hasPermission("support.technical.workspace.view");
    }

    public boolean canManageProblems() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted problem mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.problem.manage");
    }

    public boolean canReviewProblemDetections() {
        return canViewProblems();
    }

    public boolean canManageProblemDetections() {
        return canManageProblems();
    }

    public boolean canManageRootCauseAnalysis() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted RCA mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.rca.manage") || hasPermission("support.problem.manage");
    }

    public boolean canConfirmRootCause() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted root cause confirmation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.rca.confirm") || hasPermission("support.problem.manage");
    }

    public boolean canManageWorkarounds() {
        return canManageProblems();
    }

    public boolean canApproveWorkaround() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted workaround approval");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.workaround.approve") || hasPermission("support.problem.manage");
    }

    // =========================================================================
    // Module 65: Technical Resolution Verification & Regression Permissions
    // =========================================================================

    public boolean canViewResolutions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasPermission("support.resolution.view") || hasPermission("support.case.view");
    }

    public boolean canManageResolutions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted resolution mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER", "ROLE_SPECIALIST_TIER3")) {
            return true;
        }
        return hasPermission("support.resolution.manage");
    }

    public boolean canCreateVerificationPlans() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted verification plan mutation");
            return false;
        }
        return canManageResolutions();
    }

    public boolean canExecuteVerificationCriteria() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted verification execution");
            return false;
        }
        return isAnySupportRole(principal) || hasPermission("support.verification.execute") || canManageResolutions();
    }

    public boolean canSubmitRegressionEvidence() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted regression evidence submission");
            return false;
        }
        return isAnySupportRole(principal) || hasPermission("support.evidence.submit") || canManageResolutions();
    }

    public boolean canReviewRegressionEvidence() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted regression evidence review");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.evidence.review");
    }

    public boolean canApproveResolution() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted resolution approval");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.resolution.approve");
    }

    public boolean canReopenResolution() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard: Auditors are strictly read-only
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted resolution reopening");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_TECHNICAL_SUPPORT_ENGINEER")) {
            return true;
        }
        return hasPermission("support.resolution.reopen") || canManageResolutions();
    }

    // =========================================================================
    // Module 66: Billing Support & Subscription Case Management Permissions
    // =========================================================================

    public boolean canViewBillingCases() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasPermission("support.billing.view") || hasPermission("support.case.view");
    }

    public boolean canManageBillingCases() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted billing case mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.billing.manage");
    }

    public boolean canInvestigateBilling() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted billing investigation mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.billing.investigate");
    }

    public boolean canManageRefundInquiries() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted refund inquiry mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_FINANCE_ADMIN")) {
            return true;
        }
        return hasPermission("support.billing.refund.inquiry");
    }

    public boolean canEscalateBillingCase() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted billing case escalation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.billing.escalate");
    }

    public boolean canResolveBillingCase() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted billing case resolution");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST")) {
            return true;
        }
        return hasPermission("support.billing.resolve");
    }

    // =========================================================================
    // Module 67: Payment Failures, Invoices, Receipts & Transaction Investigation
    // =========================================================================

    public boolean canViewTransactions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.transaction.read") || isAnySupportRole(principal);
    }

    public boolean canInvestigateTransactions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted transaction investigation mutation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.transaction.investigate");
    }

    public boolean canVerifyTransactions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted transaction status verification");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.transaction.verify");
    }

    public boolean canManageReceipts() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted receipt issuance/management");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.receipt.manage");
    }

    public boolean canResolveTransactionInvestigation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted transaction investigation resolution");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST")) {
            return true;
        }
        return hasPermission("support.transaction.resolve");
    }

    // =========================================================================
    // Module 68: Refund Requests, Disputes & Authorized Financial Approval Workflows
    // =========================================================================

    public boolean canViewRefunds() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return hasPermission("support.refund.read") || isAnySupportRole(principal);
    }

    public boolean canRequestRefund() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted refund request creation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.refund.create");
    }

    public boolean canApproveRefund() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted refund approval");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST")) {
            return true;
        }
        return hasPermission("support.refund.approve");
    }

    public boolean canApproveHighValueRefund() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted high-value refund approval");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER")) {
            return true;
        }
        return hasPermission("support.refund.approve.high_value");
    }

    public boolean canExecuteRefund() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted refund financial execution");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST")) {
            return true;
        }
        return hasPermission("support.refund.execute");
    }

    public boolean canManageDisputes() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted payment dispute management");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.dispute.manage");
    }

    public boolean canConfigureApprovalPolicies() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted refund approval policy configuration");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER")) {
            return true;
        }
        return hasPermission("support.refund.policy.configure");
    }

    // =========================================================================
    // Module 69: Subscription Entitlements, Plan Changes & Billing Reconciliation
    // =========================================================================

    public boolean canViewSubscriptions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR", "ROLE_FINANCE_ADMIN")) {
            return true;
        }
        return hasPermission("support.subscription.read") || isAnySupportRole(principal);
    }

    public boolean canInspectEntitlements() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR", "ROLE_FINANCE_ADMIN")) {
            return true;
        }
        return hasPermission("support.entitlement.read") || isAnySupportRole(principal);
    }

    public boolean canRequestPlanChange() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted plan change request");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT")) {
            return true;
        }
        return hasPermission("support.subscription.planchange.request");
    }

    public boolean canApprovePlanChange() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted plan change approval");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER", "ROLE_FINANCE_ADMIN")) {
            return true;
        }
        return hasPermission("support.subscription.planchange.approve");
    }

    public boolean canExecutePlanChange() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted plan change execution");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_FINANCE_ADMIN")) {
            return true;
        }
        return hasPermission("support.subscription.planchange.execute");
    }

    public boolean canExecuteReconciliation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted subscription reconciliation execution");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_LEAD")) {
            return true;
        }
        return hasPermission("support.subscription.reconcile");
    }

    public boolean canRemediateSubscription() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted subscription discrepancy remediation");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST")) {
            return true;
        }
        return hasPermission("support.subscription.remediate");
    }

    // =========================================================================
    // Module 70: Billing Audit Trails, Reporting & Resolution Verification
    // =========================================================================

    public boolean canViewBillingAudit() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_LEAD",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return isAnySupportRole(principal) || hasPermission("support.billing.view");
    }

    public boolean canViewBillingReports() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_LEAD",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        return isAnySupportRole(principal) || hasPermission("support.billing.report.view");
    }

    public boolean canExportBillingReports() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted billing report export");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_LEAD")) {
            return true;
        }
        return hasPermission("support.billing.report.export");
    }

    public boolean canSubmitCaseResolution() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted resolution submission");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_LEAD")) {
            return true;
        }
        return hasPermission("support.billing.verify") || hasPermission("support.billing.resolve");
    }

    public boolean canVerifyCaseResolution() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted resolution verification");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST")) {
            return true;
        }
        return hasPermission("support.billing.verify");
    }

    public boolean canRequestCaseReverification() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted resolution reverification request");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_LEAD")) {
            return true;
        }
        return hasPermission("support.billing.verify");
    }

    public boolean canReopenBillingCase() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted case reopening");
            return false;
        }

        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_BILLING_SUPPORT_SPECIALIST")) {
            return true;
        }
        return hasPermission("support.billing.reopen") || hasPermission("support.billing.resolve");
    }

    // =========================================================================
    // Module 71: Trust and Safety Service & Restricted Investigation Management
    // =========================================================================

    public boolean canViewTrustSafetyDashboard() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Block general agents, company owners, recruiters, and candidates
        if (isRestrictedFromTrustSafety(principal)) {
            log.warn("Unauthorized attempt to access Trust & Safety Dashboard by userId={}", principal.getId());
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR") ||
                hasPermission("support.trust_safety.view");
    }

    public boolean canViewTrustSafetyInvestigation(Long investigationId, String confidentialityLevel, String assignedInvestigatorId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isRestrictedFromTrustSafety(principal)) {
            log.warn("Blocked unauthorized role from viewing Trust & Safety investigation id={}", investigationId);
            return false;
        }

        // Auditors have read-only access
        if (isAuditorOnly(principal)) {
            return true;
        }

        // Managers and Admins can view all
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER")) {
            return true;
        }

        // Trust & Safety Specialists
        if (hasGlobalRole(principal, "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST") ||
                hasPermission("support.trust_safety.view")) {
            // If highly restricted, must be assigned investigator or lead
            if ("HIGHLY_RESTRICTED".equalsIgnoreCase(confidentialityLevel)) {
                String principalIdStr = String.valueOf(principal.getId());
                return principalIdStr.equals(assignedInvestigatorId) || hasPermission("support.trust_safety.restricted.view");
            }
            return true;
        }

        return false;
    }

    public boolean canCreateTrustSafetyInvestigation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety investigation creation");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.trust_safety.create");
    }

    public boolean canAssignTrustSafetyInvestigation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety investigator assignment");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.trust_safety.assign");
    }

    public boolean canAddTrustSafetyNote() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted adding Trust & Safety note");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.trust_safety.note");
    }

    public boolean canTransitionTrustSafetyStatus() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety status transition");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.trust_safety.transition");
    }

    public boolean canEscalateTrustSafetyInvestigation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety escalation");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.trust_safety.escalate");
    }

    public boolean canCloseTrustSafetyInvestigation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety case closure");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.trust_safety.close");
    }

    public boolean canReopenTrustSafetyInvestigation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted Trust & Safety case reopening");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.trust_safety.reopen");
    }

    public boolean canOverrideTrustSafetyConflict() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted conflict-of-interest override");
            return false;
        }

        // Only Manager or Admin tier can override conflicts
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.trust_safety.override");
    }

    // =========================================================================
    // Module 72: Fraudulent Jobs, Suspicious Companies & Scam Investigations
    // =========================================================================

    public boolean canViewRecruitmentDashboard() {
        return canViewTrustSafetyDashboard();
    }

    public boolean canViewRecruitmentInvestigation(Long investigationId, String confidentialityLevel) {
        return canViewTrustSafetyInvestigation(investigationId, confidentialityLevel, null);
    }

    public boolean canCreateRecruitmentInvestigation() {
        return canCreateTrustSafetyInvestigation();
    }

    public boolean canManageAllegations() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted allegation mutation");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.recruitment_integrity.manage");
    }

    public boolean canReviewRiskIndicators() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted risk indicator review");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.recruitment_integrity.indicator.review");
    }

    public boolean canCreateProtectiveRecommendation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted recommendation creation");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.recruitment_integrity.recommend");
    }

    public boolean canReviewProtectiveRecommendation(String requesterId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted recommendation review");
            return false;
        }

        // Separation of duties: requester cannot approve their own recommendation
        if (requesterId != null && principal.getId() != null && requesterId.equalsIgnoreCase(String.valueOf(principal.getId()))) {
            log.warn("Separation of Duties violation: requester {} attempted self-approval of recommendation", requesterId);
            return false;
        }

        // Must be manager, admin, or support lead tier
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.recruitment_integrity.recommend.approve");
    }

    public boolean canExecuteProtectiveAction() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted protective action execution");
            return false;
        }

        // Consequential action execution requires Manager or Admin authority
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.recruitment_integrity.execute");
    }

    public boolean canRecordRecruitmentFinding() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted recruitment finding recording");
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) {
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN") ||
                hasPermission("support.recruitment_integrity.finding");
    }

    // =========================================================================
    // Module 73: Harassment, Abuse, Impersonation & Misconduct Reporting
    // =========================================================================

    public boolean canSubmitMisconductReport() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted misconduct report submission");
            return false;
        }
        return true; // Any authenticated user in good standing can submit an allegation
    }

    public boolean canViewOwnMisconductReports() {
        UserPrincipal principal = getCurrentPrincipal();
        return principal != null;
    }

    public boolean canViewMisconductReport(Long reportId, Long reporterUserId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Reporter can view their own report
        if (reporterUserId != null && principal.getId() != null && reporterUserId.equals(principal.getId())) {
            return true;
        }

        // Trust & Safety staff, managers, admins, and auditors can view
        return !isRestrictedFromTrustSafety(principal);
    }

    public boolean canRespondToAdditionalReportInfo(Long reporterUserId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted additional report info response");
            return false;
        }
        // Only the original reporter can respond to information requests
        return reporterUserId != null && principal.getId() != null && reporterUserId.equals(principal.getId());
    }

    public boolean canViewReportInternalNotes() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        // Internal notes strictly restricted to Trust & Safety personnel and auditors (zero candidate/employer leakage)
        return !isRestrictedFromTrustSafety(principal);
    }

    public boolean canTriageMisconductReport() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted misconduct report triage");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canAssignMisconductReport() {
        return canTriageMisconductReport();
    }

    public boolean canEscalateMisconductReport() {
        return canTriageMisconductReport();
    }

    public boolean canLinkMisconductReport() {
        return canTriageMisconductReport();
    }

    public boolean canCloseMisconductReport() {
        return canTriageMisconductReport();
    }

    public boolean canRequestAdditionalReportInfo() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted additional report info request");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canAddReportInternalNote() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted report note addition");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canCreateMisconductRecommendation() {
        return canCreateProtectiveRecommendation();
    }

    public boolean canReviewMisconductRecommendation(String requesterId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted misconduct recommendation review");
            return false;
        }

        // Separation of duties: requester cannot approve their own recommendation
        if (requesterId != null && principal.getId() != null && requesterId.equalsIgnoreCase(String.valueOf(principal.getId()))) {
            log.warn("Separation of Duties violation: requester {} attempted self-approval of misconduct recommendation", requesterId);
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
    }

    public boolean canExecuteMisconductProtectiveAction() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted misconduct protective action execution");
            return false;
        }
        return canExecuteProtectiveAction();
    }

    // =========================================================================
    // Module 74: Investigation Evidence, Confidentiality & Authorized Enforcement
    // =========================================================================

    public boolean canRegisterEvidence() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted evidence registration");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canViewEvidence(Long investigationId, String sensitivityLevel) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Reporters and regular users are strictly isolated from investigation evidence
        if (isRestrictedFromTrustSafety(principal)) return false;

        // If highly restricted sensitivity, require manager or admin tier
        if ("HIGHLY_RESTRICTED".equalsIgnoreCase(sensitivityLevel)) {
            return hasGlobalRole(principal,
                    "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                    "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
        }

        return true;
    }

    public boolean canUpdateEvidence(Long investigationId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted evidence modification");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canVerifyEvidenceIntegrity() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted integrity verification execution");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canChangeEvidenceSensitivity() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted sensitivity classification change");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
    }

    public boolean canManageAccessGrants() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted access grant management");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
    }

    public boolean canCreateEnforcementRecommendation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted enforcement recommendation creation");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canReviewEnforcementRecommendation(String requesterId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted enforcement recommendation review");
            return false;
        }

        // Separation of Duties: Requester cannot self-approve
        if (requesterId != null && principal.getId() != null && requesterId.equalsIgnoreCase(String.valueOf(principal.getId()))) {
            log.warn("Separation of Duties violation: requester {} attempted self-approval of enforcement recommendation", requesterId);
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
    }

    public boolean canExecuteEnforcementAction() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted enforcement action execution");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
    }

    // =========================================================================
    // Module 75 — Appeals, Repeat-Offender Analysis & Trust and Safety Audit Reporting
    // =========================================================================

    public boolean canSubmitAppeal() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted appeal submission");
            return false;
        }
        return true;
    }

    public boolean canViewAppeal(Long appellantUserId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;

        // Appellant can view their own appeal
        if (appellantUserId != null && principal.getId() != null && appellantUserId.equals(principal.getId())) {
            return true;
        }

        // T&S, managers, admins, and auditors can view
        return !isRestrictedFromTrustSafety(principal);
    }

    public boolean canWithdrawAppeal(Long appellantUserId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted appeal withdrawal");
            return false;
        }
        return appellantUserId != null && principal.getId() != null && appellantUserId.equals(principal.getId());
    }

    public boolean canViewAppealQueue() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return !isRestrictedFromTrustSafety(principal);
    }

    public boolean canAssignAppeal() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted appeal assignment");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
    }

    public boolean canReviewAppeal(String assignedReviewerId, String originalDecisionMakerId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted appeal review");
            return false;
        }

        // Original decision-maker separation: original decision-maker cannot review appeal
        if (originalDecisionMakerId != null && principal.getId() != null &&
            originalDecisionMakerId.equalsIgnoreCase(String.valueOf(principal.getId()))) {
            log.warn("Reviewer Independence Violation: original decision-maker {} attempted to review appeal", originalDecisionMakerId);
            return false;
        }

        if (isRestrictedFromTrustSafety(principal)) return false;

        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canDeclareAppealConflict() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted conflict declaration");
            return false;
        }
        return !isRestrictedFromTrustSafety(principal);
    }

    public boolean canDecideAppeal(String originalDecisionMakerId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted appeal decision");
            return false;
        }

        // Original decision-maker separation
        if (originalDecisionMakerId != null && principal.getId() != null &&
            originalDecisionMakerId.equalsIgnoreCase(String.valueOf(principal.getId()))) {
            log.warn("Reviewer Independence Violation: original decision-maker {} attempted to decide appeal", originalDecisionMakerId);
            return false;
        }

        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER",
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST");
    }

    public boolean canExecuteAppealFollowUp() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted appeal follow-up execution");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
    }

    public boolean canViewRepeatAnalysis() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return !isRestrictedFromTrustSafety(principal);
    }

    public boolean canReviewRepeatAnalysis() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted repeat-offender review mutation");
            return false;
        }
        if (isRestrictedFromTrustSafety(principal)) return false;
        return hasGlobalRole(principal,
                "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_TRUST_AND_SAFETY_SPECIALIST",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN");
    }

    public boolean canViewTrustSafetyAuditReports() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return !isRestrictedFromTrustSafety(principal);
    }

    public boolean canExportTrustSafetyAuditReports() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted audit report export");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_ADMIN",
                "ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_TRUST_SAFETY_MANAGER");
    }

    private boolean isRestrictedFromTrustSafety(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return true;

        // If user has Trust & Safety role or admin/manager/auditor role, they are not restricted
        boolean hasAuthorizedRole = principal.getAuthorities().stream().anyMatch(a -> {
            String role = a.getAuthority();
            return role.equals("ROLE_TRUST_SAFETY_SPECIALIST") ||
                   role.equals("ROLE_TRUST_AND_SAFETY_SPECIALIST") ||
                   role.equals("ROLE_SUPPORT_MANAGER") ||
                   role.equals("ROLE_SUPPORT_ADMIN") ||
                   role.equals("ROLE_ADMIN") ||
                   role.equals("ROLE_SUPER_ADMIN") ||
                   role.equals("ROLE_SUPPORT_AUDITOR") ||
                   role.equals("ROLE_SUPPORT_QUALITY_AUDITOR");
        });

        if (hasAuthorizedRole) {
            return false;
        }

        // Any other role (general support, customer, company owner, candidate, etc.) is strictly restricted
        return true;
    }

    // =========================================================================
    // Module 76 — Major Incident Management Service & Critical Case Coordination
    // =========================================================================

    public boolean canDeclareMajorIncident() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted major incident declaration");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD",
                "ROLE_SUPPORT_SPECIALIST", "ROLE_TECHNICAL_SUPPORT_SPECIALIST",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_TRUST_SAFETY_SPECIALIST");
    }

    public boolean canViewMajorIncidents() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_ADMIN") || isAnySupportRole(principal);
    }



    public boolean canUpdateMajorIncident(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted major incident update");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canChangeMajorIncidentSeverity(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted incident severity change");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canTransitionMajorIncidentStatus(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted incident status transition");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canAssignIncidentCommander(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted incident commander assignment");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canLinkSupportCase(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted support case link to incident");
            return false;
        }
        return isAnySupportRole(principal);
    }



    public boolean canUnlinkSupportCase(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted support case unlink from incident");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canManageIncidentTasks(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted incident task mutation");
            return false;
        }
        return isAnySupportRole(principal);
    }



    public boolean canAddIncidentNote(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted incident note addition");
            return false;
        }
        return isAnySupportRole(principal);
    }



    public boolean canManageIncidentRelationships(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted incident relationship mutation");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canResolveMajorIncident(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted major incident resolution");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canCloseMajorIncident(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted major incident closure");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER");
    }

    public boolean canCancelMajorIncident(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted major incident cancellation");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER");
    }

    // =========================================================================
    // Module 77: Customer Impact Assessment & Cross-Department Response Authorization
    // =========================================================================

    public boolean canViewImpactAssessment(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }



    public boolean canCreateImpactAssessment(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted impact assessment creation");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD",
                "ROLE_TECHNICAL_SUPPORT_SPECIALIST", "ROLE_SUPPORT_SPECIALIST");
    }

    public boolean canUpdateImpactAssessment(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted impact assessment update");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD",
                "ROLE_TECHNICAL_SUPPORT_SPECIALIST", "ROLE_SUPPORT_SPECIALIST");
    }

    public boolean canVerifyImpactAssessment(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted impact assessment verification");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canReopenImpactAssessment(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted impact assessment reopening");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD");
    }

    public boolean canAssociateAffectedCompany(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted company impact association");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD",
                "ROLE_SUPPORT_SPECIALIST", "ROLE_TECHNICAL_SUPPORT_SPECIALIST",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_CUSTOMER_SUCCESS_MANAGER");
    }

    public boolean canAttachImpactEvidence(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted impact evidence attachment");
            return false;
        }
        return isAnySupportRole(principal);
    }



    public boolean canRequestDepartmentParticipation(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted department participation request");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canManageResponseRequests(Long incidentId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted response request mutation");
            return false;
        }
        return isAnySupportRole(principal);
    }



    // =========================================================================
    // Module 78: Escalation Manager Workspace & Executive Complaints Authorization
    // =========================================================================

    public boolean canViewEscalations(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }

    public boolean canCreateEscalation(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted escalation creation");
            return false;
        }
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_CUSTOMER_SUCCESS_MANAGER");
    }

    public boolean canCreateEscalation() {
        return canCreateEscalation(getCurrentPrincipal());
    }

    public boolean canUpdateEscalation(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted escalation update");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canUpdateEscalation(Long escalationId) {
        return canUpdateEscalation(getCurrentPrincipal());
    }

    public boolean canAcknowledgeEscalation(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted escalation acknowledgement");
            return false;
        }
        return isAnySupportRole(principal);
    }

    public boolean canAcknowledgeEscalation(Long escalationId) {
        return canAcknowledgeEscalation(getCurrentPrincipal());
    }

    public boolean canTransferEscalation(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted escalation ownership transfer");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canTransferEscalation(Long escalationId) {
        return canTransferEscalation(getCurrentPrincipal());
    }

    public boolean canRecordEscalationDecision(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted escalation managerial decision recording");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD");
    }

    public boolean canRecordEscalationDecision(Long escalationId) {
        return canRecordEscalationDecision(getCurrentPrincipal());
    }

    public boolean canViewExecutiveComplaints(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canViewExecutiveComplaints() {
        return canViewExecutiveComplaints(getCurrentPrincipal());
    }

    public boolean canCreateExecutiveComplaint(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted executive complaint creation");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_CUSTOMER_SUCCESS_MANAGER");
    }

    public boolean canCreateExecutiveComplaint() {
        return canCreateExecutiveComplaint(getCurrentPrincipal());
    }

    public boolean canManageExecutiveComplaint(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted executive complaint management");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER", "ROLE_SUPPORT_LEAD");
    }

    public boolean canManageExecutiveComplaint(Long complaintId) {
        return canManageExecutiveComplaint(getCurrentPrincipal());
    }

    public boolean canViewConfidentialComplaintNotes(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_ESCALATION_MANAGER");
    }

    public boolean canViewConfidentialComplaintNotes(Long complaintId) {
        return canViewConfidentialComplaintNotes(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 79: Incident Communications, Service Status & Recovery Updates
    // =========================================================================

    public boolean canViewIncidentCommunications(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }

    public boolean canViewIncidentCommunications() {
        return canViewIncidentCommunications(getCurrentPrincipal());
    }

    public boolean canDraftIncidentCommunication(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted communication drafting");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD", "ROLE_ESCALATION_MANAGER");
    }

    public boolean canDraftIncidentCommunication() {
        return canDraftIncidentCommunication(getCurrentPrincipal());
    }

    public boolean canApproveIncidentCommunication(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted communication approval");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD", "ROLE_ESCALATION_MANAGER");
    }

    public boolean canApproveIncidentCommunication(Long communicationId) {
        return canApproveIncidentCommunication(getCurrentPrincipal());
    }

    public boolean canPublishIncidentCommunication(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted communication publication");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD", "ROLE_ESCALATION_MANAGER");
    }

    public boolean canPublishIncidentCommunication(Long communicationId) {
        return canPublishIncidentCommunication(getCurrentPrincipal());
    }

    public boolean canWithdrawIncidentCommunication(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted communication withdrawal");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER");
    }

    public boolean canWithdrawIncidentCommunication(Long communicationId) {
        return canWithdrawIncidentCommunication(getCurrentPrincipal());
    }

    public boolean canManageServiceStatus(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted service status management");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD");
    }

    public boolean canManageServiceStatus() {
        return canManageServiceStatus(getCurrentPrincipal());
    }

    public boolean canManageRecoveryUpdates(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted recovery update management");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD");
    }

    public boolean canManageRecoveryUpdates(Long updateId) {
        return canManageRecoveryUpdates(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 80: Post-Incident Reviews, Root Cause Reports & Preventive Action
    // =========================================================================

    public boolean canViewPostIncidentReviews(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD", "ROLE_ESCALATION_MANAGER",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR", "ROLE_TECHNICAL_LEAD");
    }

    public boolean canViewPostIncidentReviews() {
        return canViewPostIncidentReviews(getCurrentPrincipal());
    }

    public boolean canManagePostIncidentReviews(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted post-incident review management");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD", "ROLE_ESCALATION_MANAGER");
    }

    public boolean canManagePostIncidentReviews() {
        return canManagePostIncidentReviews(getCurrentPrincipal());
    }

    public boolean canDraftReviewReport(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted review report drafting");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_SUPPORT_LEAD", "ROLE_ESCALATION_MANAGER");
    }

    public boolean canDraftReviewReport() {
        return canDraftReviewReport(getCurrentPrincipal());
    }

    public boolean canApproveReviewReport(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted review report approval");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_INCIDENT_COMMANDER", "ROLE_ESCALATION_MANAGER");
    }

    public boolean canApproveReviewReport() {
        return canApproveReviewReport(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 81: AI Support Service, Model Integration & Privacy Controls
    // =========================================================================

    public boolean canViewAiStatus(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewAiStatus() {
        return canViewAiStatus(getCurrentPrincipal());
    }

    public boolean canManageAiConfig(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI configuration mutation");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canManageAiConfig() {
        return canManageAiConfig(getCurrentPrincipal());
    }

    public boolean canManageAiPrivacyPolicy(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI privacy policy mutation");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageAiPrivacyPolicy() {
        return canManageAiPrivacyPolicy(getCurrentPrincipal());
    }

    public boolean canRunAiDiagnostics(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI diagnostic probe");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canRunAiDiagnostics() {
        return canRunAiDiagnostics(getCurrentPrincipal());
    }

    public boolean canExecuteAiOperations(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI execution");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_TECHNICAL_SUPPORT_SPECIALIST",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_INCIDENT_COMMANDER");
    }

    public boolean canExecuteAiOperations() {
        return canExecuteAiOperations(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 82: Intelligent Ticket Classification, Duplicate Detection & Routing
    // =========================================================================

    public boolean canRequestTriageAnalysis(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted triage analysis request");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_TECHNICAL_SUPPORT_SPECIALIST",
                "ROLE_BILLING_SUPPORT_SPECIALIST", "ROLE_TRUST_SAFETY_SPECIALIST", "ROLE_INCIDENT_COMMANDER");
    }

    public boolean canRequestTriageAnalysis() {
        return canRequestTriageAnalysis(getCurrentPrincipal());
    }

    public boolean canViewTriage(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewTriage() {
        return canViewTriage(getCurrentPrincipal());
    }

    public boolean canReviewTriageDecisions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted triage review decision");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT");
    }

    public boolean canReviewTriageDecisions() {
        return canReviewTriageDecisions(getCurrentPrincipal());
    }

    public boolean canAcceptRoutingRecommendations(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted routing recommendation acceptance");
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_LEAD");
    }

    public boolean canAcceptRoutingRecommendations() {
        return canAcceptRoutingRecommendations(getCurrentPrincipal());
    }

    // =========================================================================
    // Internal Helper Methods
    // =========================================================================

    private boolean checkCompanyScopeMatch(Long userId, String ticketCompanyId) {
        if (ticketCompanyId == null || ticketCompanyId.isBlank()) {
            return true; // Personal ticket
        }
        String userScope = resolveUserCompanyScope(userId);
        if ("GLOBAL".equalsIgnoreCase(userScope)) {
            return true;
        }
        return userScope != null && userScope.equalsIgnoreCase(ticketCompanyId);
    }

    private Optional<TicketDto> findTicketForAuthorization(String ticketReference) {
        if (ticketService == null) {
            log.error("Ticket authorization denied because ticket lookup is unavailable");
            throw new AccessDeniedException("Ticket access cannot be verified");
        }
        try {
            return Optional.ofNullable(ticketService.findTicketByReference(ticketReference)).orElseGet(Optional::empty);
        } catch (RuntimeException exception) {
            log.error("Ticket authorization lookup failed; denying access (exception type: {})",
                    exception.getClass().getSimpleName());
            throw new AccessDeniedException("Ticket access cannot be verified", exception);
        }
    }

    private UserPrincipal getCurrentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }

    private boolean isAnySupportRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream().anyMatch(a -> {
            String auth = a.getAuthority();
            return auth.startsWith("ROLE_SUPPORT_") ||
                    auth.equals("ROLE_ADMIN") ||
                    auth.equals("ROLE_SUPER_ADMIN") ||
                    auth.endsWith("_SPECIALIST") ||
                    auth.equals("ROLE_ESCALATION_MANAGER") ||
                    auth.equals("ROLE_CUSTOMER_SUCCESS_MANAGER");
        });
    }

    private boolean isAuditorOnly(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") ||
                               a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        boolean hasPrivileged = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_ADMIN") ||
                               a.getAuthority().equals("ROLE_ADMIN") ||
                               a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                               a.getAuthority().equals("ROLE_SUPPORT_MANAGER"));
        return hasAuditor && !hasPrivileged;
    }

    // =========================================================================
    // Module 83: Natural-Language Knowledge Search & Context Recommendations
    // =========================================================================

    public boolean canSearchKnowledgeBase() {
        return canSearchKnowledgeBase(getCurrentPrincipal());
    }

    public boolean canSearchKnowledgeBase(UserPrincipal principal) {
        return principal != null;
    }

    public boolean canGetHelpRecommendations() {
        return canGetHelpRecommendations(getCurrentPrincipal());
    }

    public boolean canGetHelpRecommendations(UserPrincipal principal) {
        return principal != null;
    }

    public boolean canSubmitRecommendationFeedback() {
        return canSubmitRecommendationFeedback(getCurrentPrincipal());
    }

    public boolean canSubmitRecommendationFeedback(UserPrincipal principal) {
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted recommendation feedback submission");
            return false;
        }
        return true;
    }

    public boolean canViewKnowledgeSearchMetrics() {
        return canViewKnowledgeSearchMetrics(getCurrentPrincipal());
    }

    public boolean canViewKnowledgeSearchMetrics(UserPrincipal principal) {
        if (principal == null) return false;

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR", "ROLE_KNOWLEDGE_BASE_MANAGER");
    }

    // =========================================================================
    // Module 84: Agent Reply Assistance, Summarization & Troubleshooting
    // =========================================================================

    public boolean canGenerateAiReplyDrafts() {
        return canGenerateAiReplyDrafts(getCurrentPrincipal());
    }

    public boolean canGenerateAiReplyDrafts(UserPrincipal principal) {
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI reply draft generation");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST");
    }

    public boolean canGenerateAiConversationSummaries() {
        return canGenerateAiConversationSummaries(getCurrentPrincipal());
    }

    public boolean canGenerateAiConversationSummaries(UserPrincipal principal) {
        if (principal == null) return false;

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canGenerateAiTroubleshootingRecs() {
        return canGenerateAiTroubleshootingRecs(getCurrentPrincipal());
    }

    public boolean canGenerateAiTroubleshootingRecs(UserPrincipal principal) {
        if (principal == null) return false;

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canDecideAiTroubleshootingRecs() {
        return canDecideAiTroubleshootingRecs(getCurrentPrincipal());
    }

    public boolean canDecideAiTroubleshootingRecs(UserPrincipal principal) {
        if (principal == null) return false;

        // Auditor Zero-Mutation Guard
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI troubleshooting decision");
            return false;
        }

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT");
    }

    public boolean canViewAiAssistantOverview() {
        return canViewAiAssistantOverview(getCurrentPrincipal());
    }

    public boolean canViewAiAssistantOverview(UserPrincipal principal) {
        if (principal == null) return false;

        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR");
    }

    // =========================================================================
    // Module 85: AI Evaluation, Confidence Thresholds, Human Review & Safe Fallbacks
    // =========================================================================
    public boolean canManageAiEvaluationPolicies() {
        return canManageAiEvaluationPolicies(getCurrentPrincipal());
    }

    public boolean canManageAiEvaluationPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI evaluation policy mutation");
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canViewAiEvaluationPolicies() {
        return canViewAiEvaluationPolicies(getCurrentPrincipal());
    }

    public boolean canViewAiEvaluationPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canViewAiEvaluations() {
        return canViewAiEvaluations(getCurrentPrincipal());
    }

    public boolean canViewAiEvaluations(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canExecuteAiEvaluation() {
        return canExecuteAiEvaluation(getCurrentPrincipal());
    }

    public boolean canExecuteAiEvaluation(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI evaluation execution");
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT");
    }

    public boolean canViewAiReviews() {
        return canViewAiReviews(getCurrentPrincipal());
    }

    public boolean canViewAiReviews(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canDecideAiReviews() {
        return canDecideAiReviews(getCurrentPrincipal());
    }

    public boolean canDecideAiReviews(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI human review decision");
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD");
    }

    public boolean canManageAiFallbackPolicies() {
        return canManageAiFallbackPolicies(getCurrentPrincipal());
    }

    public boolean canManageAiFallbackPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor attempted AI fallback policy mutation");
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canViewAiFallbackPolicies() {
        return canViewAiFallbackPolicies(getCurrentPrincipal());
    }

    public boolean canViewAiFallbackPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR");
    }

    // =========================================================================
    // Module 86: Customer Success & Company Relationship Management
    // =========================================================================

    public boolean canViewCustomerSuccess() {
        return canViewCustomerSuccess(getCurrentPrincipal());
    }

    public boolean canViewCustomerSuccess(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canManageCustomerSuccess() {
        return canManageCustomerSuccess(getCurrentPrincipal());
    }

    public boolean canManageCustomerSuccess(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canAssignCustomerSuccessOwner() {
        return canAssignCustomerSuccessOwner(getCurrentPrincipal());
    }

    public boolean canAssignCustomerSuccessOwner(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canManageCustomerObjectives() {
        return canManageCustomerObjectives(getCurrentPrincipal());
    }

    public boolean canManageCustomerObjectives(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canRecordCustomerInteractions() {
        return canRecordCustomerInteractions(getCurrentPrincipal());
    }

    public boolean canRecordCustomerInteractions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_LEAD");
    }

    public boolean canViewInternalCustomerNotes() {
        return canViewInternalCustomerNotes(getCurrentPrincipal());
    }

    public boolean canViewInternalCustomerNotes(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canManageCustomerHealth() {
        return canManageCustomerHealth(getCurrentPrincipal());
    }

    public boolean canManageCustomerHealth(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canManageCustomerRisks() {
        return canManageCustomerRisks(getCurrentPrincipal());
    }

    public boolean canManageCustomerRisks(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canManageCustomerFollowUps() {
        return canManageCustomerFollowUps(getCurrentPrincipal());
    }

    public boolean canManageCustomerFollowUps(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    // =========================================================================
    // Module 87: Company Onboarding, Adoption Monitoring & Proactive Support
    // =========================================================================

    public boolean canViewCompanyOnboarding() {
        return canViewCompanyOnboarding(getCurrentPrincipal());
    }

    public boolean canViewCompanyOnboarding(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canManageCompanyOnboarding() {
        return canManageCompanyOnboarding(getCurrentPrincipal());
    }

    public boolean canManageCompanyOnboarding(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canManageOnboardingTemplates() {
        return canManageOnboardingTemplates(getCurrentPrincipal());
    }

    public boolean canManageOnboardingTemplates(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canManageOnboardingBlockers() {
        return canManageOnboardingBlockers(getCurrentPrincipal());
    }

    public boolean canManageOnboardingBlockers(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canViewAdoptionMetrics() {
        return canViewAdoptionMetrics(getCurrentPrincipal());
    }

    public boolean canViewAdoptionMetrics(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canIngestAdoptionSignals() {
        return canIngestAdoptionSignals(getCurrentPrincipal());
    }

    public boolean canIngestAdoptionSignals(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canViewProactiveRecommendations() {
        return canViewProactiveRecommendations(getCurrentPrincipal());
    }

    public boolean canViewProactiveRecommendations(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_AUDITOR");
    }

    public boolean canManageProactiveRules() {
        return canManageProactiveRules(getCurrentPrincipal());
    }

    public boolean canManageProactiveRules(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canManageProactiveRecommendations() {
        return canManageProactiveRecommendations(getCurrentPrincipal());
    }

    public boolean canManageProactiveRecommendations(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canTriggerAdoptionEvaluation() {
        return canTriggerAdoptionEvaluation(getCurrentPrincipal());
    }

    public boolean canTriggerAdoptionEvaluation(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    // =========================================================================
    // MODULE 88: Support Quality Service, Agent Scorecards & Resolution Accuracy
    // =========================================================================

    public boolean canViewSupportQuality() {
        return canViewSupportQuality(getCurrentPrincipal());
    }

    public boolean canViewSupportQuality(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_SPECIALIST",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_CUSTOMER_SUCCESS_MANAGER");
    }

    public boolean canManageQualityForms() {
        return canManageQualityForms(getCurrentPrincipal());
    }

    public boolean canManageQualityForms(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canAssignQualityReviews() {
        return canAssignQualityReviews(getCurrentPrincipal());
    }

    public boolean canAssignQualityReviews(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canPerformQualityReview() {
        return canPerformQualityReview(getCurrentPrincipal());
    }

    public boolean canPerformQualityReview(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_SPECIALIST",
                "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canApproveQualityReview() {
        return canApproveQualityReview(getCurrentPrincipal());
    }

    public boolean canApproveQualityReview(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canDisputeQualityReview() {
        return canDisputeQualityReview(getCurrentPrincipal());
    }

    public boolean canDisputeQualityReview(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_SPECIALIST",
                "ROLE_SUPPORT_AGENT");
    }

    public boolean canAdjudicateDispute() {
        return canAdjudicateDispute(getCurrentPrincipal());
    }

    public boolean canAdjudicateDispute(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManageCalibrationSessions() {
        return canManageCalibrationSessions(getCurrentPrincipal());
    }

    public boolean canManageCalibrationSessions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewAgentScorecard() {
        return canViewAgentScorecard(getCurrentPrincipal());
    }

    public boolean canViewAgentScorecard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_SPECIALIST",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // =========================================================================
    // MODULE 89: Customer Satisfaction, Effort & Repeat-Contact Analytics
    // =========================================================================

    public boolean canViewCustomerExperience() {
        return canViewCustomerExperience(getCurrentPrincipal());
    }

    public boolean canViewCustomerExperience(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_SPECIALIST",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canManageFeedbackSurveys() {
        return canManageFeedbackSurveys(getCurrentPrincipal());
    }

    public boolean canManageFeedbackSurveys(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER");
    }

    public boolean canManageFeedbackInvitations() {
        return canManageFeedbackInvitations(getCurrentPrincipal());
    }

    public boolean canManageFeedbackInvitations(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_CUSTOMER_SUCCESS_MANAGER");
    }

    public boolean canSubmitFeedbackResponse() {
        return canSubmitFeedbackResponse(getCurrentPrincipal());
    }

    public boolean canSubmitFeedbackResponse(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return true;
    }

    public boolean canViewDetailedFeedbackComments() {
        return canViewDetailedFeedbackComments(getCurrentPrincipal());
    }

    public boolean canViewDetailedFeedbackComments(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_CUSTOMER_SUCCESS_MANAGER",
                "ROLE_CUSTOMER_SUCCESS_LEAD", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManageRepeatContacts() {
        return canManageRepeatContacts(getCurrentPrincipal());
    }

    public boolean canManageRepeatContacts(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_CUSTOMER_SUCCESS_MANAGER",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canCorrectRepeatContactClassification() {
        return canCorrectRepeatContactClassification(getCurrentPrincipal());
    }

    public boolean canCorrectRepeatContactClassification(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_CUSTOMER_SUCCESS_MANAGER");
    }

    public boolean canViewCustomerExperienceDashboard() {
        return canViewCustomerExperienceDashboard(getCurrentPrincipal());
    }

    public boolean canViewCustomerExperienceDashboard(UserPrincipal principal) {
        return canViewCustomerExperience(principal);
    }

    // =========================================================================
    // Module 90 — Quality Improvement Plans, Agent Coaching & Process Optimization
    // =========================================================================

    public boolean canViewImprovementPlans() {
        return canViewImprovementPlans(getCurrentPrincipal());
    }

    public boolean canViewImprovementPlans(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_SPECIALIST",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canCreateImprovementPlan() {
        return canCreateImprovementPlan(getCurrentPrincipal());
    }

    public boolean canCreateImprovementPlan(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canApproveImprovementPlan() {
        return canApproveImprovementPlan(getCurrentPrincipal());
    }

    public boolean canApproveImprovementPlan(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER");
    }

    public boolean canManageObjectives() {
        return canManageObjectives(getCurrentPrincipal());
    }

    public boolean canManageObjectives(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canAssignActions() {
        return canAssignActions(getCurrentPrincipal());
    }

    public boolean canAssignActions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canScheduleCoaching() {
        return canScheduleCoaching(getCurrentPrincipal());
    }

    public boolean canScheduleCoaching(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canViewPrivateCoachingNotes() {
        return canViewPrivateCoachingNotes(getCurrentPrincipal());
    }

    public boolean canViewPrivateCoachingNotes(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canRecordAssessment() {
        return canRecordAssessment(getCurrentPrincipal());
    }

    public boolean canRecordAssessment(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canVerifyOutcome() {
        return canVerifyOutcome(getCurrentPrincipal());
    }

    public boolean canVerifyOutcome(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER");
    }

    public boolean canManageProcessInitiatives() {
        return canManageProcessInitiatives(getCurrentPrincipal());
    }

    public boolean canManageProcessInitiatives(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_CUSTOMER_SUCCESS_MANAGER",
                "ROLE_CUSTOMER_SUCCESS_LEAD");
    }

    public boolean canApproveProcessInitiative() {
        return canApproveProcessInitiative(getCurrentPrincipal());
    }

    public boolean canApproveProcessInitiative(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    // =========================================================================
    // Module 91 — Support Workflow Automation Service & Configurable Rule Execution
    // =========================================================================

    public boolean canViewAutomationRules() {
        return canViewAutomationRules(getCurrentPrincipal());
    }

    public boolean canViewAutomationRules(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canCreateAutomationRule() {
        return canCreateAutomationRule(getCurrentPrincipal());
    }

    public boolean canCreateAutomationRule(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER");
    }

    public boolean canPublishAutomationRule() {
        return canPublishAutomationRule(getCurrentPrincipal());
    }

    public boolean canPublishAutomationRule(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canApproveAutomationRule() {
        return canApproveAutomationRule(getCurrentPrincipal());
    }

    public boolean canApproveAutomationRule(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canExecuteAutomationRule() {
        return canExecuteAutomationRule(getCurrentPrincipal());
    }

    public boolean canExecuteAutomationRule(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canViewAutomationExecutions() {
        return canViewAutomationExecutions(getCurrentPrincipal());
    }

    public boolean canViewAutomationExecutions(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AUDITOR",
                "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // ==========================================
    // MODULE 92: NOTIFICATION GOVERNANCE SECURITY
    // ==========================================

    public boolean canViewNotifications() {
        return canViewNotifications(getCurrentPrincipal());
    }

    public boolean canViewNotifications(UserPrincipal principal) {
        if (principal == null) return false;
        return true; // Any authenticated user can view their own notifications
    }

    public boolean canManageNotificationTemplates() {
        return canManageNotificationTemplates(getCurrentPrincipal());
    }

    public boolean canManageNotificationTemplates(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_SYSTEM_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canPublishNotificationTemplate() {
        return canPublishNotificationTemplate(getCurrentPrincipal());
    }

    public boolean canPublishNotificationTemplate(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_SYSTEM_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER");
    }

    public boolean canManageNotificationPolicies() {
        return canManageNotificationPolicies(getCurrentPrincipal());
    }

    public boolean canManageNotificationPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_SYSTEM_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER");
    }

    public boolean canDispatchNotifications() {
        return canDispatchNotifications(getCurrentPrincipal());
    }

    public boolean canDispatchNotifications(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_SYSTEM_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AGENT", "ROLE_AGENT");
    }

    public boolean canViewDeliveryGovernance() {
        return canViewDeliveryGovernance(getCurrentPrincipal());
    }

    public boolean canViewDeliveryGovernance(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_SYSTEM_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AUDITOR",
                "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // ==========================================
    // MODULE 93: BACKGROUND JOB OPERATIONS SECURITY
    // ==========================================

    public boolean canViewJobOperations() {
        return canViewJobOperations(getCurrentPrincipal());
    }

    public boolean canViewJobOperations(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AUDITOR",
                "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canEnqueueBackgroundJob() {
        return canEnqueueBackgroundJob(getCurrentPrincipal());
    }

    public boolean canEnqueueBackgroundJob(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_AGENT");
    }

    public boolean canCancelBackgroundJob() {
        return canCancelBackgroundJob(getCurrentPrincipal());
    }

    public boolean canCancelBackgroundJob(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    public boolean canRequeueDeadLetterJob() {
        return canRequeueDeadLetterJob(getCurrentPrincipal());
    }

    public boolean canRequeueDeadLetterJob(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER");
    }

    public boolean canManageRetryPolicies() {
        return canManageRetryPolicies(getCurrentPrincipal());
    }

    public boolean canManageRetryPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER");
    }

    // =========================================================================
    // Module 94: External Integrations, Webhooks & Contract Governance
    // =========================================================================

    public boolean canViewIntegrations() {
        return canViewIntegrations(getCurrentPrincipal());
    }

    public boolean canViewIntegrations(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManageIntegrations() {
        return canManageIntegrations(getCurrentPrincipal());
    }

    public boolean canManageIntegrations(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canRotateIntegrationSecrets() {
        return canRotateIntegrationSecrets(getCurrentPrincipal());
    }

    public boolean canRotateIntegrationSecrets(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canRevokeIntegration() {
        return canRevokeIntegration(getCurrentPrincipal());
    }

    public boolean canRevokeIntegration(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageSubscriptions() {
        return canManageSubscriptions(getCurrentPrincipal());
    }

    public boolean canManageSubscriptions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canReplayWebhookDeliveries() {
        return canReplayWebhookDeliveries(getCurrentPrincipal());
    }

    public boolean canReplayWebhookDeliveries(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    // =========================================================================
    // Module 95: Automation Monitoring, Execution History & Failure Investigation
    // =========================================================================

    public boolean canViewMonitoring() {
        return canViewMonitoring(getCurrentPrincipal());
    }

    public boolean canViewMonitoring(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManageInvestigations() {
        return canManageInvestigations(getCurrentPrincipal());
    }

    public boolean canManageInvestigations(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AGENT", "ROLE_AGENT");
    }

    public boolean canPerformRecovery() {
        return canPerformRecovery(getCurrentPrincipal());
    }

    public boolean canPerformRecovery(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD");
    }

    // =========================================================================
    // Module 96: Support Analytics & Operational Reporting Security Methods
    // =========================================================================

    public boolean canViewGlobalSupportAnalytics() {
        return canViewGlobalSupportAnalytics(getCurrentPrincipal());
    }

    public boolean canViewGlobalSupportAnalytics(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewCompanySupportAnalytics(Long companyId) {
        return canViewCompanySupportAnalytics(getCurrentPrincipal(), companyId != null ? String.valueOf(companyId) : null);
    }

    public boolean canViewCompanySupportAnalytics(String companyId) {
        return canViewCompanySupportAnalytics(getCurrentPrincipal(), companyId);
    }

    public boolean canViewCompanySupportAnalytics(UserPrincipal principal, String companyId) {
        if (principal == null) return false;
        if (canViewGlobalSupportAnalytics(principal)) {
            return true;
        }
        if (companyId == null || companyId.isBlank()) {
            return false;
        }
        String userCompany = resolveUserCompanyScope(principal.getId());
        return userCompany != null && userCompany.equalsIgnoreCase(companyId.trim());
    }

    public boolean canExportSupportAnalytics() {
        return canExportSupportAnalytics(getCurrentPrincipal());
    }

    public boolean canExportSupportAnalytics(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // =========================================================================
    // Module 97: Agent, Team, Queue & Department Performance Analytics
    // =========================================================================

    public boolean canViewAgentPerformance() {
        return canViewAgentPerformance(getCurrentPrincipal());
    }

    public boolean canViewAgentPerformance(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewTeamPerformance() {
        return canViewTeamPerformance(getCurrentPrincipal());
    }

    public boolean canViewTeamPerformance(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewQueuePerformance() {
        return canViewQueuePerformance(getCurrentPrincipal());
    }

    public boolean canViewQueuePerformance(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewDepartmentPerformance() {
        return canViewDepartmentPerformance(getCurrentPrincipal());
    }

    public boolean canViewDepartmentPerformance(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewPerformanceComparison() {
        return canViewPerformanceComparison(getCurrentPrincipal());
    }

    public boolean canViewPerformanceComparison(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // =========================================================================
    // Module 98: SLA, Resolution, Escalation & Customer Experience Intelligence
    // =========================================================================

    public boolean canViewSlaAnalytics() {
        return canViewSlaAnalytics(getCurrentPrincipal());
    }

    public boolean canViewSlaAnalytics(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewResolutionIntelligence() {
        return canViewResolutionIntelligence(getCurrentPrincipal());
    }

    public boolean canViewResolutionIntelligence(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewEscalationAnalytics() {
        return canViewEscalationAnalytics(getCurrentPrincipal());
    }

    public boolean canViewEscalationAnalytics(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewCustomerExperienceAnalytics() {
        return canViewCustomerExperienceAnalytics(getCurrentPrincipal());
    }

    public boolean canViewCustomerExperienceAnalytics(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewCrossDomainIntelligence() {
        return canViewCrossDomainIntelligence(getCurrentPrincipal());
    }

    public boolean canViewCrossDomainIntelligence(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // =========================================================================
    // Module 99: Support Demand Forecasting, Capacity Planning & Recurring Problems
    // =========================================================================

    public boolean canViewDemandForecast() {
        return canViewDemandForecast(getCurrentPrincipal());
    }

    public boolean canViewDemandForecast(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewCapacityAnalytics() {
        return canViewCapacityAnalytics(getCurrentPrincipal());
    }

    public boolean canViewCapacityAnalytics(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canRunCapacityScenarios() {
        return canRunCapacityScenarios(getCurrentPrincipal());
    }

    public boolean canRunCapacityScenarios(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewRecurringProblemAnalytics() {
        return canViewRecurringProblemAnalytics(getCurrentPrincipal());
    }

    public boolean canViewRecurringProblemAnalytics(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canReviewCandidateProblems() {
        return canReviewCandidateProblems(getCurrentPrincipal());
    }

    public boolean canReviewCandidateProblems(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    // =========================================================================
    // Module 100: Executive Dashboards, Company Reports & Auditable Data Exports
    // =========================================================================

    public boolean canViewExecutiveDashboard() {
        return canViewExecutiveDashboard(getCurrentPrincipal());
    }

    public boolean canViewExecutiveDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewCompanySupportReports() {
        return canViewCompanySupportReports(getCurrentPrincipal());
    }

    public boolean canViewCompanySupportReports(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canCreateSupportExports() {
        return canCreateSupportExports(getCurrentPrincipal());
    }

    public boolean canCreateSupportExports(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canDownloadSupportExports() {
        return canDownloadSupportExports(getCurrentPrincipal());
    }

    public boolean canDownloadSupportExports(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewExportAuditLogs() {
        return canViewExportAuditLogs(getCurrentPrincipal());
    }

    public boolean canViewExportAuditLogs(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // =========================================================================
    // Module 101: Support Security Audit & Authorization Hardening
    // =========================================================================

    public boolean canViewSecurityFindings() {
        return canViewSecurityFindings(getCurrentPrincipal());
    }

    public boolean canViewSecurityFindings(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManageSecurityFindings() {
        return canManageSecurityFindings(getCurrentPrincipal());
    }

    public boolean canManageSecurityFindings(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canViewSecurityAuditEvents() {
        return canViewSecurityAuditEvents(getCurrentPrincipal());
    }

    public boolean canViewSecurityAuditEvents(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canTriggerSecurityScan() {
        return canTriggerSecurityScan(getCurrentPrincipal());
    }

    public boolean canTriggerSecurityScan(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canRemediateSecurityFinding() {
        return canRemediateSecurityFinding(getCurrentPrincipal());
    }

    public boolean canRemediateSecurityFinding(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    // =========================================================================
    // Module 102: Privacy Requests, Data Retention, Redaction & Secure Deletion
    // =========================================================================

    public boolean canSubmitPrivacyRequest() {
        return canSubmitPrivacyRequest(getCurrentPrincipal());
    }

    public boolean canSubmitPrivacyRequest(UserPrincipal principal) {
        return principal != null;
    }

    public boolean canViewPrivacyRequests() {
        return canViewPrivacyRequests(getCurrentPrincipal());
    }

    public boolean canViewPrivacyRequests(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManagePrivacyRequests() {
        return canManagePrivacyRequests(getCurrentPrincipal());
    }

    public boolean canManagePrivacyRequests(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageRetentionPolicies() {
        return canManageRetentionPolicies(getCurrentPrincipal());
    }

    public boolean canManageRetentionPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canExecuteRetentionActions() {
        return canExecuteRetentionActions(getCurrentPrincipal());
    }

    public boolean canExecuteRetentionActions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageLegalHolds() {
        return canManageLegalHolds(getCurrentPrincipal());
    }

    public boolean canManageLegalHolds(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canViewPrivacyAuditEvents() {
        return canViewPrivacyAuditEvents(getCurrentPrincipal());
    }

    public boolean canViewPrivacyAuditEvents(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // =========================================================================
    // Module 103: Support Audit Service, Sensitive Access Monitoring & Integrity
    // =========================================================================

    public boolean canViewAuditPlatform() {
        return canViewAuditPlatform(getCurrentPrincipal());
    }

    public boolean canViewAuditPlatform(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canRecordAuditEvent() {
        return canRecordAuditEvent(getCurrentPrincipal());
    }

    public boolean canRecordAuditEvent(UserPrincipal principal) {
        return principal != null;
    }

    public boolean canManageSuspiciousAlerts() {
        return canManageSuspiciousAlerts(getCurrentPrincipal());
    }

    public boolean canManageSuspiciousAlerts(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canRunIntegrityVerification() {
        return canRunIntegrityVerification(getCurrentPrincipal());
    }

    public boolean canRunIntegrityVerification(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManageAuditRules() {
        return canManageAuditRules(getCurrentPrincipal());
    }

    public boolean canManageAuditRules(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    // =========================================================================
    // Module 104: Secrets Management, Encryption, API Protection & Service Identity
    // =========================================================================

    public boolean canViewSecurityProtection() {
        return canViewSecurityProtection(getCurrentPrincipal());
    }

    public boolean canViewSecurityProtection(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManageEncryptionKeys() {
        return canManageEncryptionKeys(getCurrentPrincipal());
    }

    public boolean canManageEncryptionKeys(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageServiceIdentities() {
        return canManageServiceIdentities(getCurrentPrincipal());
    }

    public boolean canManageServiceIdentities(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canRotateSecrets() {
        return canRotateSecrets(getCurrentPrincipal());
    }

    public boolean canRotateSecrets(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canVerifyWebhooks() {
        return canVerifyWebhooks(getCurrentPrincipal());
    }

    public boolean canVerifyWebhooks(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // =========================================================================
    // Module 105: Security Incident Response, Access Reviews & Evidence Management
    // =========================================================================

    public boolean canViewSecurityOperations() {
        return canViewSecurityOperations(getCurrentPrincipal());
    }

    public boolean canViewSecurityOperations(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canManageSecurityIncidents() {
        return canManageSecurityIncidents(getCurrentPrincipal());
    }

    public boolean canManageSecurityIncidents(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_LEAD", "ROLE_COMPANY_ADMIN");
    }

    public boolean canManageAccessReviews() {
        return canManageAccessReviews(getCurrentPrincipal());
    }

    public boolean canManageAccessReviews(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageComplianceEvidence() {
        return canManageComplianceEvidence(getCurrentPrincipal());
    }

    public boolean canManageComplianceEvidence(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canVerifyComplianceEvidence() {
        return canVerifyComplianceEvidence(getCurrentPrincipal());
    }

    public boolean canVerifyComplianceEvidence(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    // =========================================================================
    // Module 106: Distributed Tracing & Centralized Structured Logging
    // =========================================================================

    public boolean canViewObservability(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_SECURITY_OFFICER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewObservability() {
        return canViewObservability(getCurrentPrincipal());
    }

    public boolean canManageObservabilityConfig(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied telemetry config modification", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_SECURITY_OFFICER");
    }

    public boolean canManageObservabilityConfig() {
        return canManageObservabilityConfig(getCurrentPrincipal());
    }

    public boolean canViewHealthDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canViewHealthDashboard() {
        return canViewHealthDashboard(getCurrentPrincipal());
    }

    public boolean canManageAlerts(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied alert management mutation", principal.getUsername());
            return false;
        }
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canManageAlerts() {
        return canManageAlerts(getCurrentPrincipal());
    }

    public boolean canManageAlertRules(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied alert rule mutation", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    public boolean canManageAlertRules() {
        return canManageAlertRules(getCurrentPrincipal());
    }

    public boolean canManageMonitoringConfig(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied monitoring config mutation", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageMonitoringConfig() {
        return canManageMonitoringConfig(getCurrentPrincipal());
    }

    public boolean canViewResilienceDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canViewResilienceDashboard() {
        return canViewResilienceDashboard(getCurrentPrincipal());
    }

    public boolean canManageResiliencePolicies(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied resilience policy mutation", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageResiliencePolicies() {
        return canManageResiliencePolicies(getCurrentPrincipal());
    }

    public boolean canExecuteResilienceOperations(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied resilience operational action", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canExecuteResilienceOperations() {
        return canExecuteResilienceOperations(getCurrentPrincipal());
    }

    public boolean canViewPerformanceDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canViewPerformanceDashboard() {
        return canViewPerformanceDashboard(getCurrentPrincipal());
    }

    public boolean canManagePerformanceSlo(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-PERF-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied performance SLO mutation", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManagePerformanceSlo() {
        return canManagePerformanceSlo(getCurrentPrincipal());
    }

    public boolean canExecutePerformanceTesting(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-PERF-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied performance benchmark/concurrency execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canExecutePerformanceTesting() {
        return canExecutePerformanceTesting(getCurrentPrincipal());
    }

    public boolean canViewRecoveryDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canViewRecoveryDashboard() {
        return canViewRecoveryDashboard(getCurrentPrincipal());
    }

    public boolean canManageBackupPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-BDR-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied backup policy management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageBackupPolicies() {
        return canManageBackupPolicies(getCurrentPrincipal());
    }

    public boolean canExecuteBackup(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-BDR-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied backup job execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canExecuteBackup() {
        return canExecuteBackup(getCurrentPrincipal());
    }

    public boolean canApproveRecoveryPlan(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-BDR-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied recovery plan approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canApproveRecoveryPlan() {
        return canApproveRecoveryPlan(getCurrentPrincipal());
    }

    public boolean canExecuteRecoveryDrill(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-BDR-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied recovery drill execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canExecuteRecoveryDrill() {
        return canExecuteRecoveryDrill(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 111 — Automated CI/CD Pipelines & Independent Service Deployment
    // =========================================================================

    public boolean canViewDeliveryDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_ANALYST", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SUPPORT_SECURITY_LEAD", "ROLE_SUPPORT_COMPLIANCE_OFFICER",
                "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_SRE");
    }

    public boolean canViewDeliveryDashboard() {
        return canViewDeliveryDashboard(getCurrentPrincipal());
    }

    public boolean canManagePipelines(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CICD-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied pipeline management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canManagePipelines() {
        return canManagePipelines(getCurrentPrincipal());
    }

    public boolean canTriggerDeployment(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CICD-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied deployment triggering", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canTriggerDeployment() {
        return canTriggerDeployment(getCurrentPrincipal());
    }

    public boolean canApproveProductionDeployment(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CICD-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied production deployment approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_RELEASE_ENGINEER");
    }

    public boolean canApproveProductionDeployment() {
        return canApproveProductionDeployment(getCurrentPrincipal());
    }

    public boolean canTriggerRollback(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CICD-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied rollback execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_SRE");
    }

    public boolean canTriggerRollback() {
        return canTriggerRollback(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 112 — Container Orchestration, Service Networking & Environment Promotion
    // =========================================================================

    public boolean canViewOrchestrationDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_ANALYST", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SUPPORT_SECURITY_LEAD", "ROLE_SUPPORT_COMPLIANCE_OFFICER",
                "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SRE");
    }

    public boolean canViewOrchestrationDashboard() {
        return canViewOrchestrationDashboard(getCurrentPrincipal());
    }

    public boolean canManageContainerServices(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-ORCH-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied container service management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SRE");
    }

    public boolean canManageContainerServices() {
        return canManageContainerServices(getCurrentPrincipal());
    }

    public boolean canPromoteEnvironment(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-ORCH-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied environment promotion", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER");
    }

    public boolean canPromoteEnvironment() {
        return canPromoteEnvironment(getCurrentPrincipal());
    }

    public boolean canApproveProductionPromotion(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-ORCH-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied production promotion approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_RELEASE_ENGINEER", "ROLE_PLATFORM_ENGINEER");
    }

    public boolean canApproveProductionPromotion() {
        return canApproveProductionPromotion(getCurrentPrincipal());
    }

    public boolean canTriggerOrchestrationRollback(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-ORCH-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied orchestration rollback", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SRE");
    }

    public boolean canTriggerOrchestrationRollback() {
        return canTriggerOrchestrationRollback(getCurrentPrincipal());
    }

    public boolean canUpdateNetworkPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-ORCH-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied network policy modification", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SECURITY_LEAD");
    }

    public boolean canUpdateNetworkPolicies() {
        return canUpdateNetworkPolicies(getCurrentPrincipal());
    }

    // ==========================================
    // MODULE 113: CONTRACT GOVERNANCE & VERIFICATION
    // ==========================================

    public boolean canViewContractDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_ANALYST", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SUPPORT_SECURITY_LEAD", "ROLE_SUPPORT_COMPLIANCE_OFFICER",
                "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SRE", "ROLE_QA_ENGINEER");
    }

    public boolean canViewContractDashboard() {
        return canViewContractDashboard(getCurrentPrincipal());
    }

    public boolean canManageContracts(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CONTRACT-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied contract management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_RELEASE_ENGINEER", "ROLE_SRE");
    }

    public boolean canManageContracts() {
        return canManageContracts(getCurrentPrincipal());
    }

    public boolean canExecuteContractVerification(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CONTRACT-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied contract verification execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SRE", "ROLE_QA_ENGINEER");
    }

    public boolean canExecuteContractVerification() {
        return canExecuteContractVerification(getCurrentPrincipal());
    }

    public boolean canApproveContractBaseline(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CONTRACT-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied contract baseline approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_SRE");
    }

    public boolean canApproveContractBaseline() {
        return canApproveContractBaseline(getCurrentPrincipal());
    }

    // ==========================================
    // MODULE 114: DATA MIGRATION, RECONCILIATION & LEGACY INTEGRATION
    // ==========================================

    public boolean canViewMigrationDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_ANALYST", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SUPPORT_SECURITY_LEAD", "ROLE_SUPPORT_COMPLIANCE_OFFICER",
                "ROLE_RELEASE_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SRE", "ROLE_DATA_ENGINEER");
    }

    public boolean canViewMigrationDashboard() {
        return canViewMigrationDashboard(getCurrentPrincipal());
    }

    public boolean canManageMigrations(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-MIG-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied migration management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DATA_ENGINEER", "ROLE_SRE");
    }

    public boolean canManageMigrations() {
        return canManageMigrations(getCurrentPrincipal());
    }

    public boolean canExecuteMigration(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-MIG-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied migration execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DATA_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_SRE");
    }

    public boolean canExecuteMigration() {
        return canExecuteMigration(getCurrentPrincipal());
    }

    public boolean canApproveCutover(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-MIG-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied cutover approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_SRE");
    }

    public boolean canApproveCutover() {
        return canApproveCutover(getCurrentPrincipal());
    }

    // ==========================================
    // MODULE 115: DEPLOYMENT SAFETY, ROLLBACK & RELEASE GOVERNANCE
    // ==========================================

    public boolean canViewReleaseDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SRE", "ROLE_RELEASE_MANAGER");
    }

    public boolean canViewReleaseDashboard() {
        return canViewReleaseDashboard(getCurrentPrincipal());
    }

    public boolean canManageReleases(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-REL-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied release management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_SRE", "ROLE_RELEASE_MANAGER");
    }

    public boolean canManageReleases() {
        return canManageReleases(getCurrentPrincipal());
    }

    public boolean canApproveRelease(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-REL-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied release approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_SRE", "ROLE_RELEASE_MANAGER");
    }

    public boolean canApproveRelease() {
        return canApproveRelease(getCurrentPrincipal());
    }

    public boolean canExecuteDeployment(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-REL-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied deployment execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_SRE", "ROLE_RELEASE_MANAGER");
    }

    public boolean canExecuteDeployment() {
        return canExecuteDeployment(getCurrentPrincipal());
    }

    public boolean canTriggerReleaseRollback(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-REL-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied release rollback", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PLATFORM_ENGINEER", "ROLE_SRE", "ROLE_RELEASE_MANAGER");
    }

    public boolean canTriggerReleaseRollback() {
        return canTriggerReleaseRollback(getCurrentPrincipal());
    }

    // ==========================================
    // MODULE 116: COMPLETE ROLE-BY-ROLE SUPPORT WORKFLOW VERIFICATION
    // ==========================================

    public boolean canViewWorkflowVerificationDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_DEVOPS_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_SRE", "ROLE_QA_ENGINEER",
                "ROLE_CUSTOMER_SUCCESS_MANAGER", "ROLE_BILLING_SUPPORT_SPECIALIST");
    }

    public boolean canViewWorkflowVerificationDashboard() {
        return canViewWorkflowVerificationDashboard(getCurrentPrincipal());
    }

    public boolean canExecuteWorkflowVerification(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-WFV-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied workflow verification execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SRE", "ROLE_QA_ENGINEER",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canExecuteWorkflowVerification() {
        return canExecuteWorkflowVerification(getCurrentPrincipal());
    }

    public boolean canManageWorkflowMatrix(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-WFV-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied role matrix management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SRE");
    }

    public boolean canManageWorkflowMatrix() {
        return canManageWorkflowMatrix(getCurrentPrincipal());
    }

    // =========================================================================
    // MODULE 117: END-TO-END INTEGRATION TESTING & BOUNDARY VERIFICATION
    // =========================================================================

    public boolean canViewIntegrationDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SRE", "ROLE_QA_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canViewIntegrationDashboard() {
        return canViewIntegrationDashboard(getCurrentPrincipal());
    }

    public boolean canExecuteIntegrationTests(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-INT-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied test execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SRE", "ROLE_QA_ENGINEER",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canExecuteIntegrationTests() {
        return canExecuteIntegrationTests(getCurrentPrincipal());
    }

    public boolean canManageIntegrationSuites(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-INT-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied suite management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SRE");
    }

    public boolean canManageIntegrationSuites() {
        return canManageIntegrationSuites(getCurrentPrincipal());
    }

    // =========================================================================
    // MODULE 118: SECURITY, PERFORMANCE, RELIABILITY & RECOVERY ACCEPTANCE
    // =========================================================================

    public boolean canViewAcceptanceDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SRE", "ROLE_QA_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canViewAcceptanceDashboard() {
        return canViewAcceptanceDashboard(getCurrentPrincipal());
    }

    public boolean canExecuteAcceptanceTesting(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-ACC-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied acceptance testing execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SRE", "ROLE_QA_ENGINEER",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canExecuteAcceptanceTesting() {
        return canExecuteAcceptanceTesting(getCurrentPrincipal());
    }

    public boolean canManageAcceptanceCampaigns(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-ACC-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied acceptance campaign management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SRE");
    }

    public boolean canManageAcceptanceCampaigns() {
        return canManageAcceptanceCampaigns(getCurrentPrincipal());
    }

    // =========================================================================
    // MODULE 119: ENTERPRISE LOAD TESTING, CHAOS & DISASTER RECOVERY
    // =========================================================================

    public boolean canViewLoadRecoveryDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SRE", "ROLE_QA_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canViewLoadRecoveryDashboard() {
        return canViewLoadRecoveryDashboard(getCurrentPrincipal());
    }

    public boolean canExecuteLoadRecoveryExperiments(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-LDR-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied load-recovery execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SRE", "ROLE_QA_ENGINEER",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canExecuteLoadRecoveryExperiments() {
        return canExecuteLoadRecoveryExperiments(getCurrentPrincipal());
    }

    public boolean canManageLoadRecovery(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-LDR-07: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied load-recovery management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SRE");
    }

    public boolean canManageLoadRecovery() {
        return canManageLoadRecovery(getCurrentPrincipal());
    }

    // =========================================================================
    // MODULE 120: FINAL ENTERPRISE PRODUCTION ACCEPTANCE & ROADMAP CLOSURE
    // =========================================================================

    public boolean canViewRoadmapClosureDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_SPECIALIST", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SRE", "ROLE_QA_ENGINEER", "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canViewRoadmapClosureDashboard() {
        return canViewRoadmapClosureDashboard(getCurrentPrincipal());
    }

    public boolean canExecuteReleaseGateChecks(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CLS-03: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied release gate execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_TEAM_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SRE", "ROLE_QA_ENGINEER",
                "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER");
    }

    public boolean canExecuteReleaseGateChecks() {
        return canExecuteReleaseGateChecks(getCurrentPrincipal());
    }

    public boolean canAuthorizeReleaseDecision(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CLS-03: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied release decision authorization", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canAuthorizeReleaseDecision() {
        return canAuthorizeReleaseDecision(getCurrentPrincipal());
    }

    public boolean canCertifyRoadmapClosure(UserPrincipal principal) {
        if (principal == null) return false;
        // INV-CLS-03: Auditor Zero-Mutation Guard
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied roadmap closure certification", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN");
    }

    public boolean canCertifyRoadmapClosure() {
        return canCertifyRoadmapClosure(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 121: Enterprise Tenant Isolation & Cross-Company Security
    // =========================================================================

    public boolean canViewTenantSecurityDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", 
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR", "ROLE_TENANT_ADMIN");
    }

    public boolean canViewTenantSecurityDashboard() {
        return canViewTenantSecurityDashboard(getCurrentPrincipal());
    }

    public boolean canManageTenantSecurity(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied tenant security management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_TENANT_ADMIN");
    }

    public boolean canManageTenantSecurity() {
        return canManageTenantSecurity(getCurrentPrincipal());
    }

    public boolean canAuthorizeCrossCompanyAccess(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied cross-company authorization grant", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canAuthorizeCrossCompanyAccess() {
        return canAuthorizeCrossCompanyAccess(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 122: Advanced Identity Security, Privileged Access & PAM
    // =========================================================================

    public boolean canViewIamSecurityDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewIamSecurityDashboard() {
        return canViewIamSecurityDashboard(getCurrentPrincipal());
    }

    public boolean canManagePrivilegedAccess(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied privileged access management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManagePrivilegedAccess() {
        return canManagePrivilegedAccess(getCurrentPrincipal());
    }

    public boolean canApprovePrivilegedAccess(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied privileged access approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canApprovePrivilegedAccess() {
        return canApprovePrivilegedAccess(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 123: Secrets Management, Credential Rotation & Configuration Security
    // =========================================================================

    public boolean canViewSecretsDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SRE", "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_SECURITY_ENGINEER");
    }

    public boolean canViewSecretsDashboard() {
        return canViewSecretsDashboard(getCurrentPrincipal());
    }

    public boolean canManageSecrets(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied secrets management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SRE", "ROLE_PLATFORM_ENGINEER", "ROLE_SECURITY_ENGINEER");
    }

    public boolean canManageSecrets() {
        return canManageSecrets(getCurrentPrincipal());
    }

    public boolean canRotateCredentials(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied credential rotation", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SRE", "ROLE_SECURITY_ENGINEER");
    }

    public boolean canRotateCredentials() {
        return canRotateCredentials(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 124: Software Supply-Chain Security & Dependency Vulnerability Management
    // =========================================================================

    public boolean canViewSupplyChainDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_SRE", "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_SECURITY_ENGINEER");
    }

    public boolean canViewSupplyChainDashboard() {
        return canViewSupplyChainDashboard(getCurrentPrincipal());
    }

    public boolean canManageSupplyChainSecurity(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied supply chain management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SRE", "ROLE_PLATFORM_ENGINEER", "ROLE_DEVOPS_ENGINEER", "ROLE_SECURITY_ENGINEER");
    }

    public boolean canManageSupplyChainSecurity() {
        return canManageSupplyChainSecurity(getCurrentPrincipal());
    }

    public boolean canApproveVulnerabilityException(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied exception approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canApproveVulnerabilityException() {
        return canApproveVulnerabilityException(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 125: Enterprise Data Privacy, Retention, Deletion & Anonymization
    // =========================================================================

    public boolean canViewPrivacyDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_SECURITY_OFFICER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_PRIVACY_OFFICER", "ROLE_DPO", "ROLE_SECURITY_ENGINEER");
    }

    public boolean canViewPrivacyDashboard() {
        return canViewPrivacyDashboard(getCurrentPrincipal());
    }

    public boolean canManagePrivacyPolicies(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied privacy policy management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PRIVACY_OFFICER", "ROLE_DPO");
    }

    public boolean canManagePrivacyPolicies() {
        return canManagePrivacyPolicies(getCurrentPrincipal());
    }

    public boolean canProcessPrivacyRequests(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied privacy request processing", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_PRIVACY_OFFICER", "ROLE_DPO");
    }

    public boolean canProcessPrivacyRequests() {
        return canProcessPrivacyRequests(getCurrentPrincipal());
    }

    public boolean canManageRetentionHolds(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied retention hold management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_LEGAL_COUNSEL", "ROLE_PRIVACY_OFFICER", "ROLE_SECURITY_ENGINEER");
    }

    public boolean canManageRetentionHolds() {
        return canManageRetentionHolds(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 126: Regulatory Compliance Verification & Automated Evidence
    // =========================================================================

    public boolean canViewComplianceDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_SECURITY_OFFICER", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_COMPLIANCE_OFFICER", "ROLE_GRC_ANALYST", "ROLE_SECURITY_ENGINEER");
    }

    public boolean canViewComplianceDashboard() {
        return canViewComplianceDashboard(getCurrentPrincipal());
    }

    public boolean canManageComplianceFrameworks(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied compliance framework management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_COMPLIANCE_OFFICER");
    }

    public boolean canManageComplianceFrameworks() {
        return canManageComplianceFrameworks(getCurrentPrincipal());
    }

    public boolean canExecuteComplianceAssessment(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied assessment execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_COMPLIANCE_OFFICER", "ROLE_SECURITY_ENGINEER", "ROLE_SRE");
    }

    public boolean canExecuteComplianceAssessment() {
        return canExecuteComplianceAssessment(getCurrentPrincipal());
    }

    public boolean canManageComplianceExceptions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied compliance exception management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canManageComplianceExceptions() {
        return canManageComplianceExceptions(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 127: Security Incident Response, Threat Investigation & Breach Management
    // =========================================================================

    public boolean canViewIncidentDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_LEAD", "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_AGENT",
                "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_COMPANY_ADMIN", "ROLE_USER");
    }

    public boolean canViewIncidentDashboard() {
        return canViewIncidentDashboard(getCurrentPrincipal());
    }

    public boolean canExecuteContainmentActions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied containment execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_COMPANY_ADMIN");
    }

    public boolean canExecuteContainmentActions() {
        return canExecuteContainmentActions(getCurrentPrincipal());
    }

    public boolean canManageBreachAssessments(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied breach assessment modification", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageBreachAssessments() {
        return canManageBreachAssessments(getCurrentPrincipal());
    }

    public boolean canApproveIncidentNotifications(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied breach notification approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canApproveIncidentNotifications() {
        return canApproveIncidentNotifications(getCurrentPrincipal());
    }

    public boolean canCloseSecurityIncidents(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied incident closure", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canCloseSecurityIncidents() {
        return canCloseSecurityIncidents(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 128: Financial Transaction Integrity, Idempotency & Reconciliation
    // =========================================================================

    public boolean canViewFinancialDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_FINANCIAL_ADMIN", "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewFinancialDashboard() {
        return canViewFinancialDashboard(getCurrentPrincipal());
    }

    public boolean canManageFinancialTransactions(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied financial transaction management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_FINANCIAL_ADMIN");
    }

    public boolean canManageFinancialTransactions() {
        return canManageFinancialTransactions(getCurrentPrincipal());
    }

    public boolean canApproveRefunds(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied refund approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_FINANCIAL_ADMIN");
    }

    public boolean canApproveRefunds() {
        return canApproveRefunds(getCurrentPrincipal());
    }

    public boolean canExecuteFinancialReconciliation(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied financial reconciliation execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_FINANCIAL_ADMIN");
    }

    public boolean canExecuteFinancialReconciliation() {
        return canExecuteFinancialReconciliation(getCurrentPrincipal());
    }

    public boolean canExecuteReconciliation(UserPrincipal principal) {
        return canExecuteFinancialReconciliation(principal);
    }

    // =========================================================================
    // Module 129: Reliable Event Processing, Background Job Recovery & Duplicate Prevention
    // =========================================================================

    public boolean canViewProcessingDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewProcessingDashboard() {
        return canViewProcessingDashboard(getCurrentPrincipal());
    }

    public boolean canManageBackgroundJobs(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied background job management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageBackgroundJobs() {
        return canManageBackgroundJobs(getCurrentPrincipal());
    }

    public boolean canReplayDeadLetter(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied dead-letter replay", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canReplayDeadLetter() {
        return canReplayDeadLetter(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 130: Enterprise Business Continuity, Recovery Objectives & Disaster Recovery
    // =========================================================================

    public boolean canViewContinuityDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewContinuityDashboard() {
        return canViewContinuityDashboard(getCurrentPrincipal());
    }

    public boolean canApproveRecoveryObjective(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied recovery objective approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canApproveRecoveryObjective() {
        return canApproveRecoveryObjective(getCurrentPrincipal());
    }

    public boolean canUpdateReadinessCheck(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied readiness check update", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canUpdateReadinessCheck() {
        return canUpdateReadinessCheck(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 131: Enterprise Accessibility Compliance & Inclusive UX Verification
    // =========================================================================

    public boolean canViewAccessibilityDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewAccessibilityDashboard() {
        return canViewAccessibilityDashboard(getCurrentPrincipal());
    }

    public boolean canRunAccessibilityAudit(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied accessibility scan execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canRunAccessibilityAudit() {
        return canRunAccessibilityAudit(getCurrentPrincipal());
    }

    public boolean canManageAccessibilityIssues(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied accessibility issue management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageAccessibilityIssues() {
        return canManageAccessibilityIssues(getCurrentPrincipal());
    }

    public boolean canSaveAccessibilityPreference(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied preference change", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_AGENT", "ROLE_USER");
    }

    public boolean canSaveAccessibilityPreference() {
        return canSaveAccessibilityPreference(getCurrentPrincipal());
    }

    // =========================================================================
    // Module 132: Service-Level Objectives, Error Budgets & Intelligent Alerting
    // =========================================================================

    public boolean canViewSloDashboard(UserPrincipal principal) {
        if (principal == null) return false;
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR");
    }

    public boolean canViewSloDashboard() {
        return canViewSloDashboard(getCurrentPrincipal());
    }

    public boolean canManageSloConfiguration(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied SLO configuration mutation", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canManageSloConfiguration() {
        return canManageSloConfiguration(getCurrentPrincipal());
    }

    public boolean canApproveSloTarget(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied SLO approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN");
    }

    public boolean canApproveSloTarget() {
        return canApproveSloTarget(getCurrentPrincipal());
    }

    public boolean canManageSloAlerts(UserPrincipal principal) {
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied alert management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_AGENT");
    }

    public boolean canManageSloAlerts() {
        return canManageSloAlerts(getCurrentPrincipal());
    }

    public boolean canViewCompanySso(Long companyId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return true;
    }

    public boolean canManageCompanySso(Long companyId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied SSO management for company {}", principal.getUsername(), companyId);
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_COMPANY_ADMIN", "ROLE_COMPANY_OWNER");
    }

    public boolean canManageScimCredentials(Long companyId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied SCIM credential management for company {}", principal.getUsername(), companyId);
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_COMPANY_ADMIN", "ROLE_COMPANY_OWNER");
    }

    // Module 134: Enterprise Audit Integrity, Evidence Retention & Compliance Reporting
    public boolean canViewAuditIntegrity() {
        UserPrincipal principal = getCurrentPrincipal();
        return principal != null;
    }

    public boolean canManageAuditRetention() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied audit retention management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN");
    }

    public boolean canGenerateComplianceReports() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied compliance report generation", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_LEAD", "ROLE_COMPLIANCE_OFFICER");
    }

    public boolean canTriggerIntegrityVerification() {
        UserPrincipal principal = getCurrentPrincipal();
        return principal != null;
    }

    public boolean canViewProductionOperations() {
        UserPrincipal principal = getCurrentPrincipal();
        return principal != null;
    }

    public boolean canManageProductionOperations() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied production operations management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_LEAD", "ROLE_SRE", "ROLE_DEVOPS");
    }

    public boolean canApproveReadinessAssessment() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied readiness assessment approval", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SRE_LEAD", "ROLE_RELEASE_MANAGER");
    }

    public boolean canManageRunbooks() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied runbook management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_LEAD", "ROLE_SRE", "ROLE_DEVOPS");
    }

    public boolean canExecuteDrills() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied drill execution", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_LEAD", "ROLE_SRE", "ROLE_DEVOPS");
    }

    public boolean canManageOpsExceptions() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied ops exception management", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SRE_LEAD", "ROLE_RELEASE_MANAGER");
    }

    // =========================================================================
    // Module 136: AI-Assisted Support Resolution & Intelligent Case Copilot
    // =========================================================================

    public boolean canUseCaseCopilot(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (!isAnySupportRole(principal)) {
            log.warn("Customer/Non-support user [{}] denied Case Copilot access on {}", principal.getUsername(), ticketReference);
            return false;
        }
        return canAccessTicket(ticketReference);
    }

    public boolean canGenerateCopilotArtifacts(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied Copilot artifact generation on {}", principal.getUsername(), ticketReference);
            return false;
        }
        if (!isAnySupportRole(principal)) {
            return false;
        }
        return canAccessTicket(ticketReference);
    }

    public boolean canApproveCopilotDraft(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied Copilot draft approval on {}", principal.getUsername(), ticketReference);
            return false;
        }
        if (!isAnySupportRole(principal)) {
            return false;
        }
        return canAccessTicket(ticketReference);
    }

    public boolean canViewCopilotMetrics() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }

    // =========================================================================
    // MODULE 137: CUSTOMER SELF-SERVICE PORTAL, KNOWLEDGE BASE & TROUBLESHOOTING
    // =========================================================================

    public boolean canUseSelfServicePortal() {
        return true; // Visibility, role, and company scope enforced per resource in CustomerSelfServicePortalService
    }

    public boolean canSubmitSelfServiceMutation() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied self-service portal mutation", principal.getUsername());
            return false;
        }
        return true;
    }

    public boolean canManageSelfServiceContent() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied self-service content governance mutation", principal.getUsername());
            return false;
        }
        return hasGlobalRole(principal,
                "ROLE_SUPER_ADMIN",
                "ROLE_ADMIN",
                "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_MANAGER",
                "ROLE_KNOWLEDGE_MANAGER");
    }

    public boolean canViewSelfServiceEffectiveness() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal) || hasGlobalRole(principal, "ROLE_KNOWLEDGE_MANAGER");
    }

    // =========================================================================
    // MODULE 138: OMNICHANNEL SUPPORT COMMUNICATION & CONVERSATION CONTINUITY
    // =========================================================================

    public boolean canAccessOmnichannelConversation(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return canAccessTicket(ticketReference);
    }

    public boolean canSendOmnichannelMessage(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied sending omnichannel message on {}", principal.getUsername(), ticketReference);
            return false;
        }
        return canAccessTicket(ticketReference);
    }

    public boolean canInitiateChannelHandoff(String ticketReference) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied channel handoff on {}", principal.getUsername(), ticketReference);
            return false;
        }
        if (!isAnySupportRole(principal)) {
            return false;
        }
        return canAccessTicket(ticketReference);
    }

    public boolean canManageOmnichannelDelivery() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied omnichannel delivery retry/reconciliation", principal.getUsername());
            return false;
        }
        return isAnySupportRole(principal);
    }

    public boolean canUpdateOmnichannelPreferences() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied updating omnichannel preferences", principal.getUsername());
            return false;
        }
        return true;
    }

    public boolean canViewOmnichannelMetrics() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return isAnySupportRole(principal);
    }

    // =========================================================================
    // MODULE 140: SUPPORT ANALYTICS, BI & EXECUTIVE PERFORMANCE DASHBOARDS
    // =========================================================================

    public boolean canAccessSupportBiDashboard(String dashboardRole, String requestedCompanyId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_DIRECTOR", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")) {
            return true;
        }
        boolean hasDashboardRole = hasGlobalRole(principal,
                "ROLE_COMPANY_OWNER", "ROLE_COMPANY_ADMIN",
                "ROLE_SUPPORT_MANAGER", "ROLE_SUPPORT_TEAM_LEAD",
                "ROLE_SUPPORT_AGENT", "ROLE_SUPPORT_SPECIALIST");
        if (!hasDashboardRole && !isAnySupportRole(principal)) {
            return false;
        }
        if (requestedCompanyId != null && !requestedCompanyId.isBlank()) {
            String userScope = resolveUserCompanyScope(principal.getId());
            if (userScope != null && !"GLOBAL".equalsIgnoreCase(userScope)
                    && !userScope.equalsIgnoreCase(requestedCompanyId.trim())) {
                log.warn("Module 140 cross-tenant dashboard request denied for user {} (scope={} vs requested={})",
                        principal.getId(), userScope, requestedCompanyId);
                return false;
            }
        }
        return true;
    }

    public boolean canExportSupportBiAnalytics(String requestedCompanyId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied creating persistent BI export job", principal.getUsername());
            return false;
        }
        return canAccessSupportBiDashboard("COMPANY_OWNER_ADMIN", requestedCompanyId);
    }

    public boolean canViewSupportBiAuditLedger(String requestedCompanyId) {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal == null) return false;
        return hasGlobalRole(principal, "ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_SUPPORT_ADMIN",
                "ROLE_SUPPORT_DIRECTOR", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR",
                "ROLE_COMPANY_OWNER", "ROLE_COMPANY_ADMIN", "ROLE_SUPPORT_MANAGER");
    }

    private boolean isAuditorPrincipal(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        if (!hasAuditor) return false;
        boolean hasAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SYSTEM_ADMIN"));
        return !hasAdmin;
    }

    private boolean hasGlobalRole(UserPrincipal principal, String... roles) {
        if (principal == null || principal.getAuthorities() == null) {
            return false;
        }
        for (String role : roles) {
            boolean matched = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals(role));
            if (matched) {
                return true;
            }
        }
        boolean isSystemAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SYSTEM_ADMIN"));
        if (isSystemAdmin) {
            for (String role : roles) {
                if ("ROLE_SUPER_ADMIN".equals(role) || "ROLE_ADMIN".equals(role) || "ROLE_SYSTEM_ADMIN".equals(role)
                        || "ROLE_SUPPORT_ADMIN".equals(role) || "ROLE_SUPPORT_MANAGER".equals(role)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Configuration
    public static class SupportSecurityEvaluatorAliasConfig {
        @Bean("supportSecurityEvaluator")
        public SupportSecurityEvaluator supportSecurityEvaluator(SupportSecurityEvaluator supportSecurity) {
            return supportSecurity;
        }
    }
}
