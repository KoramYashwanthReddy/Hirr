# MODULE 05: REQUEST VALIDATION CONVENTIONS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Validation Philosophy & Defense-in-Depth

All input validation occurs on the **server-side before query execution**:
1. **Never Trust Client Inputs**: Input validity is determined by backend constraints, not client-side JavaScript.
2. **Fail Fast with Meaningful Details**: Malformed or bounded violations return HTTP 400 with field-level error mappings.
3. **Strict Query Sanitization**: Unescaped regex operators, wildcard bombs (`*****`), and Lucene reserved characters (`AND`, `OR`, `NOT`, `&&`, `||`, `!`, `(`, `)`, `{`, `}`, `[`, `]`, `^`, `"`, `~`, `*`, `?`, `:`, `\`, `/`) are stripped or escaped before passing to downstream engines.

---

## 2. Parameter Validation Rules

| Validation Target | Rule & Annotation | Error Code | Failure Message |
| :--- | :--- | :--- | :--- |
| **Search Term Length** | `@Size(max = 200)` | `INVALID_PARAMETER` | `Search query exceeds maximum permitted length of 200 characters` |
| **Negative Page** | `@Min(0)` | `INVALID_PARAMETER` | `Page index must not be negative` |
| **Max Page Depth** | `@Max(500)` | `INVALID_PARAMETER` | `Deep pagination limit exceeded. Maximum page index is 500` |
| **Page Size Bounds** | `@Min(1) @Max(50)` | `INVALID_PARAMETER` | `Page size must be between 1 and 50` |
| **Salary Min / Max** | `salaryMin <= salaryMax` | `INVALID_PARAMETER` | `Minimum salary cannot exceed maximum salary` |
| **Enum Constraints** | `@Pattern / Custom validator` | `INVALID_PARAMETER` | `Invalid enum value for parameter` |
| **Recent Search Body** | `@NotBlank query` | `VALIDATION_ERROR` | `Search query is required to record history` |

---

## 3. Query Sanitization Algorithm

```java
public static String sanitizeQueryTerm(String rawQuery) {
    if (rawQuery == null || rawQuery.isBlank()) {
        return "";
    }
    // Trim whitespace and limit to max 200 characters
    String trimmed = rawQuery.trim();
    if (trimmed.length() > 200) {
        trimmed = trimmed.substring(0, 200);
    }
    // Remove control characters (ASCII 0-31 and 127)
    trimmed = trimmed.replaceAll("[\\p{Cntrl}]", "");
    // Collapse repeating whitespace
    trimmed = trimmed.replaceAll("\\s+", " ");
    return trimmed;
}
```

