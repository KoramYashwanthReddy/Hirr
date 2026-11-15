/**
 * Module 32: Verification Evidence & Authenticity Presentation Modal
 * Accessible modal displaying verified evidence dimensions for:
 * 1. Employer Identity & Verification
 * 2. Recruiter Identity & Authorization
 * 3. Job Posting Authenticity & Review Status
 * Accompanied by trust limitations and candidate safety protections.
 */

export function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

export function openVerificationEvidenceModal(evidenceData, jobContext = {}) {
    // Evidence data may be nested under verificationEvidence or passed directly
    const ev = evidenceData || {};
    const emp = ev.employer || {};
    const rec = ev.recruiter || {};
    const job = ev.jobAuthenticity || {};

    const companyName = emp.companyName || jobContext.company || 'Enterprise Employer';
    const jobTitle = jobContext.title || 'Job Opportunity';

    // Remove existing modal instance if any
    const existing = document.getElementById('verification-evidence-modal-overlay');
    if (existing) {
        existing.remove();
    }

    const overlay = document.createElement('div');
    overlay.id = 'verification-evidence-modal-overlay';
    overlay.className = 'vem-overlay';
    overlay.setAttribute('role', 'dialog');
    overlay.setAttribute('aria-modal', 'true');
    overlay.setAttribute('aria-labelledby', 'vem-modal-title');

    // Status helpers
    const getBadgeClass = (status) => {
        switch (status) {
            case 'VERIFIED':
            case 'AUTHENTIC':
            case 'AUTHORIZED':
                return 'vem-badge verified';
            case 'PENDING_REVIEW':
            case 'PENDING_MODERATION':
            case 'PENDING_INVITATION':
                return 'vem-badge pending';
            case 'REJECTED':
            case 'REVOKED':
            case 'SUSPENDED':
                return 'vem-badge rejected';
            default:
                return 'vem-badge unverified';
        }
    };

    const formatCheckItem = (isPassed, label, isPending = false) => {
        let iconClass = 'none';
        let iconSvg = '<circle cx="12" cy="12" r="9" stroke="currentColor" stroke-width="2" fill="none"/>';
        if (isPassed) {
            iconClass = 'pass';
            iconSvg = '<path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" stroke="currentColor" stroke-width="2" fill="none"/><polyline points="22 4 12 14.01 9 11.01" stroke="currentColor" stroke-width="2" fill="none"/>';
        } else if (isPending) {
            iconClass = 'pending';
            iconSvg = '<circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2" fill="none"/><line x1="12" y1="8" x2="12" y2="12" stroke="currentColor" stroke-width="2"/><line x1="12" y1="16" x2="12.01" y2="16" stroke="currentColor" stroke-width="2"/>';
        }

        return `
            <li class="vem-checklist-item">
                <svg class="vem-check-icon ${iconClass}" width="16" height="16" viewBox="0 0 24 24">${iconSvg}</svg>
                <span>${escapeHtml(label)}</span>
            </li>
        `;
    };

    const reviewDateFormatted = emp.verificationDate
        ? new Date(emp.verificationDate).toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' })
        : null;

    overlay.innerHTML = `
        <div class="vem-dialog" role="document">
            <div class="vem-header">
                <div class="vem-header-title">
                    <svg class="vem-header-shield" width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                        <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
                        <path d="M9 12l2 2 4-4"/>
                    </svg>
                    <h2 id="vem-modal-title">Trust &amp; Verification Evidence</h2>
                </div>
                <button class="vem-close-btn" id="vem-btn-close" aria-label="Close Trust Evidence dialog" title="Close dialog">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                        <line x1="18" y1="6" x2="6" y2="18"/>
                        <line x1="6" y1="6" x2="18" y2="18"/>
                    </svg>
                </button>
            </div>

            <div class="vem-body">
                <!-- Section 1: Employer Identity & Corporate Verification -->
                <div class="vem-section">
                    <div class="vem-section-header">
                        <div class="vem-section-title">
                            <span class="vem-section-label">Employer Identity &amp; Legitimacy</span>
                            <strong class="vem-section-name">${escapeHtml(companyName)}</strong>
                        </div>
                        <span class="${getBadgeClass(emp.status)}">${escapeHtml(emp.statusLabel || 'Unverified Employer')}</span>
                    </div>

                    <p class="vem-summary-text">${escapeHtml(emp.statusDescription || 'HirrApp checks company domain matching, corporate registry details, and email ownership to verify legitimate employers.')}</p>

                    <ul class="vem-checklist">
                        ${formatCheckItem(emp.corporateEmailVerified, `Corporate email domain verified ${emp.corporateDomain ? `(@${escapeHtml(emp.corporateDomain)})` : ''}`)}
                        ${formatCheckItem(emp.officialWebsiteVerified, `Official website ownership verified ${emp.officialWebsite ? `(${escapeHtml(emp.officialWebsite)})` : ''}`)}
                        ${formatCheckItem(emp.officialRegistrationReviewed, 'Business registration & legal charter reviewed by trust operations')}
                    </ul>

                    ${reviewDateFormatted ? `
                        <p class="vem-timestamp-note">Verified on ${escapeHtml(reviewDateFormatted)} via manual &amp; automated compliance review.</p>
                    ` : ''}

                    <div class="vem-limitations-box">
                        <span class="vem-limitations-title">Trust &amp; Verification Notice:</span>
                        ${escapeHtml(emp.limitationsDisclaimer || 'Verification confirms registered legal identity, domain ownership, and active administrative status on HirrApp. It does not constitute an endorsement, financial guarantee, or warranty of specific workplace conditions.')}
                    </div>
                </div>

                <!-- Section 2: Recruiter Identity & Company Authorization -->
                <div class="vem-section">
                    <div class="vem-section-header">
                        <div class="vem-section-title">
                            <span class="vem-section-label">Recruiter &amp; Posting Authorization</span>
                            <strong class="vem-section-name">${escapeHtml(rec.recruiterName || 'Representative not publicly assigned')}</strong>
                        </div>
                        <span class="${getBadgeClass(rec.status)}">${escapeHtml(rec.statusLabel || 'Authorization Pending')}</span>
                    </div>

                    ${rec.recruiterName ? `
                        <p class="vem-summary-text">${escapeHtml(rec.recruiterTitle || 'Talent Acquisition Representative')} at ${escapeHtml(companyName)}.</p>
                        <ul class="vem-checklist">
                            ${formatCheckItem(rec.activeCompanyMember, `Authorized member of ${escapeHtml(companyName)} verified workspace`)}
                            ${formatCheckItem(rec.recruiterRoleAuthorized, 'Designated recruiter/admin permissions to manage postings and applicants')}
                            ${formatCheckItem(rec.personalIdentityVerified, 'Personal professional identity verified via multi-factor auth and corporate SSO')}
                        </ul>
                    ` : `
                        <p class="vem-summary-text" style="color: #64748B; font-style: italic;">This job was published directly through the organization\'s verified company workspace without a dedicated individual recruiter profile attached.</p>
                    `}

                    <div class="vem-limitations-box">
                        <span class="vem-limitations-title">Recruiter Authorization Scope:</span>
                        ${escapeHtml(rec.limitationsDisclaimer || 'Recruiter authorization verifies platform permissions delegated by company administrators. HirrApp never authorizes third parties to collect recruitment fees, bank details, or sensitive security codes.')}
                    </div>
                </div>

                <!-- Section 3: Job Authenticity & Moderation Review -->
                <div class="vem-section">
                    <div class="vem-section-header">
                        <div class="vem-section-title">
                            <span class="vem-section-label">Job Posting Authenticity</span>
                            <strong class="vem-section-name">${escapeHtml(jobTitle)}</strong>
                        </div>
                        <span class="${getBadgeClass(job.status)}">${escapeHtml(job.statusLabel || 'Moderation Complete')}</span>
                    </div>

                    <ul class="vem-checklist">
                        ${formatCheckItem(job.publishedByAuthorizedRepresentative, `Published through authenticated ${escapeHtml(companyName)} account`)}
                        ${formatCheckItem(job.passedPlatformModeration, 'Passed automated and manual job content moderation standards')}
                        ${formatCheckItem(job.activeLifecycle, 'Active job lifecycle status (accepting applications)')}
                    </ul>

                    ${job.publishedAt ? `
                        <p class="vem-timestamp-note">Published on ${new Date(job.publishedAt).toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' })}</p>
                    ` : ''}
                </div>

                <!-- Candidate Safety Disclaimer Banner -->
                <div class="vem-safety-banner" role="note">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="flex-shrink:0; margin-top:2px;" aria-hidden="true">
                        <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/>
                        <line x1="12" y1="9" x2="12" y2="13"/>
                        <line x1="12" y1="17" x2="12.01" y2="17"/>
                    </svg>
                    <div>
                        <strong>Candidate Safety &amp; Protection Reminder:</strong>
                        Legitimate employers will never ask you to transfer money, pay for job placement, purchase equipment up front, or reveal banking passwords. If anyone asks for money or behaves suspiciously, please use the "Report Job" button immediately.
                    </div>
                </div>
            </div>

            <div class="vem-footer">
                <button class="vem-done-btn" id="vem-btn-done">Done</button>
            </div>
        </div>
    `;

    document.body.appendChild(overlay);

    // Trap focus and accessibility setup
    const closeBtn = overlay.querySelector('#vem-btn-close');
    const doneBtn = overlay.querySelector('#vem-btn-done');
    const previousActiveElement = document.activeElement;

    const closeModal = () => {
        overlay.classList.remove('active');
        document.removeEventListener('keydown', handleKeydown);
        setTimeout(() => {
            overlay.remove();
            if (previousActiveElement && typeof previousActiveElement.focus === 'function') {
                previousActiveElement.focus();
            }
        }, 200);
    };

    const handleKeydown = (e) => {
        if (e.key === 'Escape') {
            e.preventDefault();
            closeModal();
        } else if (e.key === 'Tab') {
            const focusables = overlay.querySelectorAll('button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])');
            if (focusables.length === 0) return;
            const first = focusables[0];
            const last = focusables[focusables.length - 1];

            if (e.shiftKey && document.activeElement === first) {
                last.focus();
                e.preventDefault();
            } else if (!e.shiftKey && document.activeElement === last) {
                first.focus();
                e.preventDefault();
            }
        }
    };

    closeBtn.addEventListener('click', closeModal);
    doneBtn.addEventListener('click', closeModal);
    overlay.addEventListener('click', (e) => {
        if (e.target === overlay) {
            closeModal();
        }
    });

    document.addEventListener('keydown', handleKeydown);

    // Animate open
    requestAnimationFrame(() => {
        overlay.classList.add('active');
        if (closeBtn) closeBtn.focus();
    });
}

