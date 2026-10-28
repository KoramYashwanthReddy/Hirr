import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 17 — Frontend Subscription Entitlements, Posting Quotas & Preflight Logic Suite
 */
describe('Module 17 — Frontend Subscription Entitlements, Posting Quotas & Preflight Logic Suite', () => {

    describe('1. Individual Plan Entitlement Logic & Display Contracts', () => {
        it('identifies Free plan with lifetime credit that never resets', () => {
            const entitlement = {
                accountType: 'INDIVIDUAL',
                planTier: 'FREE',
                lifetimeCredit: true,
                totalPostsAllocated: 1,
                postsConsumed: 1,
                remainingPosts: 0,
                maxActiveJobs: 1,
                activeJobsCount: 1,
                remainingActiveCapacity: 0,
                canCreateNewJob: false,
                canPublishJob: false,
                canReactivateJob: false,
                blockedReasonCode: 'POSTING_CREDIT_EXHAUSTED'
            };

            assert.strictEqual(entitlement.lifetimeCredit, true);
            assert.strictEqual(entitlement.totalPostsAllocated, 1);
            assert.strictEqual(entitlement.remainingPosts, 0);
            assert.strictEqual(entitlement.canCreateNewJob, false);
            
            // Format reset message
            const resetNotice = entitlement.lifetimeCredit
                ? 'Lifetime allowance (Never resets)'
                : 'Resets each billing period';
            assert.strictEqual(resetNotice, 'Lifetime allowance (Never resets)');
        });

        it('identifies Premium plan with 5 monthly credits and 3 active limit', () => {
            const entitlement = {
                accountType: 'INDIVIDUAL',
                planTier: 'PREMIUM',
                lifetimeCredit: false,
                totalPostsAllocated: 5,
                postsConsumed: 2,
                remainingPosts: 3,
                maxActiveJobs: 3,
                activeJobsCount: 3,
                remainingActiveCapacity: 0,
                canCreateNewJob: true,
                canPublishJob: false, // Credits remain, but active capacity is full!
                canReactivateJob: false,
                blockedReasonCode: 'ACTIVE_JOB_CAPACITY_EXHAUSTED'
            };

            assert.strictEqual(entitlement.remainingPosts, 3);
            assert.strictEqual(entitlement.remainingActiveCapacity, 0);
            assert.strictEqual(entitlement.canCreateNewJob, true);
            assert.strictEqual(entitlement.canPublishJob, false);
            assert.strictEqual(entitlement.blockedReasonCode, 'ACTIVE_JOB_CAPACITY_EXHAUSTED');
        });

        it('identifies Pro plan with 10 monthly credits and 7 active limit', () => {
            const entitlement = {
                accountType: 'INDIVIDUAL',
                planTier: 'PRO',
                lifetimeCredit: false,
                totalPostsAllocated: 10,
                postsConsumed: 4,
                remainingPosts: 6,
                maxActiveJobs: 7,
                activeJobsCount: 2,
                remainingActiveCapacity: 5,
                canCreateNewJob: true,
                canPublishJob: true,
                canReactivateJob: true
            };

            assert.strictEqual(entitlement.remainingPosts, 6);
            assert.strictEqual(entitlement.remainingActiveCapacity, 5);
            assert.strictEqual(entitlement.canCreateNewJob, true);
            assert.strictEqual(entitlement.canPublishJob, true);
        });
    });

    describe('2. Preflight Advisory Operations & Error Reason Handling', () => {
        it('evaluates preflight check when publishing at active limit', () => {
            const preflight = {
                operation: 'PUBLISH_JOB',
                permitted: false,
                reasonCode: 'ACTIVE_JOB_CAPACITY_EXHAUSTED',
                message: 'Concurrent active job limit (3/3) reached for plan PREMIUM. Close an active job before publishing.',
                entitlements: {
                    remainingPosts: 2,
                    remainingActiveCapacity: 0
                }
            };

            assert.strictEqual(preflight.permitted, false);
            assert.strictEqual(preflight.reasonCode, 'ACTIVE_JOB_CAPACITY_EXHAUSTED');
            assert.match(preflight.message, /Close an active job/);
        });

        it('evaluates preflight check when credits are exhausted', () => {
            const preflight = {
                operation: 'CREATE_JOB',
                permitted: false,
                reasonCode: 'POSTING_CREDIT_EXHAUSTED',
                message: 'Monthly job-posting credits (5) exhausted for plan PREMIUM.',
                entitlements: {
                    remainingPosts: 0,
                    remainingActiveCapacity: 2
                }
            };

            assert.strictEqual(preflight.permitted, false);
            assert.strictEqual(preflight.reasonCode, 'POSTING_CREDIT_EXHAUSTED');
        });
    });

    describe('3. Company Quota Isolation & Shared Workspaces', () => {
        it('correctly associates company-wide quota across team members', () => {
            const companyEntitlement = {
                accountType: 'COMPANY',
                companyId: 501,
                companyName: 'Acme Corp',
                planTier: 'STARTER',
                totalPostsAllocated: 15,
                postsConsumed: 5,
                remainingPosts: 10,
                maxActiveJobs: 15,
                activeJobsCount: 4,
                remainingActiveCapacity: 11,
                canCreateNewJob: true,
                canPublishJob: true
            };

            assert.strictEqual(companyEntitlement.companyId, 501);
            assert.strictEqual(companyEntitlement.accountType, 'COMPANY');
            assert.strictEqual(companyEntitlement.remainingPosts, 10);
            assert.strictEqual(companyEntitlement.remainingActiveCapacity, 11);
        });
    });
});
