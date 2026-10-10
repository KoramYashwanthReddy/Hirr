/**
 * Spam or Scam Details Form View (Step 2A)
 */
export function renderSpamScamForm() {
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
                    <input type="radio" name="report_reason" value="scam_phishing" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">I think it's a scam, phishing or malware</span>
                        <span class="rjm-radio-sub">Ex: someone asks for personal information or money or posts suspicious links</span>
                    </div>
                </label>

                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="promotional_spam" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">I think it's promotional or spam</span>
                        <span class="rjm-radio-sub">Ex: someone advertises a product for monetary gain or posts irrelevant content for high visibility</span>
                    </div>
                </label>

                <label class="rjm-radio-option">
                    <input type="radio" name="report_reason" value="illegal_goods" class="rjm-radio-input">
                    <span class="rjm-custom-radio"></span>
                    <div class="rjm-radio-content">
                        <span class="rjm-radio-title">I think it's an illegal good or service</span>
                        <span class="rjm-radio-sub">Ex: content that attempts to sell illegal or regulated goods and services, including solicitation of escort services, prostitution and content that depicts and/or promotes sex trafficking or human trafficking</span>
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
