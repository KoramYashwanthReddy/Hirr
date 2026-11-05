# HUSP Module 76 — Boolean Operator Assistance and AST Grammar

### 1. Overview

Integrating with Module 61 (Boolean Query Parser & AST), Module 76 delivers real-time grammar verification and contextual operator recommendations as users compose Boolean expressions.

---

### 2. Grammar Rules & AST Invariants

1. **Case-Insensitive Operator Normalization**:
   - `and` -> `AND`
   - `or` -> `OR`
   - `not` -> `NOT`
2. **Dangling Operators**:
   - Queries ending with `AND`, `OR`, or `NOT` cannot be parsed into a complete AST.
   - The engine flags: *"Dangling operator at end of query"* and advises next expected tokens (`["TERM", "PHRASE", "(", "NOT"]`).
3. **Leading Binary Operators**:
   - Queries cannot begin with binary operators (e.g. `AND Java` or `OR Python`).
4. **Consecutive Binary Operators**:
   - Queries cannot contain back-to-back operators (e.g. `Java AND OR Python`).
5. **Parenthesis Balance**:
   - Tracks nesting depth; missing closing parentheses trigger immediate syntax feedback.

---

### 3. Next Expected Tokens State Machine

| Parser State / Last Token | Next Expected Tokens | Suggested Operator Shortcuts |
| :--- | :--- | :--- |
| Empty Input | `["TERM", "PHRASE", "(", "NOT"]` | `["AND", "OR", "NOT"]` |
| Term or Phrase | `["AND", "OR", ")", "NOT"]` | `["AND", "OR"]` |
| Binary Operator (`AND`, `OR`) | `["TERM", "PHRASE", "(", "NOT"]` | Terms, Grouping `(` |
| Unary Operator (`NOT`) | `["TERM", "PHRASE", "("]` | Terms, Grouping `(` |
| Open Parenthesis `(` | `["TERM", "PHRASE", "(", "NOT"]` | Terms, Grouping `(` |
| Close Parenthesis `)` | `["AND", "OR", ")"]` | `["AND", "OR"]` |

---

### 4. Boolean Assistance Payload Structure

```json
{
  "query": "Java AND (Spring Boot OR",
  "isValid": false,
  "syntaxError": "Unclosed parenthesis detected (1 missing ')').",
  "nextExpectedTokens": [
    "TERM",
    "PHRASE",
    "(",
    "NOT",
    ")"
  ],
  "suggestedOperators": [],
  "normalizedQuery": "Java AND (Spring Boot OR",
  "unclosedParentheses": 1,
  "unclosedQuotes": false
}
```

