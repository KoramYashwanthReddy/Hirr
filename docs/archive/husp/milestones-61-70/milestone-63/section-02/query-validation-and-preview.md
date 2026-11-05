# HirrApp Unified Search Platform (HUSP) — Module 63
## Query Validation Engine and Real-Time Preview

### 1. Overview
The Query Validation Engine ensures that visually constructed query trees are mathematically sound, role-authorized, and structurally bounded before any search request reaches the OpenSearch cluster or is saved to PostgreSQL.

### 2. Validation Pipeline Steps
Validation is executed via `QueryBuilderCompilerAndValidator.validateAndPreview(request, userRole)` and performs the following checks:

```mermaid
flowchart TD
    REQ[StructuredQueryBuilderRequest] --> DEPTH[Check Nesting Depth <= 5]
    DEPTH --> COUNT[Check Total Conditions <= 32]
    COUNT --> FIELDS[Validate Field Identifiers against Registry]
    FIELDS --> ROLES[Verify Field Role Access Requirements]
    ROLES --> OP_COMPAT[Check Operator Compatibility with Field Type]
    OP_COMPAT --> VAL_TYPE[Validate Values vs Field Types]
    VAL_TYPE --> COMP_STR[Compile to Human-Readable & Boolean Query]
    COMP_STR --> AST_PARSE[Parse Compiled Query via Module 61 AST]
    AST_PARSE --> PREVIEW[Return QueryBuilderPreviewDto]
```

### 3. Guardrail Enforcement Details

#### 3.1. Complexity Limits
- **Maximum Depth**:
  ```java
  private int computeDepth(ConditionGroupDto group) {
      if (group == null) return 0;
      int maxChildDepth = 0;
      if (group.getGroups() != null) {
          for (ConditionGroupDto child : group.getGroups()) {
              maxChildDepth = Math.max(maxChildDepth, computeDepth(child));
          }
      }
      return 1 + maxChildDepth;
  }
  ```
  If `computeDepth(rootGroup) > 5`, validation immediately fails with:
  `"Query depth exceeds maximum permitted limit of 5 levels."`

- **Condition Count**:
  ```java
  private int countConditions(ConditionGroupDto group) {
      if (group == null) return 0;
      int count = group.getConditions() != null ? group.getConditions().size() : 0;
      if (group.getGroups() != null) {
          for (ConditionGroupDto child : group.getGroups()) {
              count += countConditions(child);
          }
      }
      return count;
  }
  ```
  If `countConditions(rootGroup) > 32`, validation fails with:
  `"Total conditions (33) exceeds maximum allowed limit of 32."`

#### 3.2. Role-Based Permission Validation
When validating candidate or job fields:
```java
if (desc.isRequiresRecruiterOrAdmin() && !isRecruiterOrAdmin(userRole)) {
    throw new QueryBuilderValidationException(
        "Access denied: field '" + rule.getField() + "' requires recruiter or admin privileges."
    );
}
```
If a standard candidate or unauthenticated user crafts a payload containing `salaryExpectation`, the server blocks the request with a descriptive error.

#### 3.3. Type & Value Validation
- **Numeric Fields (`NUMBER`)**: The value must be parsable as a `Double` or `Long`. Non-numeric input (e.g. `value: "abc"`) triggers:
  `"Field 'experience' requires a numeric value, but got: abc"`
- **Date Fields (`DATE`)**: The value must conform to standard ISO formats (e.g. `2026-11-02` or `2026-11-02T10:00:00Z`).
- **Between Operators (`BETWEEN`)**: `secondaryValue` must be non-null, non-blank, and type-compatible. For numbers, `secondaryValue >= value` is verified.

### 4. Dual Preview Model (`QueryBuilderPreviewDto`)
The validation response returns:
```json
{
  "valid": true,
  "humanReadable": "(Skills contains \"Java\" AND Experience >= 3)",
  "compiledBooleanQuery": "(skills:\"Java\" AND experience:>=3)",
  "astValid": true,
  "validationMessages": []
}
```
- `humanReadable`: Displayed in the UI's prominent summary card so users understand their search logic in plain English.
- `compiledBooleanQuery`: Rendered in the code inspection pill for advanced users and developers.
- `astValid`: Confirms that the compiled query successfully parsed into a Module 61 AST.

