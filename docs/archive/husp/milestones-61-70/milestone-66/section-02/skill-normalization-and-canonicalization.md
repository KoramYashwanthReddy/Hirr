# Module 66: Skill Normalization and Canonicalization

## 1. Overview and Objectives

Recruitment search inputs and candidate resumes exhibit high variance in whitespace, casing, punctuation, and terminology. The skill matching engine must normalize raw strings into predictable forms while strictly **preserving technical symbols and acronyms** where characters carry semantic meaning (such as `+`, `#`, `.`, `/`).

---

## 2. Technical Normalization Pipeline

The normalization process implemented in `SkillTaxonomyRegistry.normalize()` follows a 5-step deterministic pipeline:

```
[Raw Input: "  .NET 8 / C# (Microservices)  "]
             |
             v
   1. Null & Whitespace Trim
             |
             v
   2. Lowercase Invariant Conversion (Locale.ROOT)
             |
             v
   3. Special Token Preservation Guardrails:
      - Preserve: c++, c#, .net, ci/cd, node.js, vue.js, next.js
             |
             v
   4. Punctuation Cleanup & Whitespace Collapsing:
      - Replace extraneous brackets, parens, hyphens, slashes
             |
             v
   5. Canonical Resolution:
      - Map normalized token to authoritative canonical entry
             |
             v
[Canonical Output: ".net"]
```

---

## 3. Preserved Semantic Symbols & Edge Cases

| Symbol / Pattern | Examples | Risk if Stripped | Handling Rule |
| :--- | :--- | :--- | :--- |
| **`+`** (Plus) | `c++` | Would collapse into `c`, losing C++ distinction | Preserved in tokens matching `c++` |
| **`#`** (Hash) | `c#`, `f#` | Would collapse into `c`, losing C# distinction | Preserved in tokens matching `c#`, `f#` |
| **`.`** (Dot) | `.net`, `node.js`, `vue.js`, `next.js` | Would collapse into `net`, `nodejs`, losing dot identity | Preserved for dot-prefixed technologies and `.js` frameworks |
| **`/`** (Slash) | `ci/cd`, `tcp/ip` | Would split into `ci` and `cd` | Preserved for recognized slash-compounds |
| **Hyphens** | `spring-boot`, `react-native` | Inconsistent hyphen usage | Hyphens collapsed to single spaces for canonical lookup |

---

## 4. Canonical Term Resolution

When a candidate skill or job requirement enters the engine, it is looked up against the server-governed synonym registry:

1. **Exact Canonical Match**: If the normalized input matches a registered canonical key, it resolves immediately with matching method `CANONICAL` or `EXACT`.
2. **Synonym Alias Match**: If the normalized input matches a known synonym alias (e.g., `golang` $\rightarrow$ `Go`, `k8s` $\rightarrow$ `Kubernetes`, `postgres` $\rightarrow$ `PostgreSQL`), it maps to the canonical key with method `CONFIGURED_SYNONYM`.
3. **Unrecognized / Novel Skill**: If no synonym or canonical key exists, the normalized token is retained verbatim as a self-canonical term, allowing custom and emerging technologies to be evaluated safely.
