# Module 19 — Unicode and Character Policy

## 1. Canonical Normalization Form (`NFC`)
`DefaultSearchQueryNormalizer` applies **Unicode Normalization Form C (`java.text.Normalizer.Form.NFC`)** after stripping invisible/control characters:
- Canonically decomposed sequences (NFD, such as `e` + `\u0301` combining acute accent or `u` + `\u0308` combining diaeresis) are composed into their canonical precomposed code points (`é` `\u00E9`, `ü` `\u00FC`).
- Compatibility decomposition (`NFKC` / `NFKD`) is deliberately avoided globally so superscripts, subscripts, and semantic symbol distinctions are not inadvertently altered, while targeted fullwidth technical symbols (`\uFF0B` `＋`, `\uFF03` `＃`, `\uFF0E` `．`) are explicitly mapped to ASCII `+`, `#`, `.`.

## 2. Invisible and Control Character Policy
During the single-pass code-point scan (`sanitizeAndUnifyCodePoints`), the following categories are stripped:
- ISO Control characters (`Character.isISOControl(cp)` / Unicode `Cc`: `\u0000`–`\u001F`, `\u007F`–`\u009F`).
- Unicode Format characters (`Character.FORMAT` / `Cf`): zero-width space (`\u200B`), zero-width non-joiner (`\u200C`), zero-width joiner (`\u200D`), byte-order mark (`\uFEFF`), and soft hyphen (`\u00AD`).
- Unpaired surrogates (`Cs`), private-use (`Co`), and unassigned (`Cn`) code points.

## 3. Multilingual and Non-Latin Script Preservation
- Non-Latin scripts (Devanagari `बेंगलुरु`, Han/Kanji `東京`, Cyrillic `Москва`, Arabic `القاهرة`, etc.) are preserved intact in `canonicalDisplayQuery`, `normalizedMatchingQuery`, `asciiFoldedQuery`, and `tokens`.
- `asciiFoldedQuery` folds diacritics and ligatures (`é` -> `e`, `ü` -> `u`, `ß` -> `ss`, `æ` -> `ae`, `ø` -> `o`) **only** for characters in `Character.UnicodeScript.LATIN` to match OpenSearch's `asciifolding` filter without corrupting non-Latin combining marks (such as Devanagari vowel matras).
- **Honest Scope Note**: Preserving non-Latin Unicode scripts and space-delimited tokens does not constitute morphological or dictionary-based CJK word segmentation; specialized CJK/Indic morphological analyzers remain future work if multilingual index analyzers are introduced.

