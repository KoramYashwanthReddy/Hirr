# MODULE 11: PROVISIONING AND VALIDATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This specification documents the centralized provisioning orchestration, pre-flight schema validation, idempotency guarantees, and destructive-operation safeguards implemented in `SearchIndexLifecycleManager`.

---

## 2. Multi-Family Provisioning Orchestration

The `SearchIndexLifecycleManager` orchestrates safe cluster provisioning across all four canonical index families:
* `CANDIDATE` $\rightarrow$ `CandidateIndexProvisioner`
* `JOB` $\rightarrow$ `JobIndexProvisioner`
* `COMPANY` $\rightarrow$ `CompanyIndexProvisioner`
* `DOCUMENT` $\rightarrow$ `DocumentIndexProvisioner`

### Execution Sequence (`provisionAll()`):
```mermaid
sequenceDiagram
    participant Manager as SearchIndexLifecycleManager
    participant Registry as CanonicalIndexRegistry
    participant Provisioner as Domain Index Provisioner
    participant Cluster as OpenSearch Cluster

    Manager->>Registry: Set state -> PROVISIONING
    Manager->>Provisioner: Execute provisionIndex()
    Provisioner->>Provisioner: Validate strict dynamic mapping & prohibited fields
    Provisioner->>Cluster: Check index existence (non-destructive)
    alt Index does not exist
        Provisioner->>Cluster: Create index + settings + mappings + aliases
        Provisioner-->>Manager: Return CREATED
    else Index already exists
        Provisioner-->>Manager: Return ALREADY_EXISTS (preserved)
    end
    Manager->>Registry: Update state -> ACTIVE with audit message
```

---

## 3. Idempotency & Non-Destructive Invariants

1. **Zero Data Loss Guarantee**: Under no operational condition does provisioning delete, recreate, or purge existing indices. If an index exists on the cluster, it is preserved without modification.
2. **Destructive Guard Implementation**:
   * `SearchIndexLifecycleManager.deleteIndexProtected(family)` strictly checks `registry.isDestructiveOperationPermitted()`.
   * By default, this flag is `false`. Attempted deletions throw `UnsupportedOperationException`.
   * Only an authenticated operational override can toggle this permission, ensuring indices cannot be wiped by accidental scripts or startup crashes.

---

## 4. Zero-Dependency Graceful Fallback

When running in local developer setups or automated CI test environments without a running OpenSearch cluster (`search.opensearch.enabled=false`):
* All provisioners return `SKIPPED_DISABLED` with `success=true`.
* `SearchIndexLifecycleManager` updates registry states to `ACTIVE` with a clear zero-dependency diagnostic.
* Service starts up cleanly without throwing cluster connection timeouts.

