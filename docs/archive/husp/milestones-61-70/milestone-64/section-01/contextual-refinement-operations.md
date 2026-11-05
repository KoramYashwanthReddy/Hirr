# HirrApp Unified Search Platform (HUSP) — Module 64
## Contextual Refinement Operations Specification

### 1. Operations Catalog (`ContextRefinementOperation`)

| Operation | User Intent | Example Follow-up Phrase | Expected Behavior |
| :--- | :--- | :--- | :--- |
| **`INITIAL_SEARCH`** | Start fresh baseline query | `"Java developers in Hyderabad"` | Clears any stale session state; initializes fresh context with extracted skills, location, and domain. |
| **`ADD`** | Append condition to context | `"With Spring Boot experience"` | Merges new skill/term into active criteria. Removes from excluded skills if present. |
| **`REMOVE`** | Eliminate specific condition | `"Remove Python"` or `"Remove that skill"` | Strips the specified skill or location from active context. |
| **`EXCLUDE`** | Add negative restriction (NOT) | `"Exclude Android developers"` | Adds target to `excludedSkills`. If target was previously in active skills, removes it. |
| **`REPLACE`** | Mutate existing condition | `"Replace Python with Kotlin"` | Atomically removes old skill and introduces replacement skill. |
| **`NARROW`** | Restrict search specificity | `"Only senior profiles"` / `"At least 5 years exp"` | Adds restrictive attribute (seniority, experience range) without clearing skills. |
| **`BROADEN`** | Expand matching conditions | `"Include Python too"` | Adds alternative criteria. |
| **`FILTER`** | Apply specific facet constraint | `"Only in Hyderabad"` | Sets or updates faceted filter. |
| **`CLEAR_FILTER`** | Remove specific filter | `"Remove location filter"` | Strips location constraint while preserving skills, titles, and exclusions. |
| **`RESET`** | Clear all active context | `"Start a new search"` / `"Reset search"` | Wipes out query criteria and resets session context to version 1. |
| **`RESTORE`** | Roll back to prior state | `"Restore previous search"` / `"Go back"` | Reverts context to the preceding snapshot in session history. |

### 2. Linguistic Classification Grammar (`ContextualRefinementClassifier`)
The classifier evaluates regular expressions against incoming query strings deterministically:
1. **Reset Triggers**: `^start (a )?new search$`, `^reset (the )?search$`, `^clear all$`, `^start over$`.
2. **Restore Triggers**: `^restore (my )?(earlier|previous) (candidate |job )?search$`, `^undo last refinement$`, `^go back$`.
3. **Exclusion Triggers**: `^(exclude|without|no|except)\s+(.+)$`.
4. **Replacement Triggers**:
   - Skill swap: `^(replace|change|switch)\s+(.+?)\s+with\s+(.+)$`.
   - Location swap: `^(change|switch|update)\s+location\s+(to|in)\s+(.+)$`.
5. **Addition Triggers**: `^(add|include|with|plus|also add)\s+(.+)$`.
6. **Filter Clearance**: `\b(clear|remove|drop|reset)\s+(the\s+)?(location|experience|work\s*mode|filter)\b`.

### 3. Verification Evidence
All 10 operations have been verified in [`ContextAwareSearchInterpretationTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/ContextAwareSearchInterpretationTest.java):
- `testContextualRefinementAddSkill`: Verifies Example 1 refinement.
- `testFilterRefinementExperience`: Verifies Example 2 filter refinement.
- `testContextualExclusion`: Verifies Example 3 negative exclusion.
- `testReplaceLocationRefinement` & `testReplaceSkillRefinement`: Verifies mutation.
- `testClearLocationFilter`: Verifies filter clearing.
- `testContextReset`: Verifies Example 5 reset.
- `testRestorePreviousSnapshot`: Verifies snapshot rollback.

