# HirrApp Unified Search Platform (HUSP) — Module 63
## Query Schema Versioning, Compatibility, and Migration

### 1. Schema Versioning Architecture
To prevent future architectural debt as field definitions, operators, or condition representations evolve, every saved query record in `search_saved_queries` explicitly tracks a `schema_version` integer column.

```json
{
  "schema_version": 1,
  "domain": "CANDIDATE",
  "rootGroup": {
    "combinator": "AND",
    "negated": false,
    "conditions": [
      {
        "field": "skills",
        "operator": "CONTAINS",
        "value": "Java",
        "negated": false
      }
    ],
    "groups": []
  }
}
```

### 2. Version Evolution Strategy

| Schema Version | Introduced In | Characteristics |
| :--- | :--- | :--- |
| **Version 1** | Module 63 | Baseline tree model (`ConditionGroupDto`, `ConditionRuleDto`, `LogicalCombinator`, `QueryBuilderOperator`). Atomic condition rules with optional secondary values and negation. |
| **Version 2** (Future-Proofed) | Planned / Future | Support for proximity operators, geospatial radius filters (`geo_distance`), and dynamic score weighting multipliers per group. |

### 3. Forward and Backward Compatibility Rules
1. **Unknown Field Tolerance**: If a future version introduces optional fields into `ConditionRuleDto`, Jackson object mappers are configured with `FAIL_ON_UNKNOWN_PROPERTIES = false`, preventing runtime deserialization failures on legacy nodes.
2. **Deterministic Fallbacks**: If an operator or field is deprecated or renamed in a future release, the deserializer can map the legacy identifier to the canonical modern replacement during validation.
3. **Lazy Schema Migration**: When an older schema version (e.g. Version 1) is loaded, edited, and resaved, the application updates `schema_version` to the current active release version, applying any required schema structural upgrades without requiring risky batch database migrations.
4. **Permanent JSON Immutability**: Raw queries are stored with their pre-compiled `compiled_boolean_query` and `human_readable_expression` snapshots, ensuring that historical records retain readability even if index mappings undergo modifications.

