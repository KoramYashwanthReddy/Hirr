# HUSP Module 81: Latency Measurement and Percentiles

## 1. Monotonic Measurement vs Wall Clock Time

In distributed, enterprise environments, wall clock time (`System.currentTimeMillis()`) is subject to NTP clock skew, leap seconds, and operating system time adjustments.

To ensure strict, monotonic accuracy, Module 81 enforces:
* `System.nanoTime()` for all duration measurements.
* Millisecond conversions formatted to 2 decimal places: `Math.round((nanos / 1_000_000.0) * 100.0) / 100.0`.
* Monotonic duration floor: `long totalNanos = Math.max(System.nanoTime() - ctx.getStartNanos(), stageSumNanos)`.

## 2. Nearest-Rank Percentile Computation

Percentiles are calculated across buffered search requests to avoid outlier skew caused by average latency metrics:

$$n = \left\lceil \frac{P}{100} \times N \right\rceil$$

```java
private double computePercentile(List<Double> sortedValues, int percentile) {
    if (sortedValues == null || sortedValues.isEmpty()) return 0.0;
    int index = (int) Math.ceil((percentile / 100.0) * sortedValues.size()) - 1;
    index = Math.max(0, Math.min(index, sortedValues.size() - 1));
    return sortedValues.get(index);
}
```

## 3. Measured Percentile Metrics

The system exposes:
* **p50 (Median)**: The expected latency for 50% of search queries.
* **p75**: Intermediate latency marker for moderate load.
* **p90 / p95**: Tail latency threshold for high load and complex filter queries.
* **p99**: Extreme tail latency identifying pathological queries or garbage collection pauses.
* **Max & Avg**: Absolute observed ceiling and arithmetic mean.
* **Dependency Breakdown Percentiles**: Independent p50 and p95 metrics for PostgreSQL, OpenSearch, Redis, Ranking, Enrichment, and Application code.

