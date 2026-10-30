/**
 * Infringement & Defamation Form View (Step 3)
 */
export function renderInfringementDefamationForm() {
    return `
        <div class="rjm-header">
            <h2 class="rjm-title">How is this intellectual property infringement or defamation?</h2>
            <button class="rjm-close-btn" data-action="close" aria-label="Close modal">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
            </button>
        </div>
        <div class="rjm-body">
            <div class="rjm-option-list">
                <a class="rjm-list-item" href="javascript:void(0)" onclick="alert('Opening Copyright Infringement Legal Claim Form...')">
                    <div class="rjm-item-text-group">
                        <span class="rjm-item-title">Copyright infringement</span>
                        <span class="rjm-item-sub">Using your copyrighted work without your permission</span>
                    </div>
                    <svg class="rjm-arrow-icon" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#0A66C2" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                </a>

                <a class="rjm-list-item" href="javascript:void(0)" onclick="alert('Opening Trademark Infringement Legal Claim Form...')">
                    <div class="rjm-item-text-group">
                        <span class="rjm-item-title">Trademark infringement</span>
                        <span class="rjm-item-sub">Using your trademark without your permission</span>
                    </div>
                    <svg class="rjm-arrow-icon" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#0A66C2" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                </a>

                <a class="rjm-list-item" href="javascript:void(0)" onclick="alert('Opening Defamation Notice Submission Form...')">
                    <div class="rjm-item-text-group">
                        <span class="rjm-item-title">Defamation</span>
                        <span class="rjm-item-sub">Sharing falsehoods about you that could harm your reputation</span>
                    </div>
                    <svg class="rjm-arrow-icon" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#0A66C2" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                </a>
            </div>
        </div>
        <div class="rjm-footer">
            <button class="rjm-btn-back" data-action="back">Back</button>
        </div>
    `;
}
