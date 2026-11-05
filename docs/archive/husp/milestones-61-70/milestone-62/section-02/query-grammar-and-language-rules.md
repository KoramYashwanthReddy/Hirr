# HUSP Module 62 — Query Grammar and Language Rules

## 1. Formal Grammar Specification (EBNF)

The natural-language search parser operates on an Extended Backus-Naur Form (EBNF) deterministic grammar:

```ebnf
SearchQuery       ::= [CommandPrefix] SubjectPhrase [QualifierClause]*
CommandPrefix     ::= "find" | "search for" | "show me" | "get" | "look for" | "list"
SubjectPhrase     ::= [SeniorityModifier] TargetEntity [LocationPhrase]
SeniorityModifier ::= "junior" | "mid-level" | "senior" | "lead" | "principal" | "staff"
TargetEntity      ::= JobTitle | CandidateNoun | CompanyNoun | DocumentNoun

QualifierClause   ::= SkillClause | ExperienceClause | LocationClause | WorkModeClause | ExclusionClause
SkillClause       ::= ("who know" | "with skills" | "skilled in" | "with" | "having") SkillList
SkillList         ::= SkillTerm (("and" | "or" | ",") SkillTerm)*
SkillTerm         ::= CanonicalSkill | SkillAlias

ExperienceClause  ::= ("with" | "having") ExperienceSpec ("experience" | "exp")?
ExperienceSpec    ::= ComparisonOp Number "years" 
                    | "between" Number "and" Number "years"
                    | Number "years"
ComparisonOp      ::= "at least" | "more than" | "greater than" | "over" | ">=" | ">"
                    | "up to" | "less than" | "under" | "<=" | "<"
                    | "exactly" | "around"

LocationClause    ::= ("in" | "at" | "located in" | "based in") LocationTerm
LocationTerm      ::= CanonicalCity | CityAlias

WorkModeClause    ::= ("remote" | "hybrid" | "on-site" | "onsite") [("role" | "job" | "position")]

ExclusionClause   ::= ("without" | "excluding" | "except" | "but without" | "but not" | "not having") ExclusionList
ExclusionList     ::= SkillTerm (("and" | "or" | ",") SkillTerm)*
```

---

## 2. Language Rules & Transformation Logic

### 2.1 Conjunction & Disjunction Normalization

- **Disjunction (`OR`)**:
  - Natural phrasing: `"Candidates with Java or Kotlin skills"`
  - Logic: When entities of the same type are separated by `"or"`, they are grouped together with disjunctive semantics:
    - Boolean translation: `(Java OR Kotlin)`
- **Conjunction (`AND`)**:
  - Natural phrasing: `"Candidates who know Java and Spring Boot"`
  - Logic: When entities of the same type are separated by `"and"`, or simply connected by qualifying prepositions, conjunctive semantics apply:
    - Boolean translation: `Java AND Spring Boot`

### 2.2 Exclusion Partitioning (`NOT`)

- **Partition Markers**: `"without"`, `"excluding"`, `"except"`, `"but without"`, `"but not"`, `"not having"`.
- Natural phrasing: `"Candidates with Java or Kotlin skills but without Android experience"`
- Processing Pipeline:
  1. The sentence is split into:
     - Positive segment: `"Candidates with Java or Kotlin skills"`
     - Exclusion segment: `"Android experience"`
  2. Positive skills extracted: `[Java, Kotlin]` $\rightarrow$ `(Java OR Kotlin)`
  3. Negative skills extracted: `[Android]` $\rightarrow$ `NOT Android`
  4. Final compiled Boolean expression:
     `"(Java OR Kotlin) AND NOT Android"`

### 2.3 Pluralization & Stemming Rules

- Job titles in conversational queries frequently appear in plural form (e.g. `"developers"`, `"engineers"`).
- The entity dictionary stores singular canonical forms (e.g. `"developer"`, `"software engineer"`).
- Token matching inspects both:
  - Exact token match against dictionary: `token == canonical`
  - Plural suffix match: `token == canonical + "s"`
- This eliminates false negatives when users search for `"Find Java developers"` vs `"Find Java developer"`.

### 2.4 Prepositional Binding

- `"in Hyderabad"` / `"located in Bengaluru"` $\rightarrow$ bound to Location attribute (`location = "Hyderabad"`).
- `"with 3 years experience"` $\rightarrow$ bound to Experience condition (`minYears = 3`).
- `"hiring backend developers"` $\rightarrow$ bound to Company Domain with Target Title (`Backend Developer`).

