# HUSP Module 76 — Context-Aware Suggestions and Personalization

### 1. Overview

Search suggestions adapt dynamically to the user's active session state, configured preferences (Module 71), and personal search history (Module 73) without compromising deterministic ranking or user privacy.

---

### 2. Preference-Driven Scoring Boosts (Module 71)

When personalized search is enabled:
- **Preferred Locations**: If a user has configured preferred locations (e.g. `Bengaluru`, `Hyderabad`), location suggestions matching these criteria receive an elevated score (`0.93` vs default `0.85`).
- **Preferred Skills**: If a user has configured preferred technical skills (e.g. `Java`, `Spring Boot`), skill suggestions matching these receive an elevated score (`0.95` vs default `0.90`).
- **Deterministic Bounds**: Personalization boosts adjust scores deterministically; they never artificially suppress valid canonical prefix matches.

---

### 3. Contextual Complementary Recommendations (Module 64 & 66)

The `getContextualSuggestions` API computes relevant next-step tokens:
1. **Complementary Skills**:
   - Queries `CanonicalSkillDictionary.getComplementarySkills(selectedSkills, limit)`.
   - Recommends co-occurring technologies (e.g. `Java` -> `Spring Boot`, `Microservices`, `Hibernate`, `Docker`).
2. **Dynamic Filter Facets**:
   - Recommends authorized attributes (`skills:`, `experience:`, `location:`, `employmentType:`).
3. **Related Roles**:
   - Suggests lateral and seniority title variants based on the active role.

---

### 4. Recent Search Suggestions (Module 73)

- Authenticated users receive their recent successful queries when typing matching prefixes.
- On zero-state (focusing on an empty search bar), up to 6 recent searches are surfaced for fast one-click re-execution.
- **Privacy Boundary**: History queries are strictly filtered by authenticated `userId` and `tenantId`. Unauthenticated requests never receive historical queries.

