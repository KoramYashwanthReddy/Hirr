# Module 21 — Language and Locale Support

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 21 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Supported Locale Scope

- **Active Governed Locale:** English (`en`) recruitment and software-engineering terminology, aligned with the OpenSearch analyzer chain (`hirrapp_text_index_analyzer` / `hirrapp_text_search_analyzer`) verified in Module 08 and Module 19.
- **Locale Validation:** `GovernedSynonymDictionary` validates the `locale` attribute on every `SynonymRule` (`SUPPORTED_LOCALES = Set.of("en")`) using `Locale.ROOT` case-folding.
- **Unicode & Diacritic Compatibility:** All synonym terms and user queries pass through Module 19 (`DefaultSearchQueryNormalizer`) using Unicode `NFC` normalization and deterministic Latin diacritic folding (`Café` -> `cafe`, `München` -> `munchen`) prior to synonym lookup and typo evaluation.
- **Non-Latin Script Safety:** Non-Latin alphabetic tokens pass safely through `Character.isLetter(ch)` checks without corruption, while never falsely matching Latin vocabulary entries due to the first-character anchor (`token.charAt(0) == target.charAt(0)`).

