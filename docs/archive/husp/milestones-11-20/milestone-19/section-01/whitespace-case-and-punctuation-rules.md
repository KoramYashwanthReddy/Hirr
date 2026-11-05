# Module 19 — Whitespace, Case, and Punctuation Rules

## 1. Deterministic Whitespace Handling
- All Unicode whitespace and space-separator characters (`Character.isWhitespace(cp)` or `Character.isSpaceChar(cp)`, including `\t`, `\n`, `\r`, `\u00A0` NBSP, `\u2000`–`\u200A`, and `\u3000` ideographic space) are mapped to standard ASCII space (`0x20`).
- Leading and trailing spaces are trimmed, and consecutive spaces are collapsed to a single ASCII space (`' '`).
- Inputs containing only whitespace or invisible characters yield `QueryNormalizationOutcome.EMPTY_AFTER_NORMALIZATION`.

## 2. Locale-Independent Case Policy
- **Display Preservation**: `canonicalDisplayQuery` preserves the caller's original letter case (`"SENIOR IT ARCHITECT"` -> `"SENIOR IT ARCHITECT"`).
- **Matching & Token Lowercasing**: `normalizedMatchingQuery` and `tokens` use `String.toLowerCase(Locale.ROOT)` exclusively.
- Verified under Turkish locale (`tr-TR`) to ensure `I` is deterministically lowercased to ASCII `i` (never dotless `ı`), matching OpenSearch's default `lowercase` token filter.

## 3. Deliberate Punctuation and Technical Symbol Policy
1. **Typographic Unification**:
   - Curly single quotes / apostrophes (`\u2018`, `\u2019`, `\u201B`, `\u02BC`, `` ` ``) -> `'`.
   - Curly double quotes (`\u201C`, `\u201D`, `\u00AB`, `\u00BB`) -> `"`.
   - En-dash, em-dash, horizontal bar, minus sign (`\u2010`–`\u2015`, `\u2212`) -> `-`.
2. **Preserved Technical & Domain Symbols**:
   - Trailing `+` (up to 2) and `#` (up to 1) attached to alphanumeric characters: `C++`, `G++`, `A+`, `C#`, `F#`.
   - Leading `.` immediately followed by alphanumeric characters: `.NET`, `.env`.
   - Internal `.`, `-`, `/`, `'`, `@`, `_` within tokens: `Node.js`, `21.0.2`, `full-stack`, `cloud-native`, `CI/CD`, `O'Reilly`, `bachelor's`.
3. **Word Separation Guarantee (No Accidental Concatenation)**:
   - Multi-dash (`--+`) or multi-dot (`..+`) sequences directly between word characters (e.g., `Java---Spring...Boot`) are converted to a space separator (`Java Spring Boot`) so distinct words are never concatenated.
4. **Decorative & Standalone Noise Punctuation**:
   - Repeated decorative punctuation (`!!!!`, `????`) is capped at `maxRepeatedPunctuation` (default `1`, or `2` for `+`).
   - Outer decorative wrappers (`(`, `)`, `[`, `]`, `,`, `;`, `:`, `!`, `?`, `"`) are stripped from lexical tokens.
   - Standalone tokens containing no letters or digits (`...`, `---`, `&`, `!?`) are omitted from `tokens`.

