package com.hyrrapp.common.observability.tracing;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.stream.Collectors;

/**
 * Thread-safe bounded in-memory span exporter for automated tests, CI, and local diagnostics.
 */
public class InMemorySpanExporter implements SpanExporter {

    private final int maxCapacity;
    private final ConcurrentLinkedDeque<TraceSpan> spanQueue = new ConcurrentLinkedDeque<>();

    public InMemorySpanExporter() {
        this(5000);
    }

    public InMemorySpanExporter(int maxCapacity) {
        this.maxCapacity = maxCapacity;
    }

    @Override
    public void export(Collection<TraceSpan> spans) {
        if (spans == null || spans.isEmpty()) return;
        for (TraceSpan span : spans) {
            spanQueue.addLast(span);
            while (spanQueue.size() > maxCapacity) {
                spanQueue.pollFirst();
            }
        }
    }

    public List<TraceSpan> getFinishedSpans() {
        return new ArrayList<>(spanQueue);
    }

    public List<TraceSpan> findSpansByName(String name) {
        if (name == null) return Collections.emptyList();
        return spanQueue.stream()
                .filter(s -> name.equalsIgnoreCase(s.getName()))
                .collect(Collectors.toList());
    }

    public List<TraceSpan> findSpansByTraceId(String traceId) {
        if (traceId == null) return Collections.emptyList();
        return spanQueue.stream()
                .filter(s -> traceId.equalsIgnoreCase(s.getTraceId()))
                .collect(Collectors.toList());
    }

    public void clear() {
        spanQueue.clear();
    }
}
