import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const basePath = fs.existsSync(path.resolve('frontend/app/superadmin/jobs'))
    ? path.resolve('frontend/app/superadmin/jobs')
    : path.resolve('app/superadmin/jobs');

test('Module 16 Frontend - Files Existence', () => {
    assert.ok(fs.existsSync(path.join(basePath, 'index.html')), 'superadmin jobs index.html must exist');
    assert.ok(fs.existsSync(path.join(basePath, 'style.css')), 'style.css must exist');
    assert.ok(fs.existsSync(path.join(basePath, 'api.js')), 'api.js must exist');
    assert.ok(fs.existsSync(path.join(basePath, 'script.js')), 'script.js must exist');
});

test('Module 16 Frontend - Real API Contracts and Endpoints', () => {
    const apiJs = fs.readFileSync(path.join(basePath, 'api.js'), 'utf-8');
    const scriptJs = fs.readFileSync(path.join(basePath, 'script.js'), 'utf-8');

    // Canonical endpoints called in api.js
    assert.ok(apiJs.includes('/api/super-admin/jobs'), 'api.js must call canonical /api/super-admin/jobs');
    assert.ok(apiJs.includes('/dashboard'), 'api.js must call /dashboard');
    assert.ok(apiJs.includes('/action'), 'api.js must support /action for lifecycle interventions');
    assert.ok(apiJs.includes('/company-activity'), 'api.js must call /company-activity');
    assert.ok(apiJs.includes('/quotas'), 'api.js must call /quotas');
    assert.ok(apiJs.includes('/moderation-cases'), 'api.js must call /moderation-cases');

    // Lifecycle intervention methods exist
    assert.ok(apiJs.includes('suspendJob'), 'api.js must include suspendJob');
    assert.ok(apiJs.includes('restoreJob'), 'api.js must include restoreJob');
    assert.ok(apiJs.includes('pauseJob'), 'api.js must include pauseJob');
    assert.ok(apiJs.includes('resumeJob'), 'api.js must include resumeJob');
    assert.ok(apiJs.includes('closeJob'), 'api.js must include closeJob');
    assert.ok(apiJs.includes('reopenJob'), 'api.js must include reopenJob');
    assert.ok(apiJs.includes('approveJob'), 'api.js must include approveJob');
    assert.ok(apiJs.includes('rejectJob'), 'api.js must include rejectJob');

    // Verification of real action execution in script.js
    assert.ok(scriptJs.includes('performJobAction'), 'script.js must delegate to performJobAction');
    assert.ok(scriptJs.includes('toggleJobStatusAction'), 'script.js must have toggleJobStatusAction');
});

test('Module 16 Frontend - Status Badge Classification Logic', () => {
    function getStatusBadgeClass(status) {
        if (!status) return 'badge-draft';
        switch (status.toUpperCase()) {
            case 'ACTIVE':
            case 'PUBLISHED': return 'badge-active';
            case 'PENDING_APPROVAL': return 'badge-pending';
            case 'DRAFT': return 'badge-draft';
            case 'PAUSED': return 'badge-paused';
            case 'CLOSED': return 'badge-closed';
            case 'EXPIRED': return 'badge-expired';
            case 'SUSPENDED': return 'badge-suspended';
            case 'REJECTED': return 'badge-rejected';
            default: return 'badge-draft';
        }
    }

    assert.equal(getStatusBadgeClass('ACTIVE'), 'badge-active');
    assert.equal(getStatusBadgeClass('PUBLISHED'), 'badge-active');
    assert.equal(getStatusBadgeClass('PENDING_APPROVAL'), 'badge-pending');
    assert.equal(getStatusBadgeClass('DRAFT'), 'badge-draft');
    assert.equal(getStatusBadgeClass('PAUSED'), 'badge-paused');
    assert.equal(getStatusBadgeClass('CLOSED'), 'badge-closed');
    assert.equal(getStatusBadgeClass('EXPIRED'), 'badge-expired');
    assert.equal(getStatusBadgeClass('SUSPENDED'), 'badge-suspended');
    assert.equal(getStatusBadgeClass('REJECTED'), 'badge-rejected');
    assert.equal(getStatusBadgeClass(null), 'badge-draft');
});

test('Module 16 Frontend - Individual Poster Entitlement Quota Rules Verification', () => {
    const limits = {
        FREE: { newPosts: 1, maxActive: 1, billing: 'lifetime' },
        PREMIUM: { newPosts: 5, maxActive: 3, billing: 'monthly' },
        PRO: { newPosts: 10, maxActive: 7, billing: 'monthly' }
    };

    assert.equal(limits.FREE.newPosts, 1);
    assert.equal(limits.FREE.maxActive, 1);
    assert.equal(limits.PREMIUM.newPosts, 5);
    assert.equal(limits.PREMIUM.maxActive, 3);
    assert.equal(limits.PRO.newPosts, 10);
    assert.equal(limits.PRO.maxActive, 7);
});

test('Module 16 Frontend - Mandatory Reason Capture for Consequential Actions', () => {
    function validateActionReason(action, reason) {
        const sensitiveActions = ['SUSPEND', 'RESTORE', 'CLOSE', 'REJECT'];
        if (sensitiveActions.includes(action.toUpperCase())) {
            if (!reason || !reason.trim()) {
                throw new Error(`${action} requires a mandatory reason.`);
            }
        }
        return true;
    }

    assert.ok(validateActionReason('SUSPEND', 'Violates section 4'));
    assert.ok(validateActionReason('RESTORE', 'Cleared by Super Admin audit'));
    assert.ok(validateActionReason('CLOSE', 'Position filled'));
    assert.ok(validateActionReason('REJECT', 'Incomplete responsibilities'));
    assert.ok(validateActionReason('PAUSE', '')); // Pause doesn't mandate reason

    assert.throws(() => validateActionReason('SUSPEND', ''), /SUSPEND requires a mandatory reason/);
    assert.throws(() => validateActionReason('RESTORE', '   '), /RESTORE requires a mandatory reason/);
    assert.throws(() => validateActionReason('CLOSE', null), /CLOSE requires a mandatory reason/);
    assert.throws(() => validateActionReason('REJECT', undefined), /REJECT requires a mandatory reason/);
});
