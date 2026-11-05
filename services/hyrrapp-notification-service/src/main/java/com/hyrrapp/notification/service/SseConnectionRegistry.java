package com.hyrrapp.notification.service;

import com.hyrrapp.notification.dto.RealtimeEvent;
import com.hyrrapp.notification.dto.SseMetricsResponse;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class SseConnectionRegistry {

    private final long connectionTimeoutMs;
    private final int maxConnectionsPerUser;
    private final int maxTotalConnections;

    private final ConcurrentHashMap<Long, CopyOnWriteArrayList<SseConnection>> userConnections = new ConcurrentHashMap<>();

    private final AtomicLong totalConnectionsEstablished = new AtomicLong(0);
    private final AtomicLong totalDisconnections = new AtomicLong(0);
    private final AtomicLong totalEventsDispatched = new AtomicLong(0);
    private final AtomicLong heartbeatsSent = new AtomicLong(0);

    public SseConnectionRegistry(
            @Value("${hyrrapp.notification.sse.timeout-ms:120000}") long connectionTimeoutMs,
            @Value("${hyrrapp.notification.sse.max-connections-per-user:5}") int maxConnectionsPerUser,
            @Value("${hyrrapp.notification.sse.max-total-connections:5000}") int maxTotalConnections
    ) {
        this.connectionTimeoutMs = connectionTimeoutMs;
        this.maxConnectionsPerUser = maxConnectionsPerUser;
        this.maxTotalConnections = maxTotalConnections;
    }

    @Getter
    public static class SseConnection {
        private final String connectionId;
        private final Long userId;
        private final Long tenantId;
        private final SseEmitter emitter;
        private final Instant connectedAt;
        private volatile Instant lastActivityAt;

        public SseConnection(Long userId, Long tenantId, SseEmitter emitter) {
            this.connectionId = UUID.randomUUID().toString();
            this.userId = userId;
            this.tenantId = tenantId;
            this.emitter = emitter;
            this.connectedAt = Instant.now();
            this.lastActivityAt = Instant.now();
        }

        public void updateActivity() {
            this.lastActivityAt = Instant.now();
        }
    }

    public SseEmitter registerConnection(Long userId, Long tenantId, String lastEventId) {
        if (userId == null) {
            throw new IllegalArgumentException("Cannot register SSE connection without valid userId");
        }

        int currentTotal = getActiveConnectionsCount();
        if (currentTotal >= maxTotalConnections) {
            log.warn("Global SSE connection limit reached ({} connections)", maxTotalConnections);
            throw new IllegalStateException("Server connection limit reached. Please retry later.");
        }

        CopyOnWriteArrayList<SseConnection> connections = userConnections.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>());

        // Enforce per-user connection limit by completing oldest connections
        while (connections.size() >= maxConnectionsPerUser) {
            SseConnection oldest = connections.remove(0);
            try {
                oldest.getEmitter().complete();
            } catch (Exception ignored) {
            }
            totalDisconnections.incrementAndGet();
            log.debug("Evicted oldest SSE connection for user ID {} to honor per-user limit ({})", userId, maxConnectionsPerUser);
        }

        SseEmitter emitter = new SseEmitter(connectionTimeoutMs);
        SseConnection connection = new SseConnection(userId, tenantId, emitter);
        connections.add(connection);
        totalConnectionsEstablished.incrementAndGet();

        emitter.onCompletion(() -> removeConnection(connection, "completed"));
        emitter.onTimeout(() -> removeConnection(connection, "timeout"));
        emitter.onError(throwable -> removeConnection(connection, "error: " + (throwable != null ? throwable.getMessage() : "unknown")));

        // Send initial connect handshake event
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .id(connection.getConnectionId())
                    .data(RealtimeEvent.builder()
                            .eventType("connected")
                            .tenantId(tenantId)
                            .reason("Connected to HirrApp Realtime Notification Stream")
                            .build()
                    )
            );
        } catch (IOException e) {
            log.warn("Failed to send initial SSE connected event to user ID {}: {}", userId, e.getMessage());
            removeConnection(connection, "initial handshake failure");
        }

        log.info("Registered SSE connection {} for user ID {} [tenant={}, activeUserStreams={}]",
                connection.getConnectionId(), userId, tenantId, connections.size());
        return emitter;
    }

    private void removeConnection(SseConnection connection, String reason) {
        CopyOnWriteArrayList<SseConnection> connections = userConnections.get(connection.getUserId());
        if (connections != null) {
            boolean removed = connections.remove(connection);
            if (removed) {
                totalDisconnections.incrementAndGet();
                log.debug("Removed SSE connection {} for user ID {} [reason={}]",
                        connection.getConnectionId(), connection.getUserId(), reason);
            }
            if (connections.isEmpty()) {
                userConnections.remove(connection.getUserId());
            }
        }
    }

    public int sendEventToUser(Long userId, RealtimeEvent event) {
        if (userId == null || event == null) {
            return 0;
        }

        CopyOnWriteArrayList<SseConnection> connections = userConnections.get(userId);
        if (connections == null || connections.isEmpty()) {
            return 0;
        }

        int delivered = 0;
        for (SseConnection connection : connections) {
            try {
                connection.getEmitter().send(SseEmitter.event()
                        .id(event.getEventId())
                        .name(event.getEventType())
                        .data(event)
                );
                connection.updateActivity();
                delivered++;
                totalEventsDispatched.incrementAndGet();
            } catch (Exception ex) {
                log.warn("Failed to dispatch SSE event to connection {} (user {}): {}",
                        connection.getConnectionId(), userId, ex.getMessage());
                removeConnection(connection, "send error: " + ex.getMessage());
            }
        }
        return delivered;
    }

    @Scheduled(fixedDelayString = "${hyrrapp.notification.sse.heartbeat-interval-ms:15000}")
    public void sendHeartbeats() {
        if (userConnections.isEmpty()) {
            return;
        }

        RealtimeEvent ping = RealtimeEvent.heartbeat();
        for (CopyOnWriteArrayList<SseConnection> connections : userConnections.values()) {
            for (SseConnection connection : connections) {
                try {
                    connection.getEmitter().send(SseEmitter.event()
                            .name("ping")
                            .id("ping-" + System.currentTimeMillis())
                            .data(ping)
                    );
                    connection.updateActivity();
                    heartbeatsSent.incrementAndGet();
                } catch (Exception ex) {
                    removeConnection(connection, "heartbeat failed");
                }
            }
        }
    }

    public int getActiveConnectionsCount() {
        int count = 0;
        for (List<SseConnection> list : userConnections.values()) {
            count += list.size();
        }
        return count;
    }

    public int getActiveUsersCount() {
        return userConnections.size();
    }

    public SseMetricsResponse getMetrics() {
        return SseMetricsResponse.builder()
                .activeConnections(getActiveConnectionsCount())
                .activeUsers(getActiveUsersCount())
                .totalConnectionsEstablished(totalConnectionsEstablished.get())
                .totalDisconnections(totalDisconnections.get())
                .totalEventsDispatched(totalEventsDispatched.get())
                .heartbeatsSent(heartbeatsSent.get())
                .build();
    }

    public boolean hasActiveConnections(Long userId) {
        CopyOnWriteArrayList<SseConnection> connections = userConnections.get(userId);
        return connections != null && !connections.isEmpty();
    }

    public void clear() {
        for (CopyOnWriteArrayList<SseConnection> list : userConnections.values()) {
            for (SseConnection conn : list) {
                try {
                    conn.getEmitter().complete();
                } catch (Exception ignored) {
                }
            }
        }
        userConnections.clear();
    }
}
