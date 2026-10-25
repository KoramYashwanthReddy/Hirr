package com.hyrrapp.common.observability.correlation;

import lombok.Getter;

import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * W3C Trace Context specification implementation for distributed tracing readiness (Module 12).
 * Conforms to the W3C Recommendation: traceparent format {version}-{trace_id}-{parent_id/span_id}-{trace_flags}
 * Example: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01
 */
@Getter
public class W3CTraceContext {

    public static final String HEADER_TRACEPARENT = "traceparent";
    public static final String VERSION_00 = "00";
    public static final String DEFAULT_FLAGS = "01"; // Sampled

    private static final Pattern TRACEPARENT_PATTERN =
            Pattern.compile("^00-([0-9a-fA-F]{32})-([0-9a-fA-F]{16})-([0-9a-fA-F]{2})$");

    private static final SecureRandom RANDOM = new SecureRandom();

    private final String traceId;
    private final String parentSpanId;
    private final String spanId;
    private final String traceFlags;
    private final boolean parsedFromHeader;

    private W3CTraceContext(String traceId, String parentSpanId, String spanId, String traceFlags, boolean parsedFromHeader) {
        this.traceId = traceId.toLowerCase();
        this.parentSpanId = parentSpanId != null ? parentSpanId.toLowerCase() : null;
        this.spanId = spanId.toLowerCase();
        this.traceFlags = traceFlags.toLowerCase();
        this.parsedFromHeader = parsedFromHeader;
    }

    /**
     * Parses an incoming traceparent header or initializes a new trace context if invalid or absent.
     */
    public static W3CTraceContext parseOrGenerate(String traceparentHeader) {
        if (traceparentHeader != null && !traceparentHeader.isBlank()) {
            String trimmed = traceparentHeader.trim();
            var matcher = TRACEPARENT_PATTERN.matcher(trimmed);
            if (matcher.matches()) {
                String incomingTraceId = matcher.group(1);
                String incomingParentId = matcher.group(2);
                String incomingFlags = matcher.group(3);

                // Reject all-zero trace_id or parent_id per W3C specification
                if (!isAllZeros(incomingTraceId) && !isAllZeros(incomingParentId)) {
                    // Create new child spanId for the current process
                    String currentSpanId = generateHex(16);
                    return new W3CTraceContext(incomingTraceId, incomingParentId, currentSpanId, incomingFlags, true);
                }
            }
        }

        // Generate fresh distributed trace context
        String freshTraceId = generateHex(32);
        String freshSpanId = generateHex(16);
        return new W3CTraceContext(freshTraceId, null, freshSpanId, DEFAULT_FLAGS, false);
    }

    /**
     * Creates an explicit trace context with known identifiers.
     */
    public static W3CTraceContext of(String traceId, String spanId) {
        return new W3CTraceContext(
                traceId != null ? traceId : generateHex(32),
                null,
                spanId != null ? spanId : generateHex(16),
                DEFAULT_FLAGS,
                false
        );
    }

    /**
     * Creates a child trace context keeping the same traceId and flags with a new spanId.
     */
    public W3CTraceContext createChildSpan() {
        String childSpanId = generateHex(16);
        return new W3CTraceContext(this.traceId, this.spanId, childSpanId, this.traceFlags, true);
    }

    /**
     * Formats the context into standard W3C traceparent header value.
     */
    public String toTraceparentHeader() {
        return String.format("%s-%s-%s-%s", VERSION_00, traceId, spanId, traceFlags);
    }

    private static boolean isAllZeros(String hex) {
        for (int i = 0; i < hex.length(); i++) {
            if (hex.charAt(i) != '0') {
                return false;
            }
        }
        return true;
    }

    private static String generateHex(int length) {
        byte[] bytes = new byte[length / 2];
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(length);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
