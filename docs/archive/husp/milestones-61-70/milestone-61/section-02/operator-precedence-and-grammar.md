# HUSP Module 61 — Operator Precedence and Formal Grammar

## 1. Operator Precedence Hierarchy

The HUSP Boolean Query Parser enforces a strict precedence hierarchy standard across enterprise information retrieval systems:

$$\text{Parentheses } () \quad > \quad \text{NOT (Unary)} \quad > \quad \text{AND (Conjunction)} \quad > \quad \text{OR (Disjunction)}$$

| Precedence | Operator / Construct | Associativity | Description |
| :--- | :--- | :--- | :--- |
| **1 (Highest)** | `(...)` | N/A | Sub-expressions and explicit evaluation overriding |
| **2** | `NOT` | Right-to-left | Unary negation modifying the immediately following operand |
| **3** | `AND` / (implicit space) | Left-to-right | Conjunction requiring both operands |
| **4 (Lowest)** | `OR` | Left-to-right | Disjunction requiring at least one operand |

### Precedence Evaluation Example:
The expression:
```text
Java OR Kotlin AND NOT Android
```
is parsed and evaluated as:
```text
Java OR (Kotlin AND (NOT Android))
```
and NOT as:
```text
((Java OR Kotlin) AND NOT) Android   // WRONG
```

---

## 2. Formal Grammar in Extended Backus-Naur Form (EBNF)

```ebnf
Query              ::= OrExpression EOF ;

OrExpression       ::= AndExpression ( OR AndExpression )* ;

AndExpression      ::= NotExpression ( [ AND ] NotExpression )* ;

NotExpression      ::= NOT PrimaryExpression
                     | PrimaryExpression ;

PrimaryExpression  ::= LPAREN OrExpression RPAREN
                     | FieldScopedExpression
                     | Phrase
                     | Term ;

FieldScopedExpression ::= FIELD_NAME COLON ( Phrase | Term ) ;

Phrase             ::= QUOTE [^"]* QUOTE ;

Term               ::= [a-zA-Z0-9+#_.-]+ ;

OR                 ::= "OR" | "or" | "Or" ;
AND                ::= "AND" | "and" | "And" ;
NOT                ::= "NOT" | "not" | "Not" ;
LPAREN             ::= "(" ;
RPAREN             ::= ")" ;
COLON              ::= ":" ;
QUOTE              ::= '"' ;
```

---

## 3. Ambiguity Resolution & Implicit Conjunction

When two valid primary expressions appear adjacently without an explicit connective (e.g. `Senior "Software Engineer"`), the grammar resolves this via `[ AND ]` in `AndExpression`. 

This guarantees:
1. Natural user typing habits work seamlessly.
2. Legacy keyword queries behave predictably as multi-term conjunctions.
3. Expressions like `Java (Spring OR Quarkus)` parse cleanly as `Java AND (Spring OR Quarkus)`.

