# HUSP Module 77 — UI/UX Presentation

## Frontend Presentation, Styling Standards, and Result Card Integration

### 1. Presentation Philosophy

In recruitment search interfaces, highlights must provide clear visual affordances without cluttering or degrading readability.
- Highlights should guide the recruiter's eye to relevant keywords effortlessly.
- Colors must be differentiated by entity category:
  - Exact Phrases: Warm Amber
  - Canonical Skills: Fresh Emerald
  - Job Titles: Soft Blue
  - Locations: Subtle Purple
  - General Keywords: Crisp High-Contrast Yellow
- Excerpts should fit compactly within the card hierarchy directly beneath candidate headlines or job titles.

---

### 2. Result Card Integration

#### Candidate Card (`renderPeopleSection`)
```html
<div class="srch-card srch-person-card">
    <div class="srch-person-avatar-wrap">...</div>
    <div class="srch-person-info">
        <div class="srch-person-name-row">
            <a href="..." class="srch-person-name">Sarah Jenkins</a>
            <span class="srch-score-pill">🎯 Match: 95%</span>
        </div>
        <div class="srch-person-headline">Staff Cloud Architect</div>

        <!-- Module 77 Snippets Container -->
        <div class="srch-snippets-box">
            <div class="srch-snippet-row">
                <span class="srch-snippet-field-badge">SUMMARY</span>
                <span class="srch-snippet-content">
                    ... leading cloud infrastructure migrations using <mark class="srch-hl srch-hl-skill">Kubernetes</mark> and enterprise <mark class="srch-hl srch-hl-keyword">Java</mark> services ...
                </span>
            </div>
        </div>

        <!-- Matched Evidence Chips -->
        <div class="srch-evidence-tags">
            <span class="srch-evidence-label">Matched:</span>
            <span class="srch-evidence-chip chip-skill">🎯 Kubernetes</span>
            <span class="srch-evidence-chip chip-keyword">🔑 Java</span>
        </div>

        <div class="srch-person-meta">📍 San Francisco, CA • ⏳ 12 yrs exp</div>
    </div>
</div>
```

---

### 3. Styling Standards & Accessibility (`search.css`)

1. **High Contrast Compliance**: All `<mark>` tokens feature background and foreground combinations exceeding the WCAG 2.1 AA 4.5:1 minimum contrast ratio.
2. **Distinct Categorical Badges**:
   - `mark.srch-hl-keyword`: `#FEF08A` background, `#1E293B` text.
   - `mark.srch-hl-exact_phrase`: `#FDE68A` background, `#78350F` text with `#F59E0B` bottom border.
   - `mark.srch-hl-skill`: `#D1FAE5` background, `#065F46` text.
   - `mark.srch-hl-job_title`: `#DBEAFE` background, `#1E40AF` text.
   - `mark.srch-hl-location`: `#EDE9FE` background, `#5B21B6` text.
3. **Snippet Box Geometry**:
   - Left accent border: `3px solid #3B82F6` for modern enterprise visual polish.
   - Background: Light slate `#F8FAFC`.
   - Field badge: Uppercase `#E2E8F0` pill with `#475569` text.

