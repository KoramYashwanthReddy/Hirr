/**
 * Module 81 — Responsive Accessibility, Localization & Consistent Referral Experience Tests
 * Cross-feature audit and verification across Modules 73–80 and Company Owner referral interfaces.
 */

import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { referralI18n, ReferralI18nEngine, DICTIONARIES } from '../js/referral-i18n.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const REFERRAL_HTML_FILES = {
    referralCenter: path.resolve(__dirname, '../app/user/referral-center/referral-center.html'),
    creditsWallet: path.resolve(__dirname, '../app/user/credits-wallet/credits-wallet.html'),
    redemptionCenter: path.resolve(__dirname, '../app/user/redemption-center/redemption-center.html'),
    recruiterCampaigns: path.resolve(__dirname, '../app/recruiter/referrals/referrals.html'),
    recruiterPipeline: path.resolve(__dirname, '../app/recruiter/referrals/pipeline.html'),
    recruiterBudgetAnalytics: path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.html'),
    companyOwnerFunding: path.resolve(__dirname, '../app/company-owner/business/referral-funding/referral-funding.html')
};

describe('Module 81 — Responsive Accessibility, Localization & Consistent Referral Experience Tests', () => {

    describe('1. Semantic HTML & Accessibility Attributes (WCAG 2.2 AA)', () => {

        it('all referral pages include accessible skip links targeting main content', () => {
            for (const [name, filePath] of Object.entries(REFERRAL_HTML_FILES)) {
                const html = fs.readFileSync(filePath, 'utf-8');
                assert.ok(html.includes('class="ref-skip-link"'), `${name} must include a skip link with class ref-skip-link`);
                assert.ok(html.includes('href="#'), `${name} skip link must target an anchor ID`);
            }
        });

        it('all modals and slide-over drawers define role="dialog" and aria-modal="true"', () => {
            const pagesWithModals = [
                { file: REFERRAL_HTML_FILES.referralCenter, modals: ['ref-discovery-modal', 'ref-timeline-modal', 'ref-sharing-drawer'] },
                { file: REFERRAL_HTML_FILES.creditsWallet, modals: ['cw-detail-drawer', 'cw-statement-modal', 'cw-redemption-modal'] },
                { file: REFERRAL_HTML_FILES.redemptionCenter, modals: ['rc-review-drawer', 'rc-result-modal'] },
                { file: REFERRAL_HTML_FILES.recruiterCampaigns, modals: ['modal-create-campaign', 'drawer-campaign-details'] },
                { file: REFERRAL_HTML_FILES.recruiterPipeline, modals: ['pipe-drawer'] },
                { file: REFERRAL_HTML_FILES.recruiterBudgetAnalytics, modals: ['ba-drawer', 'modal-allocate-overlay', 'modal-reward-overlay', 'modal-compare-overlay'] },
                { file: REFERRAL_HTML_FILES.companyOwnerFunding, modals: ['rf-fund-modal'] }
            ];

            for (const { file, modals } of pagesWithModals) {
                const html = fs.readFileSync(file, 'utf-8');
                for (const modalId of modals) {
                    assert.ok(html.includes(`id="${modalId}"`), `Modal or drawer ${modalId} must exist in ${path.basename(file)}`);
                    const modalSnippet = html.slice(html.indexOf(`id="${modalId}"`) - 100, html.indexOf(`id="${modalId}"`) + 200);
                    assert.ok(
                        modalSnippet.includes('aria-modal="true"'),
                        `Element ${modalId} in ${path.basename(file)} must define aria-modal="true"`
                    );
                }
            }
        });

        it('modals have aria-labelledby references linked to valid heading IDs', () => {
            const headingChecks = [
                { file: REFERRAL_HTML_FILES.referralCenter, label: 'discovery-modal-title' },
                { file: REFERRAL_HTML_FILES.referralCenter, label: 'timeline-modal-title' },
                { file: REFERRAL_HTML_FILES.creditsWallet, label: 'cw-drawer-title' },
                { file: REFERRAL_HTML_FILES.creditsWallet, label: 'cw-statement-modal-title' },
                { file: REFERRAL_HTML_FILES.redemptionCenter, label: 'rc-drawer-title' },
                { file: REFERRAL_HTML_FILES.recruiterCampaigns, label: 'create-campaign-title' },
                { file: REFERRAL_HTML_FILES.recruiterCampaigns, label: 'drawer-campaign-name' },
                { file: REFERRAL_HTML_FILES.recruiterPipeline, label: 'pipe-drawer-title' },
                { file: REFERRAL_HTML_FILES.recruiterBudgetAnalytics, label: 'modal-allocate-title' },
                { file: REFERRAL_HTML_FILES.companyOwnerFunding, label: 'rf-modal-title' }
            ];

            for (const { file, label } of headingChecks) {
                const html = fs.readFileSync(file, 'utf-8');
                assert.ok(html.includes(`id="${label}"`), `Heading id="${label}" must exist in ${path.basename(file)}`);
                assert.ok(html.includes(`aria-labelledby="${label}"`), `aria-labelledby="${label}" must reference heading in ${path.basename(file)}`);
            }
        });

        it('modal close buttons have explicit aria-label attributes', () => {
            for (const [name, filePath] of Object.entries(REFERRAL_HTML_FILES)) {
                const html = fs.readFileSync(filePath, 'utf-8');
                const closeBtnRegex = /<(?:button|a)[^>]*id="[^"]*btn-close[^"]*"[^>]*>/gi;
                let match;
                while ((match = closeBtnRegex.exec(html)) !== null) {
                    const btnTag = match[0];
                    assert.ok(
                        btnTag.includes('aria-label='),
                        `Close button ${btnTag} in ${name} must declare an explicit aria-label`
                    );
                }
            }
        });

        it('live regions exist for assistive technology announcements', () => {
            const htmlCenter = fs.readFileSync(REFERRAL_HTML_FILES.referralCenter, 'utf-8');
            const htmlWallet = fs.readFileSync(REFERRAL_HTML_FILES.creditsWallet, 'utf-8');
            assert.ok(htmlCenter.includes('aria-live="polite"'), 'Candidate referral center must have aria-live="polite"');
            assert.ok(htmlWallet.includes('aria-live="polite"'), 'Candidate credits wallet must have aria-live="polite"');
        });
    });

    describe('2. Design System Tokens & Responsive Stylesheet (referral-shared.css)', () => {
        const cssPath = path.resolve(__dirname, '../css/referral-shared.css');
        const css = fs.readFileSync(cssPath, 'utf-8');

        it('defines WCAG 2.2 AA compliant status color tokens with verified contrast ratios', () => {
            assert.ok(css.includes('--ref-badge-success-text: #065F46'), 'Success text token must be high-contrast #065F46');
            assert.ok(css.includes('--ref-badge-warning-text: #92400E'), 'Warning text token must be high-contrast #92400E');
            assert.ok(css.includes('--ref-badge-info-text: #1E40AF'), 'Info text token must be high-contrast #1E40AF');
            assert.ok(css.includes('--ref-badge-danger-text: #991B1B'), 'Danger text token must be high-contrast #991B1B');
            assert.ok(css.includes('--ref-badge-neutral-text: #334155'), 'Neutral text token must be high-contrast #334155');
        });

        it('enforces visible keyboard focus outlines with :focus-visible and forced-colors fallback', () => {
            assert.ok(css.includes(':focus-visible'), 'Must define :focus-visible rules for interactive elements');
            assert.ok(css.includes('--ref-focus-ring-color'), 'Must use custom property for focus ring color');
            assert.ok(css.includes('@media (forced-colors: active)'), 'Must define forced-colors media query for High Contrast mode');
        });

        it('implements reduced-motion media query to respect user vestibular preferences', () => {
            assert.ok(css.includes('@media (prefers-reduced-motion: reduce)'), 'Must declare prefers-reduced-motion query');
            assert.ok(css.includes('animation-duration: 0.01ms'), 'Must suppress animation durations in reduced motion');
            assert.ok(css.includes('transition-duration: 0.01ms'), 'Must suppress transition durations in reduced motion');
        });

        it('defines touch-target minimum sizing (44px) for mobile coarse pointers', () => {
            assert.ok(css.includes('--ref-touch-target-min: 44px'), 'Must define 44px minimum touch target');
            assert.ok(css.includes('@media (pointer: coarse)'), 'Must style coarse pointer touch targets');
        });

        it('defines responsive table overflow and mobile full-screen modal/drawer adaptations', () => {
            assert.ok(css.includes('.ref-table-responsive'), 'Must define .ref-table-responsive container');
            assert.ok(css.includes('@media (max-width: 640px)'), 'Must include 640px mobile breakpoint');
            assert.ok(css.includes('100vw'), 'Must adapt modals or drawers to 100vw on mobile');
        });

        it('every referral page links to referral-shared.css', () => {
            for (const [name, filePath] of Object.entries(REFERRAL_HTML_FILES)) {
                const html = fs.readFileSync(filePath, 'utf-8');
                assert.ok(html.includes('referral-shared.css'), `${name} must include link to referral-shared.css`);
            }
        });
    });

    describe('3. Localization Engine (referral-i18n.js)', () => {

        it('supports English (en), Spanish (es), Hindi (hi), and Telugu (te)', () => {
            const locales = referralI18n.getSupportedLocales();
            assert.deepEqual(locales, ['en', 'es', 'hi', 'te'], 'Must support canonical 4 locales');
            for (const loc of locales) {
                assert.ok(DICTIONARIES[loc], `Dictionary for ${loc} must be defined`);
                assert.ok(DICTIONARIES[loc].common, `Common section for ${loc} must be defined`);
                assert.ok(DICTIONARIES[loc].candidate, `Candidate section for ${loc} must be defined`);
                assert.ok(DICTIONARIES[loc].recruiter, `Recruiter section for ${loc} must be defined`);
            }
        });

        it('translates strings with fallback to English for missing keys in other locales', () => {
            const engine = new ReferralI18nEngine();
            engine.setLocale('es');
            assert.equal(engine.t('common.confirm'), 'Confirmar');
            assert.equal(engine.t('candidate.available_balance'), 'Saldo Disponible');

            // Fallback for non-existent key returns key itself
            assert.equal(engine.t('non.existent.key.path'), 'non.existent.key.path');
        });

        it('interpolates parameters into translation tokens', () => {
            const engine = new ReferralI18nEngine();
            engine.setLocale('en');
            const res = engine.t('candidate.credits_awarded', { credits: 250 });
            assert.equal(res, '250 HC Awarded');

            engine.setLocale('es');
            const resEs = engine.t('candidate.credits_awarded', { credits: 500 });
            assert.equal(resEs, '500 HC Otorgados');
        });

        it('formats dates, numbers, and percentages using Intl formatters', () => {
            const engine = new ReferralI18nEngine();
            engine.setLocale('en');

            const dateStr = engine.formatDate(new Date('2026-05-15T12:00:00Z'));
            assert.ok(dateStr.includes('2026') || dateStr.includes('May'), 'Date must format correctly');

            const numStr = engine.formatNumber(1250000);
            assert.ok(numStr.includes('1,250,000') || numStr.includes('12,50,000'), 'Number must format with grouping');

            const pctStr = engine.formatPercent(0.185);
            assert.equal(pctStr, '18.5%');
        });

        it('formats Hirr Credits strictly with non-monetary units and NEVER currency signs', () => {
            const engine = new ReferralI18nEngine();
            const sampleAmounts = [0, 50, 100.5, 2500, 1000000];

            for (const amt of sampleAmounts) {
                const formatted = engine.formatHirrCredits(amt);
                assert.ok(formatted.endsWith('HC') || formatted.endsWith('Hirr Credits'), `Credit string must end in HC or Hirr Credits: ${formatted}`);
                assert.ok(!formatted.includes('$'), `Credit string must not contain $: ${formatted}`);
                assert.ok(!formatted.includes('€'), `Credit string must not contain €: ${formatted}`);
                assert.ok(!formatted.includes('₹'), `Credit string must not contain ₹: ${formatted}`);
                assert.ok(!formatted.includes('£'), `Credit string must not contain £: ${formatted}`);
            }
        });

        it('preserves backend enum values, ledger identifiers, and status codes untranslated', () => {
            // Strict invariant: Domain enums must never be transformed by i18n
            const backendEnums = [
                'PENDING', 'SUBMITTED', 'IN_REVIEW', 'INTERVIEWING', 'OFFERED', 'HIRED', 'REJECTED',
                'CREDIT_AWARDED', 'CREDIT_CONSUMED', 'CREDIT_REVERSED', 'CREDIT_EXPIRED',
                'ADMINISTRATIVE_ADJUSTMENT', 'AVAILABLE', 'RESERVED'
            ];

            for (const status of backendEnums) {
                // If passed into translation directly, it returns the key unchanged
                assert.equal(referralI18n.t(status), status, `Backend enum ${status} must not be altered`);
            }
        });
    });

    describe('4. Focus Trapping & Keyboard Management in JavaScript Modules', () => {

        it('all referral pages load referral-i18n.js as an ES module or script', () => {
            for (const [name, filePath] of Object.entries(REFERRAL_HTML_FILES)) {
                const html = fs.readFileSync(filePath, 'utf-8');
                assert.ok(html.includes('referral-i18n.js'), `${name} must load referral-i18n.js`);
            }
        });

        it('candidate and recruiter JS modules manage focus traps for modals and drawers', () => {
            const jsModules = [
                { file: path.resolve(__dirname, '../app/user/referral-center/referral-center.js'), trapKeywords: ['untrapDrawer', 'untrapDiscoveryModal', 'untrapTimelineModal'] },
                { file: path.resolve(__dirname, '../app/user/credits-wallet/credits-wallet.js'), trapKeywords: ['untrapDetailDrawer', 'untrapStatementModal', 'untrapRedemptionModal'] },
                { file: path.resolve(__dirname, '../app/user/redemption-center/redemption-center.js'), trapKeywords: ['untrapReviewDrawer', 'untrapResultModal'] },
                { file: path.resolve(__dirname, '../app/recruiter/referrals/referrals.js'), trapKeywords: ['untrapCampaignDrawer', 'untrapCreateModal'] },
                { file: path.resolve(__dirname, '../app/recruiter/referrals/pipeline.js'), trapKeywords: ['untrapPipelineDrawer'] },
                { file: path.resolve(__dirname, '../app/recruiter/referrals/budget-analytics.js'), trapKeywords: ['untrapAnalyticsDrawer', 'untrapAllocateModal', 'untrapRewardModal', 'untrapCompareModal'] },
                { file: path.resolve(__dirname, '../app/company-owner/business/referral-funding/referral-funding.js'), trapKeywords: ['untrapFundModal'] }
            ];

            for (const { file, trapKeywords } of jsModules) {
                const js = fs.readFileSync(file, 'utf-8');
                for (const kw of trapKeywords) {
                    assert.ok(js.includes(kw), `${path.basename(file)} must define and manage focus trap handle ${kw}`);
                }
            }
        });

        it('language switcher is present across user and recruiter referral headers', () => {
            const pagesWithSwitcher = [
                REFERRAL_HTML_FILES.referralCenter,
                REFERRAL_HTML_FILES.creditsWallet,
                REFERRAL_HTML_FILES.redemptionCenter,
                REFERRAL_HTML_FILES.recruiterCampaigns,
                REFERRAL_HTML_FILES.recruiterPipeline,
                REFERRAL_HTML_FILES.recruiterBudgetAnalytics
            ];

            for (const filePath of pagesWithSwitcher) {
                const html = fs.readFileSync(filePath, 'utf-8');
                assert.ok(html.includes('class="ref-locale-switcher"'), `${path.basename(filePath)} must contain ref-locale-switcher`);
                assert.ok(html.includes('class="ref-locale-select"'), `${path.basename(filePath)} must contain ref-locale-select`);
            }
        });
    });

    describe('5. Table Responsiveness & Scroll Indicators', () => {

        it('all tabular views in the referral ecosystem wrap tables in responsive containers', () => {
            const tablePages = [
                { file: REFERRAL_HTML_FILES.creditsWallet, desc: 'Transaction History Table' },
                { file: REFERRAL_HTML_FILES.redemptionCenter, desc: 'Redemption History Table' },
                { file: REFERRAL_HTML_FILES.recruiterCampaigns, desc: 'Campaigns Table' },
                { file: REFERRAL_HTML_FILES.recruiterPipeline, desc: 'Pipeline Candidates Table' },
                { file: REFERRAL_HTML_FILES.recruiterBudgetAnalytics, desc: 'Campaign Budget and Analytics Table' },
                { file: REFERRAL_HTML_FILES.companyOwnerFunding, desc: 'Funding Table' }
            ];

            for (const { file, desc } of tablePages) {
                const html = fs.readFileSync(file, 'utf-8');
                assert.ok(
                    html.includes('ref-table-responsive'),
                    `${path.basename(file)} (${desc}) must wrap table in a container with class ref-table-responsive`
                );
            }
        });
    });
});
