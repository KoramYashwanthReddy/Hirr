package com.hyrrapp.common.inbox;

/**
 * Result of checking aggregate version and causal ordering constraints (Module 21).
 */
public record AggregateOrderingResult(
        Status status,
        Long expectedVersion,
        Long incomingVersion,
        String message
) {
    public enum Status {
        /** Contiguous valid monotonic version; safe to execute */
        CONTIGUOUS_VALID,

        /** Inbound version has already been superseded or processed; suppress mutation */
        DUPLICATE_STALE,

        /** Gap detected (e.g. expected version 4, received 6); predecessor not yet committed */
        SEQUENCE_GAP_DETECTED,

        /** Event contract does not specify aggregate versions; FIFO ordering falls back to partition order */
        NO_SEQUENCE_SPECIFIED
    }

    public boolean canExecute() {
        return status == Status.CONTIGUOUS_VALID || status == Status.NO_SEQUENCE_SPECIFIED;
    }

    public static AggregateOrderingResult contiguous(Long expected, Long incoming) {
        return new AggregateOrderingResult(Status.CONTIGUOUS_VALID, expected, incoming, "Contiguous aggregate sequence");
    }

    public static AggregateOrderingResult duplicateStale(Long highestProcessed, Long incoming) {
        return new AggregateOrderingResult(Status.DUPLICATE_STALE, highestProcessed + 1, incoming,
                "Stale or duplicate sequence: incoming " + incoming + " <= highest processed " + highestProcessed);
    }

    public static AggregateOrderingResult sequenceGap(Long expected, Long incoming) {
        return new AggregateOrderingResult(Status.SEQUENCE_GAP_DETECTED, expected, incoming,
                "Sequence gap: expected " + expected + ", received " + incoming);
    }

    public static AggregateOrderingResult unversioned() {
        return new AggregateOrderingResult(Status.NO_SEQUENCE_SPECIFIED, null, null,
                "Event contract does not specify aggregate sequence");
    }
}
