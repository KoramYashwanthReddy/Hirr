# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 04 — Automated Scraping, Candidate Harvesting & Enumeration Defense

---

### 1. Threat Profile: Scraping & Harvesting in Recruitment

Candidate data in HUSP contains sensitive personal and professional details: full names, contact emails, phone numbers, employment history, compensation expectations, work authorizations, and recruiter notes.

Malicious scrapers, competitive agencies, and automated bot networks deploy distinct patterns to extract this data:
1. **High-Velocity Sequential Crawling**: Iterating page numbers (`page=1`, `page=2`, ... `page=100`) with near-zero inter-request jitter (< 100ms interval).
2. **Systematic Filter Enumeration**: Cycling through fine-grained numeric ranges (e.g., `experience_years=0..1`, `experience_years=1..2` or zip codes `90210`, `90211`, `90212`) to systematically enumerate the candidate database without triggering coarse result thresholds.
3. **Cross-Tenant Probing**: Manipulating tenant query parameters or using unindexed ID patterns to infer the existence of private candidate pools.
4. **Headless Browser Automation**: Employing headless browsers with spoofed user agents to execute searches and scrape rendered DOM elements.

---

### 2. Behavioral Scraping Detection Signals

Module 84 integrates behavioral signals into the detection pipeline:

```mermaid
flowchart TD
    Req[Incoming Search Request] --> Extractor[Behavioral Signal Extractor]
    
    subgraph SignalCorrelator [Multi-Signal Anomaly Correlator]
        VelSig[Request Velocity: Inter-request delta < 150ms]
        JitterSig[Zero Entropy / Fixed Periodic Jitter]
        SeqSig[Monotonic Page Increment: 1, 2, 3, 4...]
        EnumSig[Dense Filter Sweep across Numeric Keys]
        UASig[Missing or Known Bot User-Agent]
    end
    
    Extractor --> VelSig
    Extractor --> JitterSig
    Extractor --> SeqSig
    Extractor --> EnumSig
    Extractor --> UASig
    
    VelSig --> Scorer[Weighted Anomaly Accumulator]
    JitterSig --> Scorer
    SeqSig --> Scorer
    EnumSig --> Scorer
    UASig --> Scorer
    
    Scorer --> Decision{Cumulative Risk Score}
    Decision -->|< 40| Legitimate[Legitimate Recruiter -> ALLOW]
    Decision -->|40 - 70| MildAnomaly[SUSPICIOUS -> Introduce 500ms Delay + Challenge]
    Decision -->|> 70| ScrapingDetected[CONFIRMED_ABUSE -> Issue Temporary IP Restriction]
```

---

### 3. Progressive Scraping Mitigation Pipeline

When automated scraping is detected, HUSP avoids binary hard-blocking immediately (which tips off the attacker and allows them to rotate IPs instantly). Instead, it applies a **progressive mitigation pipeline**:

1. **Phase 1: Artificial Latency Injection (Tarpitting)**:
   - Introduce an incremental delay (250ms -> 500ms -> 1200ms) on suspect sessions.
   - Throttles scraper throughput by 80% while keeping connection open, exhausting the scraper's concurrent worker pools.

2. **Phase 2: Result Field Degradation & Honeytokening**:
   - For unverified high-velocity bots, omit sensitive contact fields (phone numbers, personal emails) from search result payloads while retaining public metadata.
   - Inject subtle synthetic canary/honeytoken candidate records into search results. If a query later attempts to look up or export a honeytoken ID, the originating IP and actor are immediately tagged with `CONFIRMED_ABUSE`.

3. **Phase 3: Interactive Challenge**:
   - Issue a security challenge (e.g. Turnstile / Captcha) requiring human verification before candidate PII can be viewed or exported.

4. **Phase 4: Automated Temporary Restriction**:
   - Automatically place client IP or user credentials into a temporary 15-minute or 60-minute quarantine (`TEMPORARY_RESTRICTION`).
   - Log security incident with complete evidence payload for administrative review.

