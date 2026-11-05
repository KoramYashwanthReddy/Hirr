package com.hyrrapp.common.observability.tracing;

/**
 * OpenTelemetry-compliant Span Kind classification.
 */
public enum SpanKind {
    /** Indicates that the span covers server-side handling of an incoming HTTP request */
    SERVER,

    /** Indicates that the span covers the client-side of an outbound HTTP or RPC call */
    CLIENT,

    /** Indicates that the span covers the production of an event/message to Kafka or a message queue */
    PRODUCER,

    /** Indicates that the span covers the processing of an event/message from Kafka or a message queue */
    CONSUMER,

    /** Indicates an internal domain operation within a service boundary */
    INTERNAL
}
