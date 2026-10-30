/**
 * Broken or Incorrect Details Form View (Step 2C)
 */
export function renderBrokenIncorrectForm() {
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
                    <input type="radio" name="report_reason" value="job_closed" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">This job is closed</span>
                        <span class="rjm-radio-sub">Ex: it's no longer accepting applicants</span>
                    </div>
                </label>

                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="incorrect_company" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">This job has an incorrect company</span>
                        <span class="rjm-radio-sub">Ex: the job has the wrong company name or page displayed</span>
                    </div>
                </label>

                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="incorrect_location" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">This job has an incorrect location</span>
                        <span class="rjm-radio-sub">Ex: the city, state, province or country is incorrect</span>
                    </div>
                </label>

                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="incorrect_formatting" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">This job has incorrect formatting</span>
                        <span class="rjm-radio-sub">Ex: its job details has text missing, grammatical errors, or other formatting mistakes</span>
                    </div>
                </label>

                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="does_not_belong" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">This job does not belong on Hirr</span>
                        <span class="rjm-radio-sub">Ex: the job from this page should not be posted on Hirr</span>
                    </div>
                </label>
            </div>

            <div class="rjm-special-divider"></div>

            <div class="rjm-list-item" data-action="goto-infringement" style="padding: 16px 24px;">
                <div class="rjm-item-text-group">
                    <span class="rjm-item-title">Infringement &amp; Defamation</span>
                    <span class="rjm-item-sub">This type of content violation requires submission of legal forms for us to investigate.</span>
                </div>
                <svg class="rjm-arrow-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
            </div>
        </div>
        <div class="rjm-footer">
            <button class="rjm-btn-back" data-action="back">Back</button>
            <button class="rjm-btn-submit" id="rjm-submit-btn" disabled data-action="submit">Submit</button>
        </div>
    `;
}
