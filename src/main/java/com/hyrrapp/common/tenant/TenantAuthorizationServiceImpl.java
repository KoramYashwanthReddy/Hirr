package com.hyrrapp.common.tenant;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.repository.UserPreferenceRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantAuthorizationServiceImpl implements TenantAuthorizationService {

    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final TenantSecurityAuditLogger auditLogger;

    @Autowired(required = false)
    private UserPreferenceRepository userPreferenceRepository;

    private static final Pattern COMPANY_PATH_PATTERN = Pattern.compile(
            "^/api/(?:v1/)?(?:company|companies|recruiter/company|hiring-manager/company|billing/company|referrals/(?:company|companies|tenant|tenants)|admin/referral/tenant)/([0-9]+)(?:/|$)");

    @Override
    @Transactional(readOnly = true)
    public TenantContextDescriptor resolveAndValidateTenant(UserPrincipal principal, HttpServletRequest request) {
        if (principal == null) {
            return null;
        }

        Long explicitTenantId = extractExplicitTenantId(request);

        if (explicitTenantId != null) {
            return validateAndBuildDescriptor(principal, explicitTenantId, true, request);
        }

        // Fallback: Resolve user's preferred active company or primary active membership
        Long preferredCompanyId = null;
        if (userPreferenceRepository != null) {
            preferredCompanyId = userPreferenceRepository.findByUserId(principal.getId())
                    .map(UserPreference::getActiveCompanyId)
                    .orElse(null);
        }

        List<CompanyMember> activeMemberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (preferredCompanyId != null) {
            final Long targetId = preferredCompanyId;
            boolean belongsToPreferred = activeMemberships.stream()
                    .anyMatch(m -> m.getCompany() != null && targetId.equals(m.getCompany().getId()));
            if (belongsToPreferred) {
                return validateAndBuildDescriptor(principal, preferredCompanyId, false, request);
            }
        }

        if (activeMemberships.size() > 1) {
            throw new BadRequestException("Explicit tenant selection is required for multiple active memberships");
        }
        if (activeMemberships.size() == 1) {
            CompanyMember primary = activeMemberships.get(0);
            return validateAndBuildDescriptor(principal, primary.getCompany().getId(), false, request);
        }

        // If user is platform ADMIN or SUPER_ADMIN without specific membership, allow global context
        if (isGlobalAdmin(principal)) {
            return TenantContextDescriptor.builder()
                    .tenantId(null)
                    .tenantName("Global Platform Administrator")
                    .userId(principal.getId())
                    .userEmail(principal.getUsername())
                    .tenantRole(null)
                    .globalAdmin(true)
                    .explicitTenantRequest(false)
                    .build();
        }

        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public TenantContextDescriptor resolveAndValidateTenant(UserPrincipal principal, Long requestedTenantId) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required to resolve tenant context");
        }
        if (requestedTenantId == null) {
            throw new BadRequestException("Tenant identifier is required");
        }
        return validateAndBuildDescriptor(principal, requestedTenantId, true, null);
    }

    @Override
    @Transactional(readOnly = true)
    public void validateTenantAccess(Long tenantId, UserPrincipal principal) {
        resolveAndValidateTenant(principal, tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public void requireTenantRole(Long tenantId, UserPrincipal principal, CompanyRole... allowedRoles) {
        TenantContextDescriptor descriptor = resolveAndValidateTenant(principal, tenantId);
        if (descriptor.getTenantRole() == null || allowedRoles == null || allowedRoles.length == 0) {
            throw new AccessDeniedException("Insufficient tenant permissions in company ID " + tenantId);
        }
        boolean hasRole = Arrays.stream(allowedRoles).anyMatch(r -> r == descriptor.getTenantRole());
        if (!hasRole) {
            throw new AccessDeniedException("Access denied: Role " + descriptor.getTenantRole() +
                    " does not have required permissions for this operation in company ID " + tenantId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUserAuthorizedForTenant(Long userId, Long tenantId) {
        if (userId == null || tenantId == null) return false;
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || !user.isEnabled()) return false;
        Company company = companyRepository.findById(tenantId).orElse(null);
        if (company == null || Boolean.TRUE.equals(company.getDeleted())
                || !isEligibleCompanyStatus(company.getStatus())) return false;
        return companyMemberRepository.findByCompanyIdAndUserId(tenantId, userId)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
    }

    private TenantContextDescriptor validateAndBuildDescriptor(
            UserPrincipal principal,
            Long tenantId,
            boolean isExplicit,
            HttpServletRequest request) {

        if (tenantId == null || tenantId <= 0) throw new BadRequestException("A positive tenant identifier is required");
        if (principal.getId() == null || !principal.isEnabled() || !principal.isAccountNonLocked()
                || !principal.isAccountNonExpired() || !principal.isCredentialsNonExpired()) {
            throw new UnauthorizedException("Eligible authentication is required for tenant access");
        }

        Company company = companyRepository.findById(tenantId)
                .orElseThrow(() -> {
                    auditLogger.logTenantEvent(
                            TenantSecurityAuditLogger.EventType.TENANT_ACCESS_DENIED,
                            tenantId,
                            principal.getUsername(),
                            TenantSecurityAuditLogger.Outcome.DENIED,
                            "Tenant company ID not found in database",
                            request
                    );
                    return new UnauthorizedException("Access denied: Tenant company ID " + tenantId + " does not exist");
                });

        if (Boolean.TRUE.equals(company.getDeleted()) || !isEligibleCompanyStatus(company.getStatus())) {
            auditLogger.logTenantEvent(
                    TenantSecurityAuditLogger.EventType.TENANT_ACCESS_DENIED,
                    tenantId,
                    principal.getUsername(),
                    TenantSecurityAuditLogger.Outcome.DENIED,
                    "Tenant company is inactive, suspended, or deleted",
                    request
            );
            throw new UnauthorizedException("Access denied: Company " + company.getName() + " is currently inactive or suspended");
        }

        // Authoritative membership and active status check
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(tenantId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> {
                    auditLogger.logTenantEvent(
                            TenantSecurityAuditLogger.EventType.TENANT_ACCESS_DENIED,
                            tenantId,
                            principal.getUsername(),
                            TenantSecurityAuditLogger.Outcome.DENIED,
                            "User has no active membership in tenant company",
                            request
                    );
                    return new UnauthorizedException("Access denied: You do not have active membership in company ID " + tenantId);
                });

        auditLogger.logTenantEvent(
                TenantSecurityAuditLogger.EventType.TENANT_CONTEXT_RESOLVED,
                tenantId,
                principal.getUsername(),
                TenantSecurityAuditLogger.Outcome.SUCCESS,
                "Tenant context established with role " + member.getRole(),
                request
        );

        return TenantContextDescriptor.builder()
                .tenantId(tenantId)
                .tenantName(company.getName())
                .userId(principal.getId())
                .userEmail(principal.getUsername())
                .tenantRole(member.getRole())
                .globalAdmin(false)
                .explicitTenantRequest(isExplicit)
                .build();
    }

    private Long extractExplicitTenantId(HttpServletRequest request) {
        if (request == null) return null;

        // Every client-supplied tenant selector must agree. Silently choosing one
        // selector when another disagrees creates an authorization ambiguity.
        Long companyHeader = parseHeaderTenant(request, "X-Company-ID");
        Long tenantHeader = parseHeaderTenant(request, "X-Tenant-ID");
        Long companyParameter = parseParameterTenant(request, "companyId");
        Long tenantParameter = parseParameterTenant(request, "tenantId");
        Long explicit = null;
        for (Long candidate : Arrays.asList(companyHeader, tenantHeader, companyParameter, tenantParameter)) {
            if (candidate == null) continue;
            if (explicit != null && !explicit.equals(candidate)) {
                throw new BadRequestException("Conflicting tenant identifiers were supplied");
            }
            explicit = candidate;
        }
        // URI path is another authoritative selector and must agree with headers
        // and parameters when a route contains a company identifier.
        String uri = request.getRequestURI();
        if (StringUtils.hasText(uri)) {
            Matcher matcher = COMPANY_PATH_PATTERN.matcher(uri);
            if (matcher.find()) {
                Long pathTenant = parseTenantId(matcher.group(1));
                if (explicit != null && !explicit.equals(pathTenant)) {
                    throw new BadRequestException("Conflicting tenant identifiers were supplied");
                }
                return pathTenant;
            }
        }

        return explicit;
    }

    private Long parseOptionalTenant(String raw) {
        if (!StringUtils.hasText(raw)) throw new BadRequestException("Tenant identifier is required");
        return parseTenantId(raw.trim());
    }

    private Long parseHeaderTenant(HttpServletRequest request, String name) {
        Enumeration<String> values = request.getHeaders(name);
        if (values == null || !values.hasMoreElements()) return null;
        String value = values.nextElement();
        if (values.hasMoreElements()) throw new BadRequestException("Repeated tenant selector is not allowed");
        return parseOptionalTenant(value);
    }

    private Long parseParameterTenant(HttpServletRequest request, String name) {
        String[] values = request.getParameterValues(name);
        if (values == null) return null;
        if (values.length != 1) throw new BadRequestException("Repeated tenant selector is not allowed");
        return parseOptionalTenant(values[0]);
    }

    private boolean isEligibleCompanyStatus(String status) {
        return "ACTIVE".equalsIgnoreCase(status) || "APPROVED".equalsIgnoreCase(status);
    }

    private Long parseTenantId(String raw) {
        try {
            long tenantId = Long.parseLong(raw);
            if (tenantId <= 0) throw new BadRequestException("A positive tenant identifier is required");
            return tenantId;
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Invalid tenant identifier format");
        }
    }

    private boolean isGlobalAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN) {
            return true;
        }
        return principal.getAuthorities() != null && principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "ROLE_SYSTEM_ADMIN".equals(a.getAuthority()));
    }
}
