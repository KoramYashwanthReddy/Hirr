package com.hyrrapp.modules.support.reply.placeholder;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;

import java.util.List;
import java.util.Set;

public interface ContextualPlaceholderEngine {

    record ResolutionResult(
            String renderedText,
            List<String> resolvedTokens,
            List<String> unresolvedTokens
    ) {}

    ResolutionResult resolve(String rawBody, TicketDto ticket, UserPrincipal agentPrincipal);

    Set<String> getAllowlistedTokens();

    void validateTemplatePlaceholders(String body);
}

