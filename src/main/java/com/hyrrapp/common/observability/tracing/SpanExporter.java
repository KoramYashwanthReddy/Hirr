package com.hyrrapp.common.observability.tracing;

import java.util.Collection;

/**
 * Interface for exporting finished TraceSpans to local buffers or remote telemetry collectors.
 */
public interface SpanExporter {
    void export(Collection<TraceSpan> spans);
    default void flush() {}
    default void close() {}
}
