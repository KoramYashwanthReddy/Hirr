package com.hyrrapp.modules.support.ticket.security;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

/** Resolves a persisted ticket actor without inventing a fallback identity. */
public final class TicketActorResolver {

    private TicketActorResolver() {
    }

    public static User requireUser(Authentication authentication, UserRepository userRepository) {
        if (userRepository == null) {
            throw new AccessDeniedException("Persisted user identity could not be verified");
        }
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getPrincipal() == null
                || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new AccessDeniedException("An authenticated user is required for ticket operations");
        }

        User user;
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.getId() == null) {
                throw new AccessDeniedException("Authenticated identity has no persisted user ID");
            }
            user = userRepository.findById(principal.getId()).orElse(null);
        } else {
            String email = authentication.getName();
            user = email == null || email.isBlank() ? null : userRepository.findByEmail(email).orElse(null);
        }
        if (user == null || user.getId() == null || user.getEmail() == null || user.getEmail().isBlank()) {
            throw new AccessDeniedException("Authenticated identity is not linked to a persisted user");
        }
        return user;
    }
}
