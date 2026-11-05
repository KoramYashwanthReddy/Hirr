package com.hyrrapp.common.observability.tracing;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

/**
 * An annotated timestamped event recorded inside a TraceSpan's lifecycle.
 */
@Value
@Builder
public class SpanEvent {
    String name;
    @Builder.Default
    Instant timestamp = Instant.now();
    @Builder.Default
    Map<String, Object> attributes = Collections.emptyMap();
}
