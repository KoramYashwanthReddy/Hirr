package com.hyrrapp.notification.service;

import com.hyrrapp.notification.security.NotificationPrincipal;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class SseStreamTicketService {

    private final long ticketValiditySeconds;
    private final ConcurrentHashMap<String, StreamTicket> ticketStore = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    public SseStreamTicketService(
            @Value("${hyrrapp.notification.sse.ticket-validity-seconds:30}") long ticketValiditySeconds
    ) {
        this.ticketValiditySeconds = ticketValiditySeconds;
    }

    @Getter
    @Builder
    public static class StreamTicket {
        private final String ticketId;
        private final Long userId;
        private final Long tenantId;
        private final String email;
        private final String role;
        private final Instant expiresAt;

        public boolean isExpired() {
            return Instant.now().isAfter(expiresAt);
        }
    }

    public String generateTicket(NotificationPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new IllegalArgumentException("Cannot generate stream ticket for unauthenticated principal");
        }

        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String ticketId = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        StreamTicket ticket = StreamTicket.builder()
                .ticketId(ticketId)
                .userId(principal.getId())
                .tenantId(principal.getCompanyId())
                .email(principal.getEmail())
                .role(principal.getRole())
                .expiresAt(Instant.now().plusSeconds(ticketValiditySeconds))
                .build();

        ticketStore.put(ticketId, ticket);
        log.debug("Generated single-use SSE stream ticket for user ID {} (valid for {}s)", principal.getId(), ticketValiditySeconds);
        return ticketId;
    }

    public StreamTicket consumeTicket(String ticketId) {
        if (ticketId == null || ticketId.isBlank()) {
            return null;
        }

        StreamTicket ticket = ticketStore.remove(ticketId);
        if (ticket == null) {
            log.warn("Attempted to consume non-existent or already-used stream ticket");
            return null;
        }

        if (ticket.isExpired()) {
            log.warn("Rejected expired stream ticket for user ID {}", ticket.getUserId());
            return null;
        }

        log.debug("Consumed single-use stream ticket for user ID {}", ticket.getUserId());
        return ticket;
    }

    public long getTicketValiditySeconds() {
        return ticketValiditySeconds;
    }

    @Scheduled(fixedDelay = 60000)
    public void cleanupExpiredTickets() {
        Instant now = Instant.now();
        ticketStore.entrySet().removeIf(entry -> entry.getValue().getExpiresAt().isBefore(now));
    }
}

