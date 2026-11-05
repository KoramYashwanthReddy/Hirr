# HUSP Module 77 — Safe Rendering and XSS Defense

## Strict HTML Sanitization, Segment Decomposition, and Injection Mitigation

### 1. Cross-Site Scripting (XSS) Risks in Search Highlighting

Search highlighting is historically one of the most vulnerable surfaces for both **Stored XSS** and **Reflected XSS**:
- **Stored XSS**: A malicious candidate enters `<script>alert('XSS')</script>` or `<img src=x onerror=stealToken()>` into their headline or profile summary.
- **Reflected XSS**: A malicious actor crafts a search URL with `<svg onload=...>` query parameters. If a highlighter blindly interpolates user input with `<mark>` tags and renders via `innerHTML`, the malicious payload executes in the recruiter's authenticated browser session.

---

### 2. Defense-in-Depth Sanitization Pipeline

To eliminate XSS risks entirely, Module 77 implements a multi-layer defense-in-depth model:

#### Layer 1: Mandatory Entity Escaping Before HTML Construction
In both Java backend (`ContextualSnippetGenerator`) and JavaScript frontend (`search.js`), text is never treated as trusted HTML:
```java
private String escapeHtml(String text) {
    if (text == null) return "";
    return text.replace("&", "&amp;")
               .replace("<", "&lt;")
               .replace(">", "&gt;")
               .replace("\"", "&quot;")
               .replace("'", "&#39;");
}
```
Only after all matched substrings and intervening non-matched text are strictly escaped are the controlled `<mark class="srch-hl ...">` tags applied:
```java
// Safe assembly
out.append("<mark class=\"srch-hl srch-hl-").append(typeToken).append("\">")
   .append(escapeHtml(matchedText))
   .append("</mark>");
```

#### Layer 2: Structured Segment Representation (`HighlightSegmentDto`)
For maximum security, consumers are not required to inject HTML strings. The API provides parsed structured segments:
```json
{
  "segments": [
    { "text": "Senior Developer ", "matched": false },
    { "text": "Java", "matched": true, "matchType": "KEYWORD", "term": "java" },
    { "text": " specialist", "matched": false }
  ]
}
```
Frontend renderers can create native DOM `document.createElement('span')` and `document.createElement('mark')` nodes, setting `node.textContent` without invoking `innerHTML` parsing.

#### Layer 3: CSS Attribute & Tag Hardening
The highlighting CSS specifies:
- Explicit font color and background color combinations with high contrast ratios complying with WCAG 2.1 AA.
- `box-decoration-break: clone` and `-webkit-box-decoration-break: clone` to ensure highlighting renders cleanly across line breaks without visual artifacts.

