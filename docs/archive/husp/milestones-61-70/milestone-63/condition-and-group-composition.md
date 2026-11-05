# HirrApp Unified Search Platform (HUSP) — Module 63
## Condition and Group Composition Architecture

### 1. Overview
The visual query builder constructs expressions as hierarchical trees of conditions and nested groups. This tree-structured data model allows arbitrary logical complexity while remaining strictly bounded by deterministic validation limits.

### 2. Data Model Hierarchy

```mermaid
classDiagram
    class StructuredQueryBuilderRequest {
        +SearchDomain domain
        +ConditionGroupDto rootGroup
        +Integer page
        +Integer size
        +String sort
    }

    class ConditionGroupDto {
        +LogicalCombinator combinator
        +boolean negated
        +List~ConditionRuleDto~ conditions
        +List~ConditionGroupDto~ groups
    }

    class ConditionRuleDto {
        +String field
        +QueryBuilderOperator operator
        +String value
        +String secondaryValue
        +boolean negated
    }

    class LogicalCombinator {
        <<enumeration>>
        AND
        OR
    }

    StructuredQueryBuilderRequest --> ConditionGroupDto : rootGroup
    ConditionGroupDto --> LogicalCombinator : combinator
    ConditionGroupDto "1" *-- "*" ConditionRuleDto : conditions
    ConditionGroupDto "1" *-- "*" ConditionGroupDto : nested groups
```

### 3. Tree Composition Rules
1. **Root Group**: Every search expression begins with a single `rootGroup`.
2. **Combinator Scope**: Every group specifies a `combinator` (`AND` or `OR`) that governs how its immediate `conditions` and child `groups` are combined.
3. **Group Negation**: Setting `negated = true` on a group applies logical negation (`NOT (...)`) to the entire grouped sub-tree.
4. **Rule Negation**: Setting `negated = true` on an individual rule applies negation (`NOT (rule)`) to that single condition.
5. **Secondary Values**: Required when using the `BETWEEN` operator (e.g. `experience BETWEEN 3 AND 7`).
6. **Unary Operators**: Operators like `EXISTS` and `NOT_EXISTS` evaluate presence without requiring a value parameter.

### 4. Recursive Compilation Example

Consider a recruiter searching for Java or Kotlin engineers with $\ge 3$ years experience, excluding candidates located in Mumbai:

```json
{
  "domain": "CANDIDATE",
  "rootGroup": {
    "combinator": "AND",
    "negated": false,
    "conditions": [
      { "field": "experience", "operator": "GREATER_THAN_OR_EQUAL", "value": "3", "negated": false },
      { "field": "location", "operator": "EQUALS", "value": "Mumbai", "negated": true }
    ],
    "groups": [
      {
        "combinator": "OR",
        "negated": false,
        "conditions": [
          { "field": "skills", "operator": "CONTAINS", "value": "Java", "negated": false },
          { "field": "skills", "operator": "CONTAINS", "value": "Kotlin", "negated": false }
        ],
        "groups": []
      }
    ]
  }
}
```

#### Compilation Output:
- **Human-Readable Expression**:
  ```text
  (Experience >= 3 AND NOT (Location = "Mumbai") AND (Skills contains "Java" OR Skills contains "Kotlin"))
  ```
- **Compiled Module 61 Boolean Query**:
  ```text
  (experience:>=3 AND NOT location:"Mumbai" AND (skills:"Java" OR skills:"Kotlin"))
  ```

### 5. Architectural Guardrails
- **Maximum Depth**: 5 levels (depth check starts at root level 1; child groups increment depth).
- **Maximum Condition Count**: 32 total atomic rules summed across all nodes in the tree.
- **Empty Group Elimination**: Groups containing neither conditions nor non-empty child groups are safely evaluated to neutral matchers without generating syntactic errors.

