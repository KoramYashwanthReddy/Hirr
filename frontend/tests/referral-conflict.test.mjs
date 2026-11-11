import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 17: campaigns.html contains Attribution Conflict and Arbitration UI elements', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="drawer-conflicts-list"'), 'drawer-conflicts-list container should be present');
    assert.ok(html.includes('id="drawer-conflicts-count-badge"'), 'drawer-conflicts-count-badge should be present');
    assert.ok(html.includes('id="btn-refresh-conflicts"'), 'btn-refresh-conflicts button should be present');
    assert.ok(html.includes('id="modal-resolve-conflict"'), 'modal-resolve-conflict modal backdrop should be present');
    assert.ok(html.includes('id="form-resolve-conflict"'), 'form-resolve-conflict form should be present');
    assert.ok(html.includes('id="resolve-decision-select"'), 'resolve-decision-select dropdown should be present');
    assert.ok(html.includes('id="resolve-reason-code"'), 'resolve-reason-code input should be present');
    assert.ok(html.includes('id="resolve-justification"'), 'resolve-justification input should be present');
});

test('Module 17: campaigns.api.js exports all Module 17 conflict arbitration and interaction methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.api.js');
    const content = fs.readFileSync(apiPath, 'utf8');

    assert.ok(content.includes('getAttributionConflicts('), 'getAttributionConflicts method should be declared');
    assert.ok(content.includes('getAttributionConflictById('), 'getAttributionConflictById method should be declared');
    assert.ok(content.includes('resolveAttributionConflict('), 'resolveAttributionConflict method should be declared');
    assert.ok(content.includes('correctAttribution('), 'correctAttribution method should be declared');
    assert.ok(content.includes('getAttributionInteractions('), 'getAttributionInteractions method should be declared');
    assert.ok(content.includes('/api/v1/referrals/attribution-conflicts'), 'Endpoint path should match canonical REST prefix');
    assert.ok(content.includes('/api/v1/referrals/attribution-interactions'), 'Interactions endpoint path should match canonical REST prefix');
});

