# HirrApp Unified Search Platform (HUSP) — Module 64
## Query Merging and Conflict Resolution Engine

### 1. Merging Philosophy
Query merging combines newly extracted criteria with preserved context conditions without creating logical paradoxes, duplicates, or syntax errors.

### 2. Conflict Types & Resolution Strategies

| Conflict Scenario | Example Input | Resolution Strategy |
| :--- | :--- | :--- |
| **Location Replacement** | Prior: `"Hyderabad"`<br>Instruction: `"Change location to Bengaluru"` | **Clean Replacement**: Old location is cleared and replaced with new location. Does not duplicate locations. |
| **Contradictory Skills** | Prior: `"Java"`<br>Instruction: `"Exclude Java developers"` | **Negative Precedence**: Removes `"Java"` from positive skills and adds `"Java"` to `excludedSkills` (`NOT skills:"Java"`). |
| **Re-added Excluded Skill** | Prior: Excluded `"Android"`<br>Instruction: `"Add Android back"` | **Positive Override**: Removes `"Android"` from `excludedSkills` and adds to positive `skills`. |
| **Subsumed Sub-skills** | Input: `"Spring Boot experience"`<br>Extracted: `["Spring", "Spring Boot"]` | **Compound Subsumption**: When a multi-word skill is present, shorter substring tokens (like `"Spring"`) are automatically subsumed and eliminated to prevent redundant AST clauses. |
| **Conflicting Experience** | Prior: `>= 5 years`<br>Instruction: `"Only 3 years experience"` | **Direct Update**: Updates experience condition to newer specification. |
| **Ambiguous Target** | Prior: `["Java", "Python"]`<br>Instruction: `"Remove that skill"` | **Clarification Interrupt**: Suspends execution and returns `requiresClarification = true` with prompt. |

### 3. Boolean AST Compilation Pipeline
Once conditions are merged in `SearchContextStateDto`, `compileToBooleanQuery(ctx)` generates the canonical Module 61 Boolean expression:

1. **Positive Skills**: Joined with `AND` inside grouping parentheses:
   ```text
   (skills:"Java" AND skills:"Spring Boot")
   ```
2. **Locations**: Joined with `OR`:
   ```text
   location:"Hyderabad"
   ```
3. **Experience**: Formatted using Module 61 range operators:
   ```text
   experience:>=5
   ```
4. **Seniority & Work Mode**: Formatted as title prefix or facet filter:
   ```text
   title:"SENIOR*" AND workMode:"REMOTE"
   ```
5. **Excluded Skills**: Appended with `NOT`:
   ```text
   NOT skills:"Android"
   ```
6. **Unified Query**:
   ```text
   (skills:"Java" AND skills:"Spring Boot") AND location:"Hyderabad" AND experience:>=5 AND NOT skills:"Android"
   ```
The compiled string is validated using `BooleanSearchService.parseToAst(compiledBoolean)` to ensure that Module 61 AST parsers parse the query without syntax or depth errors.

