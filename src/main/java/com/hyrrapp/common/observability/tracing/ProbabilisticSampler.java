package com.hyrrapp.common.observability.tracing;

/**
 * Deterministic ratio-based trace sampler using W3C/OpenTelemetry traceId hashing.
 * Guarantees that all distributed services along a request path make the exact same sampling decision.
 */
public class ProbabilisticSampler implements Sampler {

    private final double probability;
    private final long threshold;

    public ProbabilisticSampler(double probability) {
        if (probability < 0.0 || probability > 1.0) {
            throw new IllegalArgumentException("Probability must be between 0.0 and 1.0, provided: " + probability);
        }
        this.probability = probability;
        this.threshold = (long) (probability * 10_000.0);
    }

    @Override
    public boolean shouldSample(String traceId, String spanName) {
        if (probability >= 1.0) return true;
        if (probability <= 0.0 || traceId == null || traceId.isBlank()) return false;

        try {
            // Take the last 8 hex characters of the 32-char traceId
            String suffix = traceId.length() >= 8 ? traceId.substring(traceId.length() - 8) : traceId;
            long val = Long.parseLong(suffix, 16);
            return (Math.abs(val) % 10_000) < threshold;
        } catch (Exception ignored) {
            return false;
        }
    }

    public double getProbability() {
        return probability;
    }
}