test('Module 17: campaigns.js integrates conflict drawer rendering and modal arbitration handlers', () => {
    const jsPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.js');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(js.includes('loadCampaignConflicts('), 'loadCampaignConflicts helper must be implemented');
    assert.ok(js.includes('renderCampaignConflicts('), 'renderCampaignConflicts helper must be implemented');
    assert.ok(js.includes('openResolveConflictModal('), 'openResolveConflictModal helper must be implemented');
    assert.ok(js.includes('btn-refresh-conflicts'), 'btn-refresh-conflicts event listener must be hooked');
    assert.ok(js.includes('form-resolve-conflict'), 'form-resolve-conflict submit listener must be hooked');
});

test('Module 17: Multi-Click & Conflict Engine simulation - repeat visits vs competing claims', () => {
    const attributions = new Map();
    const conflicts = [];
    const interactions = [];

    function processReferralClick(candidateId, companyId, jobId, referrerId, tokenId) {
        const key = `${companyId}:${jobId}:${candidateId}`;
        const existing = attributions.get(key);

        if (!existing) {
            const attr = {
                id: attributions.size + 1,
                companyId,
                jobId,
                candidateId,
                referrerId,
                tokenId,
                status: 'ATTRIBUTED',
                version: 0
            };
            attributions.set(key, attr);
            interactions.push({
                type: 'ATTRIBUTION_ESTABLISHED',
                attributionId: attr.id,
                referrerId,
                outcome: 'PROCESSED'
            });
            return { outcome: 'NEWLY_ESTABLISHED', attribution: attr };
        }

        // Rule A: Same referrer repeat click
        if (existing.referrerId === referrerId) {
            interactions.push({
                type: 'REFERRAL_CONTEXT_REUSED',
                attributionId: existing.id,
                referrerId,
                outcome: 'PROCESSED'
            });
            return { outcome: 'EXISTING_PRESERVED', attribution: existing };
        }

        // Rule C: Competing referrer claim -> FIRST-TOUCH INVARIANT ENFORCED
        const conflict = {
            id: conflicts.length + 1,
            attributionId: existing.id,
            existingReferrerId: existing.referrerId,
            competingReferrerId: referrerId,
            classification: 'COMPETING_REFERRER',
            status: 'PENDING_REVIEW',
            version: 0
        };
        conflicts.push(conflict);

        interactions.push({
            type: 'ATTRIBUTION_CONFLICT_DETECTED',
            attributionId: existing.id,
            referrerId,
            outcome: 'CONFLICT_RECORDED'
        });

        return {
            outcome: 'CONFLICT_DETECTED',
            attribution: existing,
            conflict
        };
    }

    // Step 1: Referrer A (101) refers Candidate (500) for Job (200)
    const step1 = processReferralClick(500, 1, 200, 101, 'tok_alice_101');
    assert.equal(step1.outcome, 'NEWLY_ESTABLISHED');
    assert.equal(step1.attribution.referrerId, 101);
    assert.equal(conflicts.length, 0);

    // Step 2: Referrer A repeats click -> Preserved, no conflict logged
    const step2 = processReferralClick(500, 1, 200, 101, 'tok_alice_101');
    assert.equal(step2.outcome, 'EXISTING_PRESERVED');
    assert.equal(step2.attribution.referrerId, 101);
    assert.equal(conflicts.length, 0);

    // Step 3: Competing Referrer B (999) arrives -> First-touch preserved, conflict recorded in review queue
    const step3 = processReferralClick(500, 1, 200, 999, 'tok_bob_999');
    assert.equal(step3.outcome, 'CONFLICT_DETECTED');
    assert.equal(step3.attribution.referrerId, 101); // Untouched!
    assert.equal(conflicts.length, 1);
    assert.equal(conflicts[0].existingReferrerId, 101);
    assert.equal(conflicts[0].competingReferrerId, 999);
    assert.equal(conflicts[0].status, 'PENDING_REVIEW');
});

test('Module 17: Authorized Conflict Arbitration and Optimistic Concurrency Simulation', () => {
    let conflict = {
        id: 1,
        attributionId: 10,
        existingReferrerId: 101,
        competingReferrerId: 999,
        classification: 'COMPETING_REFERRER',
        status: 'PENDING_REVIEW',
        resolutionDecision: null,
        version: 0
    };

    let attribution = {
        id: 10,
        referrerId: 101,
        version: 0
    };

    function resolveConflict(decision, reasonCode, justification, expectedVersion) {
        if (expectedVersion !== conflict.version) {
            throw new Error(`Version mismatch: expected ${expectedVersion} but was ${conflict.version}`);
        }
        if (conflict.status === 'RESOLVED') {
            throw new Error('Already resolved');
        }

        if (decision === 'REASSIGN_TO_COMPETING') {
            attribution.referrerId = conflict.competingReferrerId;
            attribution.version += 1;
        }

        conflict.status = 'RESOLVED';
        conflict.resolutionDecision = decision;
        conflict.reasonCode = reasonCode;
        conflict.justification = justification;
        conflict.version += 1;

        return { conflict, attribution };
    }

    // Attempt concurrent resolve with stale version 99
    assert.throws(() => {
        resolveConflict('PRESERVE_EXISTING', 'FIRST_TOUCH', 'Valid', 99);
    }, /Version mismatch/);

    // Valid resolve: Reassign to competing claimant
    const result = resolveConflict('REASSIGN_TO_COMPETING', 'MANUAL_ARBITRATION', 'Evidence shows Bob originated candidate', 0);
    assert.equal(result.conflict.status, 'RESOLVED');
    assert.equal(result.conflict.resolutionDecision, 'REASSIGN_TO_COMPETING');
    assert.equal(result.attribution.referrerId, 999);
    assert.equal(result.conflict.version, 1);
});

