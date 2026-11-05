# HUSP Module 62 — Frontend Integration

## 1. Frontend Architecture & Touchpoints

The frontend implementation is contained within the standard user search experience:
- Template: `frontend/app/user/search/search.html`
- Stylesheet: `frontend/app/user/search/search.css`
- Controller: `frontend/app/user/search/search.js`

---

## 2. UI Elements & Components

### 2.1 Interpretation Banner Container

In `search.html`:
```html
<div class="srch-card srch-nl-banner" id="srch-nl-interpretation-banner" style="display: none; border-left: 4px solid #0A66C2; margin-bottom: 12px; background: #F8FAFC; padding: 12px 16px;">
    <div style="display: flex; align-items: flex-start; justify-content: space-between; gap: 12px;">
        <div>
            <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 4px;">
                <span style="font-size: 0.72rem; font-weight: 700; color: #0A66C2; text-transform: uppercase; letter-spacing: 0.05em; background: #E0F2FE; padding: 2px 8px; border-radius: 4px;">Smart Interpretation</span>
                <span id="srch-nl-confidence-tag" style="font-size: 0.72rem; color: #64748B;">Deterministic match</span>
            </div>
            <div id="srch-nl-summary-text" style="font-size: 0.84rem; color: #1E293B; line-height: 1.4; font-weight: 500;"></div>
            <div id="srch-nl-criteria-pills" style="display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px;"></div>
        </div>
        <button id="srch-nl-dismiss-btn" style="background: none; border: none; cursor: pointer; color: #94A3B8; font-size: 1rem; padding: 2px 6px;" title="Dismiss interpretation" aria-label="Dismiss interpretation">✕</button>
    </div>
</div>
```

### 2.2 Banner Controller Logic

In `search.js`:
```javascript
function renderInterpretationBanner(interpretation) {
    const banner = document.getElementById('srch-nl-interpretation-banner');
    if (!banner) return;

    if (!interpretation || interpretation.confidenceState === 'UNINTERPRETED' || !interpretation.userFacingSummary) {
        banner.style.display = 'none';
        return;
    }

    const summaryEl = document.getElementById('srch-nl-summary-text');
    const confidenceTag = document.getElementById('srch-nl-confidence-tag');
    const pillsContainer = document.getElementById('srch-nl-criteria-pills');

    if (summaryEl) summaryEl.textContent = interpretation.userFacingSummary;
    if (confidenceTag) {
        confidenceTag.textContent = interpretation.confidenceState === 'EXACT_MATCH' ? 'Exact match' :
                                    interpretation.confidenceState === 'RULE_MATCH' ? 'Rule match' :
                                    interpretation.confidenceState === 'PARTIAL_INTERPRETATION' ? 'Partial match' : 'Query guidance';
    }

    if (pillsContainer) {
        pillsContainer.innerHTML = '';
        const addPill = (label, val, bg, textCol) => {
            const pill = document.createElement('span');
            pill.style.cssText = `font-size: 0.74rem; background: ${bg}; color: ${textCol}; padding: 2px 8px; border-radius: 12px; font-weight: 600;`;
            pill.textContent = `${label}: ${val}`;
            pillsContainer.appendChild(pill);
        };

        (interpretation.extractedTitles || []).forEach(t => addPill('Role', t, '#EFF6FF', '#1D4ED8'));
        (interpretation.extractedSkills || []).forEach(s => addPill('Skill', s, '#F0FDF4', '#15803D'));
        (interpretation.extractedLocations || []).forEach(l => addPill('Location', l, '#FEF3C7', '#B45309'));
        if (interpretation.experienceCondition && interpretation.experienceCondition.rawExpression) {
            addPill('Experience', interpretation.experienceCondition.rawExpression, '#F3E8FF', '#7E22CE');
        }
    }

    banner.style.display = 'block';

    const dismissBtn = document.getElementById('srch-nl-dismiss-btn');
    if (dismissBtn) {
        dismissBtn.onclick = () => {
            banner.style.display = 'none';
        };
    }
}
```

### 2.3 Search Quick Tips Integration

The Search Quick Tips sidebar card in `search.html` was updated to guide users on both Boolean syntax and natural language search sentences:
- `"Find Java developers in Hyderabad"`
- `"Candidates with Java or Kotlin skills"`
- `"Python developers with 3+ years experience"`
- `"Companies hiring backend engineers"`

