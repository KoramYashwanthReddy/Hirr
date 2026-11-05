# HUSP Module 76 — UI/UX and Accessibility Specification

### 1. Overview

The Module 76 frontend interface provides an intuitive, accessible query-assistance experience strictly compliant with W3C WAI-ARIA 1.2 Combobox patterns.

---

### 2. User Experience Flow

```
[ Search Input Bar: "Java AN" ]
      │ (debounced 200ms)
      ▼
┌─────────────────────────────────────────────────────────────┐
│ 💡 Did you mean: Spring Boot? (Recognized typo 'sprng')     │  <-- Correction Banner
├─────────────────────────────────────────────────────────────┤
│ 🔮 Natural Language Preview:                                 │
│ [Title: Java Developer] [Skills: Java] [Exp: 3+ yrs]        │  <-- NLP Card
│ [Apply Structured Query Button]                             │
├─────────────────────────────────────────────────────────────┤
│ Boolean Helper: [AND] [OR] [NOT] [( )]                      │  <-- Boolean Guidance Bar
├─────────────────────────────────────────────────────────────┤
│ SKILLS & FRAMEWORKS                                         │
│ • [SKILL] Java (Language)                                   │
│ • [SKILL] Java 21 (Language)                                │
├─────────────────────────────────────────────────────────────┤
│ JOB TITLES                                                  │
│ • [JOB_TITLE] Java Developer (MID)                          │
│ • [JOB_TITLE] Senior Java Developer (SENIOR)                │
└─────────────────────────────────────────────────────────────┘
```

---

### 3. WAI-ARIA Accessibility Matrix

| Element | ARIA Attribute | Value / Purpose |
| :--- | :--- | :--- |
| Search Input (`#srch-query-input`) | `role="combobox"` | Declares input as an autocomplete combobox |
| Search Input | `aria-autocomplete="list"` | Signals suggestions appear in a list popup |
| Search Input | `aria-expanded` | Dynamic: `"true"` when popup open, `"false"` when closed |
| Search Input | `aria-controls` | Points to `"srch-autocomplete-dropdown"` |
| Search Input | `aria-activedescendant` | Points to active option ID (e.g. `srch-opt-2`) |
| Popup Container | `role="listbox"` | Identifies dropdown as an option list |
| Suggestion Item | `role="option"` | Individual selectable option |
| Suggestion Item | `aria-selected` | `"true"` when active/highlighted via keyboard |

---

### 4. Keyboard Navigation Controls

- **`ArrowDown`**: Moves selection to the next item, updates `aria-activedescendant`, scrolls item into view.
- **`ArrowUp`**: Moves selection to the previous item (or wraps to bottom).
- **`Enter`**:
  - If a suggestion is active: selects and applies the suggestion.
  - If no suggestion is active: submits the current input query.
- **`Escape`**: Closes the suggestion dropdown and restores focus to the input box.
- **`Tab`**: Auto-completes the input with the top suggestion.

