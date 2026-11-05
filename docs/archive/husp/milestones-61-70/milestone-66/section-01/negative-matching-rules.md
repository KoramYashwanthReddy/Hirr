# Module 66: Negative Matching Rules and Boundary Protection

## 1. The Critical Need for Negative Matching Rules

In recruitment engineering, standard fuzzy matching, phonetic algorithms (like Soundex or Metaphone), and naive substring containment cause catastrophic errors. For example:
- A search for `Java` mistakenly returning `JavaScript` candidates.
- A requirement for `PostgreSQL` falsely accepting `MySQL` as identical.
- A requirement for `Spring Boot` accepting legacy `Spring Framework` without cloud/microservices experience.
- A requirement for `HTML5` accepting `CSS3`.
- A requirement for `C++` accepting `C#` or plain `C`.

The HirrApp Unified Search Platform guarantees that **these false associations are permanently prevented** via hardcoded bidirectional negative-matching boundaries.

---

## 2. Server-Enforced Negative Boundaries Matrix

The `SkillTaxonomyRegistry` defines an explicit bidirectional negative matrix:

```
+-------------------+     CANNOT MATCH     +-------------------+
|       Java        | <==================> |    JavaScript     |
+-------------------+                      +-------------------+
|       MySQL       | <==================> |    PostgreSQL     |
+-------------------+                      +-------------------+
|  Spring Framework | <==================> |    Spring Boot    |
+-------------------+                      +-------------------+
|       HTML5       | <==================> |       CSS3        |
+-------------------+                      +-------------------+
|        C++        | <==================> |        C#         |
+-------------------+                      +-------------------+
|        C++        | <==================> |         C         |
+-------------------+                      +-------------------+
|        C#         | <==================> |         C         |
+-------------------+                      +-------------------+
```

---

## 3. Implementation Guardrails

Before any match status or similarity is computed, the `SkillTaxonomyRegistry.isNegativeMatch(a, b)` method evaluates both inputs:

```java
public boolean isNegativeMatch(String skillA, String skillB) {
    if (skillA == null || skillB == null) return false;
    String normA = normalize(skillA);
    String normB = normalize(skillB);

    if (normA.equals(normB)) return false;

    // Check bidirectional forbidden pairs
    Set<String> forbiddenA = negativeMatchMap.get(normA);
    if (forbiddenA != null && forbiddenA.contains(normB)) {
        return true;
    }

    Set<String> forbiddenB = negativeMatchMap.get(normB);
    return forbiddenB != null && forbiddenB.contains(normA);
}
```

If `isNegativeMatch()` returns `true`:
1. The matching method immediately defaults to `NONE`.
2. The match status is set to `MISSING`.
3. An audit record is created explaining:
   > *"Negative match boundary enforced: Candidate skill 'JavaScript' does not satisfy requirement 'Java'."*
4. Zero score contribution is credited for that requirement.

---

## 4. Verification Evidence

The negative matching rules are verified through automated unit tests in `SkillMatchingEngineTest`:
- `testJavaDoesNotMatchJavaScript()`: Asserted that `Java` job skill evaluated against `JavaScript` candidate skill returns status `MISSING` and method `NONE`.
- `testMySqlDoesNotMatchPostgres()`: Asserted that `PostgreSQL` job skill evaluated against `MySQL` candidate returns `MISSING`.
- `testSpringBootDoesNotMatchSpringFramework()`: Asserted that `Spring Boot` job skill evaluated against `Spring Framework` returns `MISSING`.
- `testHtml5DoesNotMatchCss3()`: Asserted that `HTML5` evaluated against `CSS3` returns `MISSING`.
