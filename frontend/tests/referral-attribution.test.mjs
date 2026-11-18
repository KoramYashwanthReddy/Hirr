import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 16: campaigns.html contains First-Touch Attribution UI elements', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="drawer-attributions-list"'), 'drawer-attributions-list container should be present');
    assert.ok(html.includes('id="drawer-attributions-count-badge"'), 'drawer-attributions-count-badge should be present');
    assert.ok(html.includes('id="btn-refresh-attributions"'), 'btn-refresh-attributions button should be present');
    assert.ok(html.includes('First-Touch Attributions'), 'Section title First-Touch Attributions should be present');
});

test('Module 16: campaigns.api.js exports all Module 16 first-touch attribution client methods', async () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.api.js');
    const content = fs.readFileSync(apiPath, 'utf8');

    assert.ok(content.includes('establishAttribution('), 'establishAttribution method should be declared');
    assert.ok(content.includes('associateApplication('), 'associateApplication method should be declared');
    assert.ok(content.includes('getMyAttributions('), 'getMyAttributions method should be declared');
    assert.ok(content.includes('getCompanyAttributions('), 'getCompanyAttributions method should be declared');
    assert.ok(content.includes('getAttributionById('), 'getAttributionById method should be declared');
    assert.ok(content.includes('/api/v1/referrals/attributions'), 'Endpoint path should match canonical REST prefix');
});

test('Module 16: campaigns.js integrates attribution drawer rendering and first-touch logic', () => {
    const jsPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.js');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(js.includes('loadCampaignAttributions('), 'loadCampaignAttributions helper must be implemented');
    assert.ok(js.includes('renderCampaignAttributions('), 'renderCampaignAttributions helper must be implemented');
    assert.ok(js.includes('btn-refresh-attributions'), 'btn-refresh-attributions event listener must be hooked');
});

test('Module 16: candidate registration API preserves referral context token', () => {
    const legacyRegisterPath = path.join(rootDir, 'frontend/auth/register');
    assert.ok(!fs.existsSync(legacyRegisterPath), 'frontend/auth/register legacy files must be eliminated in favor of React');

    const registerApiPath = path.join(rootDir, 'frontend/src/features/auth/api/register.api.ts');
    assert.ok(fs.existsSync(registerApiPath), 'register.api.ts must exist');
    const regApi = fs.readFileSync(registerApiPath, 'utf8');

    assert.ok(regApi.includes('userData.referralToken'), 'registerApi should bind referralToken property to register payload');
    assert.ok(regApi.includes('hyrr_ref_token'), 'registerApi should inspect hyrr_ref_token session storage');
});

test('Module 16: First-Touch Invariant simulation - competing second token must not overwrite winner', () => {
    // Domain simulation of first-touch invariant
    const attributionLedger = new Map();

    function evaluateFirstTouch(candidateId, companyId, jobId, referrerId, tokenId) {
        const scopeKey = `${companyId}:${jobId}:${candidateId}`;
        const existing = attributionLedger.get(scopeKey);

        if (!existing) {
            const newRecord = {
                id: attributionLedger.size + 1,
                candidateId,
                companyId,
                jobId,
                referrerId,
                tokenId,
                firstInteractionAt: new Date().toISOString(),
                outcome: 'NEWLY_ESTABLISHED'
            };
            attributionLedger.set(scopeKey, newRecord);
            return newRecord;
        }

        if (existing.referrerId === referrerId) {
            return {
                ...existing,
                outcome: 'EXISTING_PRESERVED'
            };
        }

        // Competing referral: FIRST-TOUCH INVARIANT ENFORCED
        return {
            ...existing,
            outcome: 'CONFLICT_DETECTED',
            competingReferrerId: referrerId,
            preservedReferrerId: existing.referrerId
        };
    }

    // Step 1: Referrer 101 refers Candidate 500 for Job 200
    const touch1 = evaluateFirstTouch(500, 1, 200, 101, 'tok_alice_101');
    assert.equal(touch1.outcome, 'NEWLY_ESTABLISHED');
    assert.equal(touch1.referrerId, 101);

    // Step 2: Same Referrer 101 repeats the action (e.g. reload or second link)
    const touch2 = evaluateFirstTouch(500, 1, 200, 101, 'tok_alice_101');
    assert.equal(touch2.outcome, 'EXISTING_PRESERVED');
    assert.equal(touch2.referrerId, 101);

    // Step 3: Competing Referrer 999 attempts to refer same Candidate 500 for same Job 200
    const touch3 = evaluateFirstTouch(500, 1, 200, 999, 'tok_bob_999');
    assert.equal(touch3.outcome, 'CONFLICT_DETECTED');
    assert.equal(touch3.preservedReferrerId, 101);
    assert.equal(touch3.referrerId, 101, 'Original referrer 101 must remain preserved');
});

test('Module 16: Multi-job attribution scope allows distinct referrers across separate job opportunities', () => {
    const attributionLedger = new Map();

    function evaluateJobSpecificTouch(candidateId, companyId, jobId, referrerId) {
        const scopeKey = `${companyId}:${jobId}:${candidateId}`;
        if (!attributionLedger.has(scopeKey)) {
            attributionLedger.set(scopeKey, { candidateId, companyId, jobId, referrerId });
        }
        return attributionLedger.get(scopeKey);
    }

    // Candidate 500 referred for Job 101 (Software Engineer) by Referrer 10
    const job1Touch = evaluateJobSpecificTouch(500, 1, 101, 10);
    assert.equal(job1Touch.referrerId, 10);

    // Same Candidate 500 referred for Job 102 (Product Manager) by Referrer 20
    const job2Touch = evaluateJobSpecificTouch(500, 1, 102, 20);
    assert.equal(job2Touch.referrerId, 20, 'Independent job opportunity must allow distinct legitimate referrer');

    // Attempting to overwrite Job 101 with Referrer 20 must preserve Referrer 10
    const job1TouchRetry = evaluateJobSpecificTouch(500, 1, 101, 20);
    assert.equal(job1TouchRetry.referrerId, 10, 'Job 101 first-touch must stay with Referrer 10');
});

