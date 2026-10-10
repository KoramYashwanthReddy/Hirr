/**
 * Report Success Confirmation View
 */
export function renderReportSuccessView() {
    return `
        <div class="rjm-header">
            <h2 class="rjm-title">Thank you for reporting this job</h2>
            <button class="rjm-close-btn" data-action="close" aria-label="Close modal">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
            </button>
        </div>
        <div class="rjm-body">
            <div class="rjm-success-box">
                <div class="rjm-success-icon">
                    <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                </div>
                <h3 style="font-size: 18px; font-weight: 700; color: #111827; margin: 0;">Report Submitted</h3>
                <p class="rjm-success-msg">We'll review this job posting against our Professional Community Policies. Your feedback helps keep Hirr safe and trustworthy for everyone.</p>
                <button class="rjm-btn-submit" data-action="close" style="padding: 9px 36px;">Done</button>
            </div>
        </div>
    `;
}
