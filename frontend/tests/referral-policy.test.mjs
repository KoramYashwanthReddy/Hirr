import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

test('Module 18: campaigns.html contains Policy Governance and Campaign Approval UI elements', () => {
    const htmlPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="drawer-policy-card"'), 'drawer-policy-card should be present');
    assert.ok(html.includes('id="drawer-policy-name"'), 'drawer-policy-name should be present');
    assert.ok(html.includes('id="drawer-policy-status-badge"'), 'drawer-policy-status-badge should be present');
    assert.ok(html.includes('id="drawer-policy-require-approval"'), 'drawer-policy-require-approval should be present');
    assert.ok(html.includes('id="drawer-policy-sep-duties"'), 'drawer-policy-sep-duties should be present');
    assert.ok(html.includes('id="drawer-policy-checksum"'), 'drawer-policy-checksum should be present');
    assert.ok(html.includes('id="btn-eval-policy"'), 'btn-eval-policy should be present');
    assert.ok(html.includes('id="btn-submit-approval"'), 'btn-submit-approval should be present');
    assert.ok(html.includes('id="btn-review-approval"'), 'btn-review-approval should be present');
    assert.ok(html.includes('id="drawer-policy-eval-results"'), 'drawer-policy-eval-results should be present');
    assert.ok(html.includes('id="drawer-approval-history"'), 'drawer-approval-history should be present');
    assert.ok(html.includes('id="modal-campaign-approval-review"'), 'modal-campaign-approval-review modal should be present');
    assert.ok(html.includes('id="form-campaign-approval-review"'), 'form-campaign-approval-review should be present');
    assert.ok(html.includes('id="review-decision-select"'), 'review-decision-select should be present');
    assert.ok(html.includes('id="review-rejection-reason-code"'), 'review-rejection-reason-code should be present');
    assert.ok(html.includes('id="review-notes-input"'), 'review-notes-input should be present');
});

test('Module 18: campaigns.api.js exports all Module 18 policy versioning and campaign approval methods', () => {
    const apiPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.api.js');
    const content = fs.readFileSync(apiPath, 'utf8');

    assert.ok(content.includes('submitCampaignForApproval('), 'submitCampaignForApproval method should be declared');
    assert.ok(content.includes('approveCampaign('), 'approveCampaign method should be declared');
    assert.ok(content.includes('rejectCampaign('), 'rejectCampaign method should be declared');
    assert.ok(content.includes('getCampaignApprovalHistory('), 'getCampaignApprovalHistory method should be declared');
    assert.ok(content.includes('evaluateCampaignPolicy('), 'evaluateCampaignPolicy method should be declared');
    assert.ok(content.includes('createPolicyVersion('), 'createPolicyVersion method should be declared');
    assert.ok(content.includes('updateDraftPolicyVersion('), 'updateDraftPolicyVersion method should be declared');
    assert.ok(content.includes('publishPolicyVersion('), 'publishPolicyVersion method should be declared');
    assert.ok(content.includes('retirePolicyVersion('), 'retirePolicyVersion method should be declared');
    assert.ok(content.includes('getPolicyVersion('), 'getPolicyVersion method should be declared');
    assert.ok(content.includes('getPolicyVersions('), 'getPolicyVersions method should be declared');
    assert.ok(content.includes('getActivePublishedPolicy('), 'getActivePublishedPolicy method should be declared');
    assert.ok(content.includes('getPolicyImpact('), 'getPolicyImpact method should be declared');
    assert.ok(content.includes('/api/v1/referrals/policies'), 'Policy endpoint path must be registered');
});

test('Module 18: campaigns.js integrates policy governance drawer rendering and approval actions', () => {
    const jsPath = path.join(rootDir, 'frontend/app/admin/referral/campaigns.js');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(js.includes('loadCampaignPolicyGovernance('), 'loadCampaignPolicyGovernance helper must be implemented');
    assert.ok(js.includes('renderCampaignApprovalHistory('), 'renderCampaignApprovalHistory helper must be implemented');
    assert.ok(js.includes('renderPolicyEvaluationResults('), 'renderPolicyEvaluationResults helper must be implemented');
    assert.ok(js.includes('openApprovalReviewModal('), 'openApprovalReviewModal helper must be implemented');
    assert.ok(js.includes('btn-eval-policy'), 'btn-eval-policy event listener must be hooked');
    assert.ok(js.includes('btn-submit-approval'), 'btn-submit-approval event listener must be hooked');
    assert.ok(js.includes('btn-review-approval'), 'btn-review-approval event listener must be hooked');
    assert.ok(js.includes('form-campaign-approval-review'), 'form-campaign-approval-review submit listener must be hooked');
});

