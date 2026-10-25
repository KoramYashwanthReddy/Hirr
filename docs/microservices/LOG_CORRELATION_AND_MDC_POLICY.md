# Log Correlation & MDC Policy

### 1. Standard MDC Keys
Every request and background worker must populate the following keys in SLF4J MDC:
| MDC Key | Description | Example |
| :--- | :--- | :--- |
| `traceId` | 32-hex character W3C distributed trace ID | `4bf92f3577b34da6a3ce929d0e0e4736` |
| `spanId` | 16-hex character span ID | `00f067aa0ba902b7` |
| `correlationId` | Business request correlation identifier | `CORR-8F0A-7CB2` |
| `requestId` | Ingress request identifier | `REQ-101-ABCD` |
| `clientIp` | Sanitized client IP address | `192.168.1.50` |
| `eventId` | Kafka / Domain Event ID (in consumers) | `evt-job-pub-01` |
| `consumerName` | Subscribing consumer component | `hyrrapp-notification-service.listener` |

### 2. Thread-Safety & Cleanup Guarantee
Thread pools reuse threads across different HTTP requests and Kafka consumer polling cycles.
* Inbound HTTP requests: `CorrelationFilter` cleans up MDC in its `finally` block via `MDC.clear()`.
* Background async tasks: `TraceContextDecorator` captures parent MDC, sets context in worker thread, and clears in `finally`.
* Kafka consumers: `ReliableKafkaConsumerAdapter` clears consumer MDC keys in its `finally` block.\n