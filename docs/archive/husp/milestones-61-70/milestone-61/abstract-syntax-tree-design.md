# HUSP Module 61 — Abstract Syntax Tree (AST) Design

## 1. AST Class Hierarchy

The AST nodes are located in `com.hyrrapp.search.booleanquery.ast`. All nodes implement the `BooleanExpressionNode` interface and support the Visitor pattern via `accept(BooleanQueryVisitor<R> visitor)`.

```
                    ┌────────────────────────┐
                    │  BooleanExpressionNode │
                    └───────────▲────────────┘
                                │
       ┌────────────────────────┼────────────────────────┐
       │                        │                        │
┌──────────────┐         ┌──────────────┐         ┌──────────────┐
│   TermNode   │         │  PhraseNode  │         │  GroupNode   │
└──────────────┘         └──────────────┘         └──────────────┘
       │                        │                        │
┌──────────────┐         ┌──────────────┐         ┌──────────────┐
│   AndNode    │         │    OrNode    │         │   NotNode    │
└──────────────┘         └──────────────┘         └──────────────┘
```

---

## 2. Node Specifications

### 2.1 `TermNode`
- **Fields**: `String value`, `String fieldQualifier`.
- **Purpose**: Represents a single atomic word (e.g., `Java`, `skill:Kafka`).
- **Visitor Hook**: `visitor.visit(TermNode node)`.

### 2.2 `PhraseNode`
- **Fields**: `String phrase`, `String fieldQualifier`.
- **Purpose**: Represents an exact quoted sequence of words (e.g., `"Spring Boot"`, `title:"Lead Architect"`).
- **Visitor Hook**: `visitor.visit(PhraseNode node)`.

### 2.3 `AndNode`
- **Fields**: `List<BooleanExpressionNode> children`.
- **Purpose**: Represents logical conjunction. Flattens chained `AND` operations into a single n-ary list.
- **Visitor Hook**: `visitor.visit(AndNode node)`.

### 2.4 `OrNode`
- **Fields**: `List<BooleanExpressionNode> children`.
- **Purpose**: Represents logical disjunction. Flattens chained `OR` operations into an n-ary list.
- **Visitor Hook**: `visitor.visit(OrNode node)`.

### 2.5 `NotNode`
- **Fields**: `BooleanExpressionNode child`.
- **Purpose**: Unary logical negation of its child expression.
- **Visitor Hook**: `visitor.visit(NotNode node)`.

### 2.6 `GroupNode`
- **Fields**: `BooleanExpressionNode expression`.
- **Purpose**: Preserves grouped sub-expression boundaries established by parentheses `(...)`.
- **Visitor Hook**: `visitor.visit(GroupNode node)`.

---

## 3. Visitor Pattern Implementations

The AST supports clean separation of operations via `BooleanQueryVisitor<R>`:
1. **`BooleanQueryValidator`**: AST visitor that traverses the tree, counting nesting depth, checking OR/NOT clause quotas, detecting pure negations, and enforcing field access policies.
2. **`OpenSearchBooleanQueryTranslator`**: AST visitor that compiles the tree into immutable OpenSearch Java Client `Query` structures.

