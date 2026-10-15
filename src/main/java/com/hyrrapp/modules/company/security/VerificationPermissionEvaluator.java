package com.hyrrapp.modules.company.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.io.Serializable;

/**
 * Custom Spring Security PermissionEvaluator integrating SpEL expressions:
 * hasPermission(targetId, 'Company', 'verification.application.read_own_company')
 * hasPermission(caseId, 'VerificationCase', 'verification.review.create')
 * hasPermission(docId, 'VerificationDocument', 'verification.document.download_authorized')
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VerificationPermissionEvaluator implements PermissionEvaluator {

    private final VerificationSecurityService securityService;

    @Override
    public boolean hasPermission(Authentication authentication, Object targetDomainObject, Object permission) {
        if (authentication == null || permission == null) {
            return false;
        }
        String perm = permission.toString();
        if (targetDomainObject == null) {
            return securityService.hasPermission(perm);
        }
        if (targetDomainObject instanceof Long companyId) {
            return securityService.canAccessCompany(companyId, perm);
        }
        return securityService.hasPermission(perm);
    }

    @Override
    public boolean hasPermission(Authentication authentication, Serializable targetId, String targetType, Object permission) {
        if (authentication == null || permission == null || targetType == null) {
            return false;
        }
        String perm = permission.toString();
        if (targetId == null) {
            return securityService.hasPermission(perm);
        }

        try {
            Long numericId = targetId instanceof Long ? (Long) targetId : Long.parseLong(targetId.toString());

            return switch (targetType.toUpperCase()) {
                case "COMPANY" -> securityService.canAccessCompany(numericId, perm);
                case "VERIFICATIONCASE", "CASE" -> securityService.canAccessCase(numericId, perm);
                case "VERIFICATIONDOCUMENT", "DOCUMENT" -> securityService.canAccessDocument(numericId, perm);
                case "CONVERSATION" -> securityService.canAccessConversation(numericId);
                default -> securityService.hasPermission(perm);
            };
        } catch (NumberFormatException e) {
            log.warn("Invalid numeric ID passed to permission evaluator: {}", targetId);
            return false;
        }
    }
}
