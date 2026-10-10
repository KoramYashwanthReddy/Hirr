/**
 * Main Category Selection View (Step 1)
 */
export function renderMainCategoryView(onSelectCategory) {
    return `
        <div class="rjm-header">
            <h2 class="rjm-title">Why are you reporting this?</h2>
            <button class="rjm-close-btn" data-action="close" aria-label="Close modal">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
            </button>
        </div>
        <div class="rjm-body">
            <div class="rjm-option-list">
                <div class="rjm-list-item" data-category="spam">
                    <span class="rjm-item-title">I think it's spam or a scam</span>
                    <svg class="rjm-arrow-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
                </div>
                <div class="rjm-list-item" data-category="discriminatory">
                    <span class="rjm-item-title">I think it's discriminatory or offensive</span>
                    <svg class="rjm-arrow-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
                </div>
                <div class="rjm-list-item" data-category="broken">
                    <span class="rjm-item-title">I think something is broken or incorrect</span>
                    <svg class="rjm-arrow-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
                </div>
            </div>
        </div>
    `;
}
