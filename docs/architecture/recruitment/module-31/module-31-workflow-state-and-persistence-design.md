# Module 31: Workflow State & Persistence Design

## 1. Relational Persistence Schema
Module 31 integrates existing persistence infrastructure with a dedicated reconciliation audit table:

1. **`recruitment_reconciliation_logs` (Module 31):**
   - Captures detected discrepancies, remediation actions, entity targets, and error details.
2. **`saga_instances` & `saga_steps` (Existing Infrastructure):**
   - Stores saga execution state, correlation IDs, current step, and failure payloads.
3. **`outbox_events` & `outbox_consumer_inbox` (Modules 29 & 30):**
   - Captures outbox publication and deduplicated consumer processing.

---

## 2. Table Definition: `recruitment_reconciliation_logs`

```sql
CREATE TABLE recruitment_reconciliation_logs (
    id BIGSERIAL PRIMARY KEY,
    reconciliation_type VARCHAR(64) NOT NULL,
    entity_id BIGINT NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    discrepancy_details TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    remediation_action VARCHAR(64),
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX idx_recruitment_reconciliation_type_status 
    ON recruitment_reconciliation_logs(reconciliation_type, status);

CREATE INDEX idx_recruitment_reconciliation_entity 
    ON recruitment_reconciliation_logs(entity_type, entity_id);

CREATE INDEX idx_recruitment_reconciliation_created_at 
    ON recruitment_reconciliation_logs(created_at);
```

---

## 3. Entity Mapping: `RecruitmentReconciliationLog`
Located in `com.hyrrapp.modules.recruitment.consistency.entity`:

```java
@Entity
@Table(name = "recruitment_reconciliation_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentReconciliationLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciliation_type", nullable = false, length = 64)
    private ReconciliationType reconciliationType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "entity_type", nullable = false, length = 64)
    private String entityType;

    @Column(name = "discrepancy_details", nullable = false, columnDefinition = "TEXT")
    private String discrepancyDetails;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ReconciliationStatus status;

    @Column(name = "remediation_action", length = 64)
    private String remediationAction;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
```

---

## 4. Enumeration Models

### `ReconciliationType`
- `OFFER_ACCEPTANCE_TO_PREHIRE`: Detects accepted offers lacking active pre-hire workflows.
- `FINAL_HIRING_TO_APPLICATION`: Detects confirmed hires whose application status is not `HIRED`.
- `INTERVIEW_CALENDAR_SYNC`: Detects pending or failed external calendar sync records.
- `ONBOARDING_SAGA_STALLED`: Detects stalled or failed onboarding saga instances.

### `ReconciliationStatus`
- `DETECTED`: Discrepancy logged; remediation pending.
- `RESOLVED`: Discrepancy successfully resolved via forward-recovery or authorized compensation.
- `FAILED`: Remediation attempted but encountered an unrecoverable exception.
- `IGNORED`: Discrepancy evaluated and marked benign or manually waived.

### `CompensationEligibility`
- `AUTHORIZED`: The compensation action is permitted and safe for automated execution.
- `REQUIRES_MANUAL_INTERVENTION`: Automated compensation is restricted; HR or admin must confirm.
- `FORBIDDEN_POLICY`: System policy strictly prohibits automated or programmatic reversal.

