# Module 65 — Field Types and Operator Governance

## 1. Type Governance Matrix
The dynamic filter engine strictly checks that every operator matches the declared `FilterValueType` for the target field.

| FilterValueType | Allowed Operators | Compilation Output |
| :--- | :--- | :--- |
| `TEXT` | `EQUALS`, `CONTAINS`, `STARTS_WITH`, `EXACT_PHRASE` | `field:"value"` or `field:"val*"` |
| `NUMERIC` | `EQUALS`, `>=`, `<=`, `>`, `<`, `BETWEEN` | `field:>=val` or `(field:>=min AND field:<=max)` |
| `DATE` | `EQUALS`, `AFTER`, `BEFORE`, `BETWEEN`, `>=`, `<=` | `field:>="YYYY-MM-DD"` |
| `MULTI_VALUE` | `CONTAINS_ALL`, `CONTAINS_ANY`, `EXCLUDES`, `EQUALS` | `(field:"A" AND field:"B")` or `(field:"A" OR field:"B")` |
| `LOCATION` | `EQUALS`, `CONTAINS`, `STARTS_WITH`, `WITHIN` | `field:"City"` |
| `BOOLEAN` | `EQUALS`, `IS_TRUE`, `IS_FALSE` | `field:true` or `field:false` |
| `ENUM` | `EQUALS`, `CONTAINS_ANY`, `EXCLUDES` | `field:"VAL"` |

## 2. Invalid Operator Rejection
Any attempt to apply an unsupported operator (e.g., numeric `>=` on a `BOOLEAN` field like `easyApply`, or `CONTAINS_ALL` on a non-multi-value text field) is deterministically rejected at validation time with a `400 Bad Request` and descriptive validation message.

