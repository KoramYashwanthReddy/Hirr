package com.hyrrapp.common.observability.tracing;

/**
 * Determines whether an initiated trace span should be sampled for export and retention.
 */
public interface Sampler {
    boolean shouldSample(String traceId, String spanName);

    static Sampler alwaysOn() {
        return (traceId, spanName) -> true;
    }

    static Sampler alwaysOff() {
        return (traceId, spanName) -> false;
    }

    static Sampler probabilistic(double probability) {
        return new ProbabilisticSampler(probability);
    }
}
