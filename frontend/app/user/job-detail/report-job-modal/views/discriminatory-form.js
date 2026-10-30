/**
 * Discriminatory or Offensive Details Form View (Step 2B)
 */
export function renderDiscriminatoryForm() {
    return `
        <div class="rjm-header">
            <h2 class="rjm-title">Tell us a little more</h2>
            <button class="rjm-close-btn" data-action="close" aria-label="Close modal">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
            </button>
        </div>
        <div class="rjm-body">
            <div class="rjm-radio-group">
                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="discriminatory_supports" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">I think it's discriminatory, or advocates, or supports discrimination</span>
                        <span class="rjm-radio-sub">Ex: discriminates based off of age or sex</span>
                    </div>
                </label>

                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="offensive_harassing" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">I think it's offensive or harassing</span>
                        <span class="rjm-radio-sub">Ex: threats of violence or unwelcome advances</span>
                    </div>
                </label>

                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="extreme_violence" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">I think it shows or promotes extreme violence or terrorism</span>
                        <span class="rjm-radio-sub">Ex: torture, rape or abuse, terrorist acts, or recruitment for terrorism</span>
                    </div>
                </label>
            </div>
        </div>
        <div class="rjm-footer">
            <button class="rjm-btn-back" data-action="back">Back</button>
            <button class="rjm-btn-submit" id="rjm-submit-btn" disabled data-action="submit">Submit</button>
        </div>
    `;
}
