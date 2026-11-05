package com.hyrrapp.modules.messaging.reliability.service;

import com.hyrrapp.modules.messaging.reliability.dto.ReplayRequest;
import com.hyrrapp.modules.messaging.reliability.dto.ReplayResultDto;

import java.util.List;

/**
 * Service for safe, controlled replay of dead-lettered messages.
 */
public interface MessageReplayService {

    /**
     * Previews a replay execution without making state changes (dry-run).
     */
    ReplayResultDto previewReplay(String dlqId, String actorEmail);

    /**
     * Executes safe replay for a single dead-letter message.
     */
    ReplayResultDto replaySingle(String dlqId, ReplayRequest request, String actorEmail);

    /**
     * Executes batch replay with strict upper bounds and safety validation.
     */
    ReplayResultDto replayBatch(ReplayRequest request, String actorEmail);

    /**
     * Validates whether an event type has potential external or financial side effects.
     */
    List<String> detectSideEffects(String eventType, String payload);
}

