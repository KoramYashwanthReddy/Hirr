# HUSP Module 62 — Known Gaps and Blockers

## 1. Scope Boundaries & Intentional Gaps

In accordance with strict enterprise governance, the canonical 85-module roadmap, and Module 62 specifications, the following capabilities are explicitly outside the scope of Module 62 and are addressed in future modules:

1. **Probabilistic / LLM Query Expansion**:
   - Explicitly prohibited in Module 62. The system does not guess synonyms outside `NaturalLanguageEntityDictionary`. Future modules (e.g. Module 64 / 65) explore semantic vector search via OpenSearch k-NN embeddings while preserving deterministic safety.
2. **Dynamic Vocabulary Auto-Learning**:
   - The entity dictionary is currently statically governed in code and configuration (`NaturalLanguageEntityDictionary` and `application.yml`). Dynamic dictionary updates via database and admin UI are planned for later configuration management modules.
3. **Cross-Lingual Query Parsing**:
   - Current natural language templates are optimized for English-language recruitment prose. Multi-language natural phrasing (e.g. German, French, Hindi) is planned for internationalization modules.
4. **Voice / Speech Query Transcriptions**:
   - Voice search and audio processing are outside the scope of Module 62.

---

## 2. Blockers & Technical Debt

- **Zero Blockers**: All deliverables for Module 62 have been implemented, verified, tested, and documented.
- **Zero Regressions**: No existing search features, security invariants, or tests were broken.
- **Build Status**: Fully clean on Java 21 Spring Boot backend and vanilla modern JS frontend.

