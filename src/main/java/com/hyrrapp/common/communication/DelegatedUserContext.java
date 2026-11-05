package com.hyrrapp.common.communication;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * ThreadLocal context holder capturing validated end-user identity forwarded across
 * internal service boundaries by an authenticated caller (e.g., API gateway or orchestrator).
 *
 * <p>CRITICAL ARCHITECTURAL GUARANTEE (Module 11 / AC-08 / AC-09):
 * Service identity (the caller workload) is strictly segregated from end-user identity.
 * An authenticated internal service principal ({@link InternalServiceAuthenticationToken})
 * proves caller workload authenticity. {@link DelegatedUserContext} holds the optional
 * end-user subject context when an internal operation is performed on behalf of an authenticated user.</p>
 */
@Getter
@Builder
@ToString
public class DelegatedUserContext {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_AUTHENTICATED_USER = "X-Authenticated-User";
    public static final String HEADER_USER_ROLES = "X-User-Roles";
    public static final String HEADER_TENANT_ID = "X-Tenant-ID";

    private static final ThreadLocal<DelegatedUserContext> CURRENT_USER = new ThreadLocal<>();

    private final Long userId;
    private final String username;
    private final String tenantId;
    @Builder.Default
    private final List<String> roles = Collections.emptyList();

    public static void set(DelegatedUserContext context) {
        if (context != null) {
            CURRENT_USER.set(context);
        } else {
            CURRENT_USER.remove();
        }
    }

    public static DelegatedUserContext get() {
        return CURRENT_USER.get();
    }

    public static void clear() {
        CURRENT_USER.remove();
    }

    public static boolean hasDelegatedUser() {
        return CURRENT_USER.get() != null;
    }

    /**
     * Parses delegated user headers if present on an incoming authenticated request.
     */
    public static DelegatedUserContext fromHeaders(String userIdHeader, String usernameHeader, String rolesHeader, String tenantIdHeader) {
        if (!StringUtils.hasText(userIdHeader) && !StringUtils.hasText(usernameHeader)) {
            return null;
        }

        Long parsedUserId = null;
        if (StringUtils.hasText(userIdHeader)) {
            try {
                parsedUserId = Long.parseLong(userIdHeader.trim());
            } catch (NumberFormatException ignored) {
                // Ignore invalid user ID format
            }
        }

        String username = StringUtils.hasText(usernameHeader) ? usernameHeader.trim() : null;
        String tenantId = StringUtils.hasText(tenantIdHeader) ? tenantIdHeader.trim() : null;

        List<String> rolesList = Collections.emptyList();
        if (StringUtils.hasText(rolesHeader)) {
            rolesList = List.of(rolesHeader.split(","))
                    .stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        }

        return DelegatedUserContext.builder()
                .userId(parsedUserId)
                .username(username)
                .tenantId(tenantId)
                .roles(rolesList)
                .build();
    }
}