test('Module 18: Policy Versioning & State Machine Simulation - Strict Immutability and Separation of Duties', () => {
    // 1. Policy Version Model Simulation
    const policies = [];

    function createPolicyDraft(companyId, code, name, options = {}) {
        const nextVersion = policies.filter(p => p.companyId === companyId && p.code === code).length + 1;
        const draft = {
            id: policies.length + 1,
            companyId,
            code,
            name,
            versionNumber: nextVersion,
            status: 'DRAFT',
            requireCampaignApproval: options.requireCampaignApproval ?? true,
            enforceSeparationOfDuties: options.enforceSeparationOfDuties ?? true,
            maxAnnualBountyPayout: options.maxAnnualBountyPayout ?? 10000,
            maxCampaignDurationDays: options.maxCampaignDurationDays ?? 365,
            requireJobAssociation: options.requireJobAssociation ?? true,
            checksum: null
        };
        policies.push(draft);
        return draft;
    }

    function publishPolicy(policyId, userId) {
        const p = policies.find(x => x.id === policyId);
        assert.ok(p, 'Policy must exist');
        assert.notEqual(p.status, 'RETIRED', 'Cannot publish retired policy');
        p.status = 'PUBLISHED';
        p.publishedByUserId = userId;
        p.checksum = `sha256_${p.code}_v${p.versionNumber}_${p.requireCampaignApproval}_${p.enforceSeparationOfDuties}`;
        return p;
    }

    function updatePolicyDraft(policyId, updates) {
        const p = policies.find(x => x.id === policyId);
        assert.ok(p, 'Policy must exist');
        if (p.status !== 'DRAFT') {
            throw new Error(`Policy version #${policyId} is strictly immutable in status ${p.status}`);
        }
        Object.assign(p, updates);
        return p;
    }

    const draftPolicy = createPolicyDraft(10, 'CORP_STD', 'Standard Corporate Policy', {
        requireCampaignApproval: true,
        enforceSeparationOfDuties: true
    });
    assert.equal(draftPolicy.versionNumber, 1);
    assert.equal(draftPolicy.status, 'DRAFT');

    // Updating draft is permitted
    updatePolicyDraft(draftPolicy.id, { maxCampaignDurationDays: 180 });
    assert.equal(draftPolicy.maxCampaignDurationDays, 180);

    // Publishing locks immutability
    const publishedPolicy = publishPolicy(draftPolicy.id, 999);
    assert.equal(publishedPolicy.status, 'PUBLISHED');
    assert.ok(publishedPolicy.checksum.startsWith('sha256_'));

    // Attempting to modify published policy must throw immutability violation
    assert.throws(() => {
        updatePolicyDraft(publishedPolicy.id, { maxCampaignDurationDays: 90 });
    }, /strictly immutable/);

    // 2. Campaign Approval & Separation of Duties Simulation
    const campaigns = [];
    const approvals = [];

    const camp = {
        id: 101,
        companyId: 10,
        name: 'Staff Software Engineer',
        status: 'DRAFT',
        ownerUserId: 100,
        createdByUserId: 100,
        policyVersionId: null,
        bountyAmount: 5000,
        durationDays: 120,
        activeJobsCount: 2
    };
    campaigns.push(camp);

    function submitForApproval(campaignId, policyVersionId, submitterUserId) {
        const c = campaigns.find(x => x.id === campaignId);
        assert.ok(c.status === 'DRAFT' || c.status === 'REJECTED', 'Illegal submission transition');
        const p = policies.find(x => x.id === policyVersionId && x.status === 'PUBLISHED');
        assert.ok(p, 'Target policy must be published');
        c.policyVersionId = p.id;
        c.status = 'PENDING_APPROVAL';
        approvals.push({
            campaignId: c.id,
            decision: 'SUBMITTED',
            submittedByUserId: submitterUserId
        });
        return c;
    }

    function approveCampaign(campaignId, reviewerUserId) {
        const c = campaigns.find(x => x.id === campaignId);
        assert.equal(c.status, 'PENDING_APPROVAL', 'Only pending campaigns can be approved');
        const p = policies.find(x => x.id === c.policyVersionId);
        const lastSubmission = approvals.filter(a => a.campaignId === campaignId && a.decision === 'SUBMITTED').slice(-1)[0];

        if (p.enforceSeparationOfDuties) {
            if (reviewerUserId === lastSubmission.submittedByUserId ||
                reviewerUserId === c.ownerUserId ||
                reviewerUserId === c.createdByUserId) {
                throw new Error('Separation of duties violation: Submitter/owner cannot self-approve campaign');
            }
        }

        c.status = 'APPROVED';
        approvals.push({
            campaignId: c.id,
            decision: 'APPROVED',
            decidedByUserId: reviewerUserId
        });
        return c;
    }

    // Submit campaign
    submitForApproval(camp.id, publishedPolicy.id, 100);
    assert.equal(camp.status, 'PENDING_APPROVAL');

    // Self-approval by submitter (User 100) must fail
    assert.throws(() => {
        approveCampaign(camp.id, 100);
    }, /Separation of duties violation/);
    assert.equal(camp.status, 'PENDING_APPROVAL');

    // Independent reviewer (User 200) successfully approves
    approveCampaign(camp.id, 200);
    assert.equal(camp.status, 'APPROVED');

    // 3. Deterministic Policy Evaluation Simulation
    function evaluatePolicy(c, p) {
        const reasons = [];
        if (p.requireCampaignApproval && c.status !== 'APPROVED' && c.status !== 'ACTIVE' && c.status !== 'SCHEDULED') {
            reasons.push('CAMPAIGN_NOT_APPROVED');
        }
        if (p.requireJobAssociation && c.activeJobsCount <= 0) {
            reasons.push('JOB_CONFIGURATION_INVALID');
        }
        if (c.durationDays > p.maxCampaignDurationDays) {
            reasons.push('CAMPAIGN_DURATION_EXCEEDED');
        }
        if (c.bountyAmount > p.maxAnnualBountyPayout) {
            reasons.push('BOUNTY_CAP_EXCEEDED');
        }
        return {
            eligible: reasons.length === 0,
            outcome: reasons.length === 0 ? 'ELIGIBLE' : 'INELIGIBLE',
            blockingReasons: reasons
        };
    }

    const evalResultApproved = evaluatePolicy(camp, publishedPolicy);
    assert.equal(evalResultApproved.eligible, true);
    assert.equal(evalResultApproved.outcome, 'ELIGIBLE');

    // Violating duration limit
    camp.durationDays = 250; // exceeds 180 max
    const evalResultOverDuration = evaluatePolicy(camp, publishedPolicy);
    assert.equal(evalResultOverDuration.eligible, false);
    assert.ok(evalResultOverDuration.blockingReasons.includes('CAMPAIGN_DURATION_EXCEEDED'));
});

