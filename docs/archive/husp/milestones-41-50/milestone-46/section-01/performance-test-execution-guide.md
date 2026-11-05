# HUSP Module 46 — Performance Test Execution Guide

## 1. Quickstart: Running Automated Performance Tests

All Module 46 performance, concurrency, and resilience test suites can be executed via the project Maven wrapper without external dependencies:

```bash
# Execute only Module 46 Performance, Concurrency, and Resilience suites
./mvnw.cmd test -f services/pom.xml -pl hyrrapp-search-service "-Dtest=SearchBaselinePerformanceTest,SearchConcurrencyAndCapacityTest,SearchResilienceAndFailureInjectionTest"

# Execute full Search Service regression suite (650 tests)
./mvnw.cmd test -f services/pom.xml -pl hyrrapp-search-service
```

---

## 2. Standalone Load Test Runner Utility

A standalone Node.js load-test runner is provided in `performance-tests/husp/module-46/load-test-runner.mjs`.

### 2.1 Basic Usage
```bash
# Run 10 concurrent workers for 30 seconds against local server
node performance-tests/husp/module-46/load-test-runner.mjs --target=http://localhost:8080 --concurrency=10 --duration=30 --mode=mixed
```

### 2.2 CLI Options and Parameters
| Flag | Default | Description |
| :--- | :--- | :--- |
| `--target=<url>` | `http://localhost:8080` | Target HUSP base URL |
| `--concurrency=<n>` | `10` | Number of simultaneous virtual worker threads |
| `--duration=<sec>` | `20` | Duration of load test in seconds (excluding warmup) |
| `--warmup=<sec>` | `3` | Initial warmup period in seconds before recording stats |
| `--mode=<mode>` | `mixed` | Query workload mode: `simple`, `multifield`, `autocomplete`, or `mixed` |
| `--token=<jwt>` | `null` | Bearer token for authenticated recruiter/admin queries |

### 2.3 Example Output
```
======================================================================
HUSP Module 46 — Automated Search Performance & Load Test Runner
======================================================================
Target:       http://localhost:8080
Concurrency:  10 virtual threads
Duration:     30 seconds (warmup: 3s)
Workload Mode: mixed
Auth Token:   [Provided]
======================================================================
LOAD TEST EXECUTION SUMMARY
======================================================================
Total Duration:        30s (excluding 3s warmup)
Total Requests Sent:   15420
Successful Requests:   15418 (99.99%)
Failed Requests:       2 (0.01%)
Throughput:            514.00 req/sec
Cache Hit Rate:        68.40%
----------------------------------------------------------------------
LATENCY METRICS (ms):
  Min:                 0.85 ms
  Average:             1.94 ms
  Median (p50):        1.42 ms
  p90:                 2.85 ms
  p95:                 3.40 ms
  p99:                 5.12 ms
  Max:                 18.20 ms
======================================================================
```

