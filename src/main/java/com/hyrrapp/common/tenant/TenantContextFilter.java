package com.hyrrapp.common.tenant;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Spring Security filter that resolves, validates, and manages the lifecycle of the
 * verified tenant context across incoming HTTP request threads.
 *
 * Guarantees zero ThreadLocal context leakage via try-finally cleanup blocks.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantContextFilter extends OncePerRequestFilter {

    private static final Set<String> COMPANY_AUTHORITIES = Arrays.stream(CompanyRole.values())
            .map(role -> "ROLE_" + role.name())
            .collect(Collectors.toUnmodifiableSet());

    private final TenantAuthorizationService tenantAuthorizationService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        String uri = request.getRequestURI();
        return uri.startsWith("/assets/") ||
               uri.startsWith("/landing/") ||
               uri.startsWith("/css/") ||
               uri.startsWith("/js/") ||
               uri.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        // Defensive reset before reading request state. The finally block below
        // handles normal lifecycle cleanup; this protects the boundary even if a
        // previous filter or an async hand-off left stale MDC/ThreadLocal state.
        TenantContextHolder.clear();
        MDC.remove("tenantId");

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        TenantContextDescriptor verifiedTenant = null;
        Authentication scopedAuthentication = null;

        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserPrincipal principal
                && isStrictTenantScopedRequest(request)) {
            try {
                TenantContextDescriptor descriptor = tenantAuthorizationService.resolveAndValidateTenant(principal, request);
                if (descriptor == null || descriptor.getTenantId() == null) {
                    throw new org.springframework.security.access.AccessDeniedException("Verified tenant context is required");
                }
                verifiedTenant = descriptor;
                TenantContextHolder.setContext(descriptor);
                MDC.put("tenantId", String.valueOf(descriptor.getTenantId()));
            } catch (Exception ex) {
                // If the request was explicitly targeted at a tenant-scoped endpoint or explicitly supplied a tenant and failed authorization,
                // reject immediately to prevent cross-tenant data leakage or spoofing.
                if (isStrictTenantScopedRequest(request)) {
                    TenantContextHolder.clear();
                    MDC.remove("tenantId");
                    log.warn("Blocked tenant request for principal ID {} ({})", principal.getId(), ex.getClass().getSimpleName());
                    int status = (ex instanceof BadRequestException)
                            ? HttpStatus.BAD_REQUEST.value()
                            : HttpStatus.FORBIDDEN.value();
                    response.setStatus(status);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding("UTF-8");
                    // Never reflect exception text. It may contain tenant names,
                    // internal identifiers, or control characters and is not a
                    // stable public API contract.
                    String safeMessage = (ex instanceof BadRequestException)
                            ? "Invalid tenant selection"
                            : "Access denied: Unauthorized tenant access";
                    response.setHeader("Cache-Control", "no-store");
                    response.getWriter().write("{\"success\":false,\"message\":\"" + safeMessage + "\"}");
                    return;
                }
            }
        }

        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof UserPrincipal principal) {
            // Company authorities are never valid without a verified company on this
            // request. This also covers API paths outside the strict tenant path list.
            List<GrantedAuthority> scopedAuthorities = new ArrayList<>();
            for (GrantedAuthority authority : auth.getAuthorities()) {
                if (!COMPANY_AUTHORITIES.contains(authority.getAuthority())) {
                    scopedAuthorities.add(authority);
                }
            }
            if (verifiedTenant != null && verifiedTenant.getTenantRole() != null) {
                scopedAuthorities.add(new SimpleGrantedAuthority("ROLE_" + verifiedTenant.getTenantRole().name()));
            }
            UserPrincipal scopedPrincipal = principal.withAuthorities(scopedAuthorities);
            UsernamePasswordAuthenticationToken scopedAuth = new UsernamePasswordAuthenticationToken(
                    scopedPrincipal, null, scopedAuthorities);
            scopedAuth.setDetails(auth.getDetails());
            SecurityContextHolder.getContext().setAuthentication(scopedAuth);
            scopedAuthentication = scopedAuth;
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            if (scopedAuthentication != null
                    && SecurityContextHolder.getContext().getAuthentication() == scopedAuthentication) {
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
            TenantContextHolder.clear();
            MDC.remove("tenantId");
        }
    }

    private boolean isStrictTenantScopedRequest(HttpServletRequest request) {
        if (request == null) return false;
        String uri = request.getRequestURI();
        if (uri != null && (uri.startsWith("/api/company-verification/") || uri.startsWith("/api/v1/company-verification/"))) {
            return false;
        }
        if (request.getParameterMap().containsKey("companyId") ||
                request.getParameterMap().containsKey("tenantId") ||
                request.getHeader("X-Company-ID") != null ||
                request.getHeader("X-Tenant-ID") != null) {
            return true;
        }
        return isStrictTenantScopedPath(request.getRequestURI());
    }

    private boolean isStrictTenantScopedPath(String uri) {
        if (uri == null) return false;
        if (uri.startsWith("/api/company/public/") || uri.startsWith("/api/companies/public/")
                || uri.startsWith("/api/company/register") || uri.startsWith("/api/company/invitations/")
                || uri.equals("/api/company/my-memberships") || uri.equals("/api/company/active-context")
                || uri.equals("/api/company-verification/status") || uri.equals("/api/v1/company-verification/status")) {
            return false;
        }
        return uri.startsWith("/api/recruiter/") ||
               uri.matches("/api/(?:v1/)?companies/[0-9]+(?:/.*)?") ||
               uri.startsWith("/api/recruitment/") ||
               uri.startsWith("/api/v1/recruitment/") ||
               uri.startsWith("/api/hiring-manager/") ||
               uri.startsWith("/api/interviewer/") ||
               uri.startsWith("/api/company/") ||
               uri.startsWith("/api/v1/company/") ||
               uri.startsWith("/api/v1/billing/company/") ||
               uri.startsWith("/api/billing/company/") ||
               uri.startsWith("/api/v1/referrals/company/") ||
               uri.startsWith("/api/v1/referrals/tenant/") ||
               uri.startsWith("/api/v1/admin/referral/tenant/");
    }
}
