package com.hyrrapp.common.inbox;

import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Enforces per-aggregate sequential causal ordering when contracts provide aggregate versioning (Module 21).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AggregateOrderingGuard {

    private final ConsumerInboxRepository consumerInboxRepository;

    /**
     * Evaluates whether the incoming event maintains monotonic causal ordering for its aggregate.
     */
    public AggregateOrderingResult evaluateOrdering(String consumerName, String aggregateId, Long incomingVersion) {
        if (aggregateId == null || aggregateId.isBlank() || incomingVersion == null) {
            return AggregateOrderingResult.unversioned();
        }

        if (consumerInboxRepository == null) {
            return AggregateOrderingResult.unversioned();
        }

        Optional<ConsumerInboxEntity> latestProcessed = consumerInboxRepository
                .findTopByConsumerNameAndAggregateIdOrderByAggregateVersionDesc(consumerName, aggregateId);

        if (latestProcessed.isEmpty() || latestProcessed.get().getAggregateVersion() == null) {
            if (incomingVersion <= 1) {
                return AggregateOrderingResult.contiguous(1L, incomingVersion);
            } else {
                log.warn("Sequence gap detected for aggregate [{}] in consumer [{}]: expected 1, received {}",
                        aggregateId, consumerName, incomingVersion);
                return AggregateOrderingResult.sequenceGap(1L, incomingVersion);
            }
        }

        long highestVersion = latestProcessed.get().getAggregateVersion();
        if (incomingVersion <= highestVersion) {
            log.info("Duplicate or stale event suppressed for aggregate [{}] in consumer [{}]: incoming {} <= highest {}",
                    aggregateId, consumerName, incomingVersion, highestVersion);
            return AggregateOrderingResult.duplicateStale(highestVersion, incomingVersion);
        } else if (incomingVersion == highestVersion + 1) {
            return AggregateOrderingResult.contiguous(highestVersion + 1, incomingVersion);
        } else {
            log.warn("Sequence gap detected for aggregate [{}] in consumer [{}]: expected {}, received {}",
                    aggregateId, consumerName, highestVersion + 1, incomingVersion);
            return AggregateOrderingResult.sequenceGap(highestVersion + 1, incomingVersion);
        }
    }
}
