# Tracing Sampling & Performance Strategy

### 1. Deterministic Ratio-Based Sampler
To prevent trace fragmentation in distributed microservices, `ProbabilisticSampler` uses deterministic hashing on the 32-character `traceId`:
```
threshold = sampleRate * 10000
sampled   = (hash(traceId.last8Chars) % 10000) < threshold
```
Because the `traceId` is identical across the entire call tree, every service in the chain independently reaches the exact same sampling decision.

### 2. Recommended Environment Profiles
| Environment | Property Setting (`hyrrapp.tracing.sample-rate`) | Ratio | Notes |
| :--- | :--- | :--- | :--- |
| **Development** | `1.0` | 100% | Full fidelity for local debugging |
| **Test / Staging** | `1.0` | 100% | Full contract and integration verification |
| **Production** | `0.1` | 10% | High-volume production baseline |

### 3. Priority Override
All error transactions (HTTP status >= 400 or unhandled exceptions) are forced to be retained regardless of the default sampling ratio.\n