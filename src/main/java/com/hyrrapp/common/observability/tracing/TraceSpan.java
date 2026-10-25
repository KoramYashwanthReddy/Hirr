package com.hyrrapp.common.observability.tracing;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Enterprise OpenTelemetry-compatible Span representation for HirrApp (Module 23).
 * Captures execution duration, distributed identifiers, low-cardinality attributes, and error records.
 */
@Getter
@ToString
public class TraceSpan {

    private final String traceId;
    private final String spanId;
    private final String parentSpanId;
    private final String name;
    private final SpanKind kind;
    private final Instant startTime;
    private Instant endTime;
    private Long durationMs;
    private SpanStatus status = SpanStatus.UNSET;
    private String statusDescription;
    private final boolean sampled;

    private final Map<String, Object> attributes = new ConcurrentHashMap<>();
    private final List<SpanEvent> events = new CopyOnWriteArrayList<>();

    @Builder
    public TraceSpan(String traceId, String spanId, String parentSpanId, String name,
                     SpanKind kind, Instant startTime, boolean sampled) {
        this.traceId = traceId;
        this.spanId = spanId;
        this.parentSpanId = parentSpanId;
        this.name = name;
        this.kind = kind != null ? kind : SpanKind.INTERNAL;
        this.startTime = startTime != null ? startTime : Instant.now();
        this.sampled = sampled;
    }

    /**
     * Sets a span attribute if key and value are safe.
     */
    public TraceSpan setAttribute(String key, Object value) {
        if (key != null && !key.isBlank() && value != null) {
            this.attributes.put(key, value);
        }
        return this;
    }

    /**
     * Adds an annotated event to the span.
     */
    public TraceSpan addEvent(String eventName, Map<String, Object> eventAttributes) {
        if (eventName != null && !eventName.isBlank()) {
            this.events.add(SpanEvent.builder()
                    .name(eventName)
                    .timestamp(Instant.now())
                    .attributes(eventAttributes != null ? new HashMap<>(eventAttributes) : Collections.emptyMap())
                    .build());
        }
        return this;
    }

    /**
     * Records an exception and marks span status as ERROR.
     */
    public TraceSpan recordException(Throwable throwable) {
        if (throwable != null) {
            this.status = SpanStatus.ERROR;
            this.statusDescription = throwable.getMessage() != null ? throwable.getMessage() : throwable.getClass().getSimpleName();
            this.attributes.put("exception.type", throwable.getClass().getName());
            if (throwable.getMessage() != null) {
                this.attributes.put("exception.message", throwable.getMessage());
            }
            addEvent("exception", Map.of(
                    "exception.type", throwable.getClass().getName(),
                    "exception.escaped", true
            ));
        }
        return this;
    }

    /**
     * Marks span as OK.
     */
    public TraceSpan setStatusOk() {
        this.status = SpanStatus.OK;
        return this;
    }

    /**
     * Ends the span and calculates its duration.
     */
    public void end() {
        if (this.endTime == null) {
            this.endTime = Instant.now();
            this.durationMs = Duration.between(this.startTime, this.endTime).toMillis();
            if (this.status == SpanStatus.UNSET) {
                this.status = SpanStatus.OK;
            }
        }
    }
}
