# Module 33 — Condition Evaluator Engine & Type-Safe Matching

## 1. Engine Responsibilities
The `ConditionEvaluator` component parses and executes declarative conditions against event payloads without runtime scripting engines.

```mermaid
flowchart LR
    EventPayload["Inbound Event Payload (Map)"] --> Parser["Payload Parser"]
    RuleConditions["Conditions JSON (DSL)"] --> Validator["Condition Validator"]
    Validator --> ClauseLoop["Clause Iterator"]
    Parser --> Matcher["Type-Aware Value Matcher"]
    ClauseLoop --> Matcher
    Matcher --> Result{"All Clauses Match?"}
    Result -- Yes --> TrueResult["Return TRUE (Eligible)"]
    Result -- No --> FalseResult["Return FALSE (Skip Rule)"]
```

## 2. Evaluation Logic
1. **Empty/Trivial Condition Handling:**
   If `conditionsJson` is null, empty string, `[]`, or `{}`, the evaluation trivially returns `true`.
2. **Payload Extraction:**
   Field lookups extract primitive types (String, Number, Boolean) from the incoming JSON payload.
3. **Type-Aware Comparisons:**
   - For numerical operators (`GREATER_THAN`, `LESS_THAN`, etc.), string values are parsed to `BigDecimal` to ensure decimal precision (e.g. `85.5 > 80`).
   - For string operators (`CONTAINS`, `EQUALS`), case-insensitive collation is applied.
   - For `IN` operations, the comma-separated target is tokenized into a trimmed set.
4. **Idempotence & Safety:**
   Condition evaluation never mutates the rule entity, payload, or execution record. It is completely side-effect free.

