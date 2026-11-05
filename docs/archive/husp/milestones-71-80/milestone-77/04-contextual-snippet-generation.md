# HUSP Module 77 — Contextual Snippet Generation

## Window Selection, Sentence/Word Boundary Preservation, and Length Bounding

### 1. The Snippet Generation Objective

A raw candidate bio or job requisition description may consist of thousands of words. Presenting the entire text on a search results card increases scrolling fatigue and hides the match reason.
`ContextualSnippetGenerator` extracts focused excerpts (~140 characters) centered around the highest density of positive matches, respecting human reading boundaries.

---

### 2. Window Selection Algorithm

```
Source Text: [ .................... Match1 .... Match2 ........ Match3 ................. ]
                                   ▲             ▲
                                   └─────────────┘
                               Highest Match Density Window
```

1. **Locate All Match Spans**:
   Identify start and end indices of all matching positive keywords and exact phrases.
2. **Cluster & Density Scoring**:
   Slide a window of length `L` (default 140 chars) across the document. Calculate density score $D$:
   $$D = \sum_{m \in \text{Window}} W(m)$$
   where $W(\text{EXACT\_PHRASE}) = 3$, $W(\text{SKILL}) = 2$, $W(\text{KEYWORD}) = 1$.
3. **Select Top Windows**:
   Identify up to `maxSnippets` (default 2) non-overlapping windows with the highest density scores.

---

### 3. Boundary Preservation & Snapping

To prevent ugly truncated words (e.g. `"...eloper with experie..."`), the generator snaps window edges to lexical boundaries:

1. **Sentence Boundary Snapping**:
   If a sentence boundary (`. `, `! `, `? `) occurs within 25 characters of the window start or end, snap to that boundary.
2. **Word Boundary Snapping**:
   If no sentence boundary is nearby, find the nearest whitespace boundary (` `) within 15 characters of the target cutoff.
3. **Ellipsis Insertion**:
   - If the snippet start index is greater than 0, prepend leading ellipsis `... `.
   - If the snippet end index is less than the source text length, append trailing ellipsis ` ...`.

---

### 4. Segment Decomposition & Output DTOs

Each generated snippet is structured into two representations:
1. **`snippetHtml`**: Sanitized HTML containing escaped text wrapped in `<mark class="srch-hl srch-hl-[type]">` tags.
2. **`segments`**: An ordered list of `HighlightSegmentDto`:
   ```json
   {
     "text": "Java",
     "matched": true,
     "matchType": "KEYWORD",
     "term": "java",
     "field": "headline"
   }
   ```
   This dual output allows server-rendered HTML clients and rich frontend DOM renderers to consume snippets without HTML string re-parsing.

