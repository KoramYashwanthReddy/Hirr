# KAFKA NAMING & LIFECYCLE POLICY

## Module 20: Topic Naming Grammar, Lifecycle Governance & Deprecation

---

## 1. Canonical Naming Grammar

All topics in HirrApp must strictly conform to the canonical regex pattern:

```regex
^hyrrapp\.[a-z0-9-]+\.[a-z0-9-]+\.v\d+(\.(retry|dlq))?$
```

### Components:
* `hyrrapp`: Organization root namespace.
* `<domain>`: Bounded context domain (e.g., `jobs`, `application`, `interview`, `company`, `identity`, `billing`).
* `<purpose>`: Logical event category or workflow (e.g., `lifecycle`, `pipeline`, `forms`, `members`).
* `v<version>`: Major schema version number (e.g., `v1`, `v2`).
* `.(retry|dlq)`: Optional suffix identifying paired operational error handling topics.

---

## 2. Topic Lifecycle Stages

1. **PROPOSED:** Documented in Contract Registry and reviewed by Architecture Council.
2. **ACTIVE:** Provisioned via `KafkaTopicProvisioner` with verified replication and partition topology.
3. **DEPRECATED:** Maintained for consumer migration window (minimum 90 days); producing services migrate to new version topic.
4. **RETIRED / DECOMMISSIONED:** Topic deleted after consumer migration audit confirms zero traffic.\n