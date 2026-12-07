package com.hyrrapp.modules.notification.service;

import com.hyrrapp.modules.notification.dto.NotificationResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
@Slf4j
public class NotificationSsePublisher {

    private static final long STREAM_TIMEOUT_MS = 180_000L;
    private final ConcurrentHashMap<String, List<SseEmitter>> activeEmitters = new ConcurrentHashMap<>();

    public SseEmitter register(String username) {
        String key = normalizeKey(username);
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        activeEmitters.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> removeEmitter(key, emitter));
        emitter.onTimeout(() -> {
            removeEmitter(key, emitter);
            emitter.complete();
        });
        emitter.onError(e -> removeEmitter(key, emitter));

        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Map.of("status", "connected", "username", key, "timestamp", System.currentTimeMillis())));
        } catch (Exception ex) {
            removeEmitter(key, emitter);
            emitter.completeWithError(ex);
        }
        return emitter;
    }

    public void publish(String username, NotificationResponse notification) {
        if (username == null || notification == null) return;
        String key = normalizeKey(username);
        List<SseEmitter> emitters = activeEmitters.get(key);
        if (emitters == null || emitters.isEmpty()) return;

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("notification").data(notification));
            } catch (Exception ex) {
                log.debug("Removing stale SSE emitter for user {}: {}", key, ex.getMessage());
                removeEmitter(key, emitter);
            }
        }
    }

    public int activeSubscriberCount(String username) {
        List<SseEmitter> list = activeEmitters.get(normalizeKey(username));
        return list == null ? 0 : list.size();
    }

    private void removeEmitter(String key, SseEmitter emitter) {
        List<SseEmitter> list = activeEmitters.get(key);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                activeEmitters.remove(key);
            }
        }
    }

    private String normalizeKey(String username) {
        return username == null ? "" : username.trim().toLowerCase();
    }
}
