# MODULE 09: INDEX CONFIGURATION AND PROVISIONING

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This specification documents the configuration management and automated provisioning lifecycle for the `hirrapp_companies_v1` index in OpenSearch. Provisioning is implemented via `CompanyIndexProvisioner`, providing idempotent, non-destructive index setup, read/write alias bindings, and zero-dependency graceful degradation.

---

## 2. Configuration & Resource Naming Constants

All index names, aliases, and schema paths are centralized in `CompanyIndexDefinition`:

| Constant | Value | Purpose |
| :--- | :--- | :--- |
| `INDEX_NAME` | `hirrapp_companies_v1` | Physical versioned index in OpenSearch cluster. |
| `READ_ALIAS` | `hirrapp_companies_read` | Logical alias utilized by all search queries and aggregations. |
| `WRITE_ALIAS` | `hirrapp_companies_write` | Logical alias utilized for indexing and document mutations. |
| `SCHEMA_VERSION`| `1` | Schema version tracked in document envelopes. |
| `MAPPING_RESOURCE`| `opensearch/mappings/companies-index-v1.json` | Classpath resource containing settings and mappings. |

---

## 3. Provisioning State Machine

The `CompanyIndexProvisioner` executes during service startup (or manual administration) following this sequence:

```mermaid
flowchart TD
    Start[Provisioning Triggered] --> CheckEnabled{search.opensearch.enabled?}
    CheckEnabled -- No --> Skip[Return SKIPPED_DISABLED]
    CheckEnabled -- Yes --> CheckClient{OpenSearchClient bean present?}
    CheckClient -- No --> ClientError[Return ERROR]
    CheckClient -- Yes --> LoadSchema[Load & Validate companies-index-v1.json]
    LoadSchema --> CheckExists{client.indices.exists hirrapp_companies_v1?}
    CheckExists -- Yes --> AlreadyExists[Return ALREADY_EXISTS: Preserved without modification]
    CheckExists -- No --> CreateIndex[Create Index with Settings, Mappings & Aliases]
    CreateIndex --> Created[Return CREATED: Success]
    CreateIndex -- Exception --> ClusterError[Catch Exception, Log Diagnostics, Return ERROR]
```

---

## 4. Non-Destructive Invariant

* **Zero Data Loss Guarantee**: Under no circumstance does `CompanyIndexProvisioner` delete, truncate, or recreate an existing index.
* If `hirrapp_companies_v1` is detected on the cluster, provisioning terminates immediately with status `ALREADY_EXISTS`.
* Future schema migrations will leverage blue/green index provisioning (e.g., creating `hirrapp_companies_v2` and pointing aliases after backfill).

---

## 5. Zero-Dependency Resilience

When running in local development or test profiles without an active OpenSearch cluster (`search.opensearch.enabled=false`):
* `CompanyIndexProvisioner.provisionIndex()` returns `ProvisioningResult(SKIPPED_DISABLED, "hirrapp_companies_v1", ...)` with `success=true`.
* The application context boots up cleanly without attempting cluster network connections.

