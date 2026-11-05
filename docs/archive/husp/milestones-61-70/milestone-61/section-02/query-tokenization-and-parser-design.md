# HUSP Module 61 — Query Tokenization and Parser Design

## 1. Architectural Component Overview

The HUSP Boolean Query subsystem is implemented in package `com.hyrrapp.search.booleanquery` with strict separation between lexical scanning, recursive descent parsing, semantic validation, and AST translation:

```
[ Raw User Query String ]
          │
          ▼
┌─────────────────────────┐
│ BooleanQueryTokenizer   │  <-- Single-pass character scanner
└──────────┬──────────────┘
           │ List<BooleanQueryToken>
           ▼
┌─────────────────────────┐
│ BooleanQueryParser      │  <-- Recursive-descent LL(1) parser
└──────────┬──────────────┘
           │ BooleanExpressionNode (AST)
           ▼
┌─────────────────────────┐
│ BooleanQueryValidator   │  <-- Complexity limits, pure-negation check, field RBAC
└──────────┬──────────────┘
           │ Validated AST
           ▼
┌─────────────────────────────────┐
│ OpenSearchBooleanQueryTranslator│  <-- Visitor compiling AST to OpenSearch Query
└─────────────────────────────────┘
```

---

## 2. Tokenizer Design (`BooleanQueryTokenizer`)

### 2.1 Scanner Mechanics
- **Single-Pass $O(N)$ Traversal**: Scans characters sequentially without regular expression backtracking, eliminating any possibility of Regular Expression Denial of Service (ReDoS).
- **Technical Token Preservation**: Scans alphanumeric characters and preserves technical symbols (`+`, `#`, `.`, `-`). Words like `C++`, `C#`, `.NET`, `Node.js` are scanned as single uninterrupted `TERM` tokens.
- **Field Prefix Recognition**: Detects `<field>:` patterns (e.g. `skill:Java` or `title:"Backend Engineer"`), tagging the resulting token with `token.fieldQualifier()`.
- **Delimiters & Quotes**:
  - Double quotes `"` trigger phrase scanning until the matching quote. If string ends before closing quote, throws `BooleanQueryValidationException` with character offset.
  - Parentheses `(` and `)` are scanned as `LPAREN` and `RPAREN`.
- **Explicit End of Stream**: Always emits an `EOF` token at the end of the token stream.

---

## 3. Parser Design (`BooleanQueryParser`)

The parser is implemented as a predictive Recursive Descent Parser matching the EBNF grammar:

### 3.1 Method Mapping
- `parseOr()`: Parses sequences of expressions separated by `BooleanTokenType.OR`. Returns an `OrNode` if multiple branches exist, or the direct single child.
- `parseAnd()`: Parses sequences of expressions separated by `BooleanTokenType.AND` or implicit adjacency. Returns an `AndNode` or the direct single child.
- `parseNot()`: Checks for `BooleanTokenType.NOT`. If present, consumes the token and wraps the following primary node in a `NotNode`.
- `parsePrimary()`: Dispatches between:
  - `LPAREN`: Recursively calls `parseOr()`, verifies matching `RPAREN`, and returns a `GroupNode`.
  - `PHRASE`: Returns a `PhraseNode(token.value(), token.fieldQualifier())`.
  - `TERM`: Returns a `TermNode(token.value(), token.fieldQualifier())`.

### 3.2 Error Detection
- Flags unexpected tokens (e.g., `AND`, `OR`, `)` at expression beginnings).
- Detects unclosed parentheses.
- Detects empty grouped expressions (`()`).
- Unconsumed trailing tokens trigger unexpected token errors.

