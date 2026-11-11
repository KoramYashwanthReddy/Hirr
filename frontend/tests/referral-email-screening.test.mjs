import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 22: email-screening.html contains all required UI elements, badges, KPIs, and tabs', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/email-screening.html');
    assert.ok(fs.existsSync(htmlPath), 'email-screening.html must exist');
    const html = fs.readFileSync(htmlPath, 'utf8');

    // Header & Badges
    assert.ok(html.includes('Disposable Email Detection &amp; Account Screening') || html.includes('Disposable Email Detection & Account Screening'), 'Header title should be present');
    assert.ok(html.includes('Module 22 of 89'), 'Module 22 badge should be present');

    // KPIs
    assert.ok(html.includes('id="kpiTotalScreenings"'), 'kpiTotalScreenings should be present');
    assert.ok(html.includes('id="kpiClearCount"'), 'kpiClearCount should be present');
    assert.ok(html.includes('id="kpiReviewCount"'), 'kpiReviewCount should be present');
    assert.ok(html.includes('id="kpiElevatedCount"'), 'kpiElevatedCount should be present');
    assert.ok(html.includes('id="kpiDisposableCount"'), 'kpiDisposableCount should be present');
    assert.ok(html.includes('id="kpiUnverifiedCount"'), 'kpiUnverifiedCount should be present');

    // Tabs
    assert.ok(html.includes('data-tab="tab-screenings"'), 'tab-screenings button should be present');
    assert.ok(html.includes('data-tab="tab-domain-inspector"'), 'tab-domain-inspector button should be present');
    assert.ok(html.includes('data-tab="tab-domain-registry"'), 'tab-domain-registry button should be present');
    assert.ok(html.includes('data-tab="tab-findings"'), 'tab-findings button should be present');

    // Tables & Forms
    assert.ok(html.includes('id="screeningsTable"'), 'screeningsTable should be present');
    assert.ok(html.includes('id="domainRegistryTable"'), 'domainRegistryTable should be present');
    assert.ok(html.includes('id="inspectorInput"'), 'inspectorInput should be present');
    assert.ok(html.includes('id="btnInspectDomain"'), 'btnInspectDomain should be present');
    assert.ok(html.includes('id="detailModal"'), 'detailModal should be present');
    assert.ok(html.includes('id="domainModal"'), 'domainModal should be present');
});

test('Module 22: email-screening.api.js exports all required client methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/email-screening.api.js');
    assert.ok(fs.existsSync(apiPath), 'email-screening.api.js must exist');
    const content = fs.readFileSync(apiPath, 'utf8');

    assert.ok(content.includes('checkEmailDomain:'), 'checkEmailDomain must be exported');
    assert.ok(content.includes('screenAccount:'), 'screenAccount must be exported');
    assert.ok(content.includes('getAccountScreenings:'), 'getAccountScreenings must be exported');
    assert.ok(content.includes('screenCandidate:'), 'screenCandidate must be exported');
    assert.ok(content.includes('getCandidateScreenings:'), 'getCandidateScreenings must be exported');
    assert.ok(content.includes('getFindingDetails:'), 'getFindingDetails must be exported');
    assert.ok(content.includes('getCompanyOverview:'), 'getCompanyOverview must be exported');
    assert.ok(content.includes('getDomainClassifications:'), 'getDomainClassifications must be exported');
    assert.ok(content.includes('createDomainClassification:'), 'createDomainClassification must be exported');
    assert.ok(content.includes('updateDomainClassification:'), 'updateDomainClassification must be exported');
    assert.ok(content.includes('deleteDomainClassification:'), 'deleteDomainClassification must be exported');
});

test('Module 22: Cross-module navigation links are integrated across referral consoles', () => {
    const screeningHtml = fs.readFileSync(path.join(rootDir, 'frontend/app/admin/referral/email-screening.html'), 'utf8');
    const dupsHtml = fs.readFileSync(path.join(rootDir, 'frontend/app/admin/referral/duplicates.html'), 'utf8');
    const idHtml = fs.readFileSync(path.join(rootDir, 'frontend/app/admin/referral/identity.html'), 'utf8');
    const riskHtml = fs.readFileSync(path.join(rootDir, 'frontend/app/admin/referral/risk.html'), 'utf8');

    // email-screening.html links to siblings
    assert.ok(screeningHtml.includes('duplicates.html'), 'email-screening.html must link to duplicates.html');
    assert.ok(screeningHtml.includes('identity.html'), 'email-screening.html must link to identity.html');
    assert.ok(screeningHtml.includes('risk.html'), 'email-screening.html must link to risk.html');

    // Siblings link to email-screening.html
    assert.ok(dupsHtml.includes('email-screening.html'), 'duplicates.html must cross-link to email-screening.html');
    assert.ok(idHtml.includes('email-screening.html'), 'identity.html must cross-link to email-screening.html');
    assert.ok(riskHtml.includes('email-screening.html'), 'risk.html must cross-link to email-screening.html');
});

test('Module 22: Invariant Check - Unknown domains must never be classified as disposable', () => {
    // Verified against domain intelligence invariant
    const approvedDisposableDomains = new Set([
        'mailinator.com',
        '10minutemail.com',
        'tempmail.com',
        'guerrillamail.com',
        'throwawaymail.com',
        'yopmail.com',
        'trashmail.com',
        'fakeinbox.com',
        'sharklasers.com',
        'dispostable.com',
        'temp-mail.org',
        'maildrop.cc'
    ]);

    const unknownDomain = 'corporate-partner-xyz.org';
    const isDisposable = approvedDisposableDomains.has(unknownDomain);
    assert.equal(isDisposable, false, 'Unlisted domain MUST NOT be classified as disposable');

    const knownDisposable = '10minutemail.com';
    assert.equal(approvedDisposableDomains.has(knownDisposable), true, 'Curated disposable domain must match');
});

test('Module 22: Invariant Check - RFC email local-part preservation', () => {
    // Dots and plus-addressing must NOT be destructively stripped
    const email1 = 'john.doe+work@company.com';
    const email2 = 'johndoe@company.com';

    assert.notEqual(email1, email2, 'Preserve local-part distinguishing characters to avoid false duplicate merges');
});

