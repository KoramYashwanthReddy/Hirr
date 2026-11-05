# HirrApp Unified Search Platform (HUSP) — Module 64
## Context Reference Resolution and Ambiguity Handling

### 1. Overview
In conversational recruitment search, users often refer back to previously stated criteria using anaphoric references (e.g. "Remove that skill", "Change the location", "Keep the same experience range").

Module 64 resolves these references deterministically:
- If the reference is **unambiguous** (i.e. exactly one matching condition exists in active context), the engine resolves it automatically.
- If the reference is **ambiguous** (i.e. zero or multiple matching conditions exist), the engine generates an explicit clarification prompt and suspends execution without mutating persisted context.

### 2. Ambiguity Resolution Matrix

```mermaid
flowchart TD
    INPUT["User Input: 'Remove that skill'"] --> COUNT{Active Skills in Context?}
    COUNT -- 0 skills --> NO_SKILL["Clarification: 'No specific skills are currently active to remove.'"]
    COUNT -- 1 skill (Java) --> RESOLVED["Resolved: Remove 'Java' cleanly"]
    COUNT -- >1 skills (Java, Python) --> AMBIG["Clarification: 'Multiple skills are active in your current search (Java, Python). Please specify which skill to remove.'"]

    NO_SKILL --> STOP["Suspend DB Update & Ask User"]
    AMBIG --> STOP
    RESOLVED --> APPLY["Apply REMOVE Operation & Update Context"]
```

### 3. Supported Reference Types

#### 3.1. "Remove that skill"
- **Condition Count = 1** (e.g. `skills: ["Python"]`): Automatically resolves target to `"Python"`. Operation is `REMOVE`.
- **Condition Count > 1** (e.g. `skills: ["Java", "Python"]`):
  - Sets `requiresClarification = true`.
  - Sets `conflictType = AMBIGUOUS_REFERENCE`.
  - Prompt: `"Multiple skills are active in your current search (Java, Python). Please specify which skill to remove."`
- **Condition Count = 0**: Prompt: `"No specific skills are currently active to remove."`

#### 3.2. "Change the location"
- Evaluates whether a replacement location was provided:
  - If query is `"Change location to Bengaluru"` -> Unambiguous replacement.
  - If query is simply `"Change the location"` -> Ambiguous: Prompt: `"Please specify the new location you would like to search for (e.g., 'Change location to Bengaluru')."`

#### 3.3. "Restore previous search"
- Inspects session snapshots:
  - If snapshots exist -> Automatically restores preceding snapshot version.
  - If no snapshots exist -> Prompt: `"No previous search snapshots found to restore."`

### 4. Zero Speculative Guessing Invariant
The engine never guesses which skill or location the user meant when ambiguity exists. It strictly adheres to deterministic safety: ask when uncertain, execute only when definitive.

