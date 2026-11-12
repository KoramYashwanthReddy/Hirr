import test from 'node:test';
import assert from 'node:assert/strict';
import { renderJobDetailHTML } from '../app/user/jobs/job-detail/job-detail.render.js';

test('Module 15 — Trust Consistency Frontend Integration Test Suite', async (t) => {

    await t.test('1. Trust Consistency & Discrepancy Reflection', async (t2) => {
        await t2.test('renders verification discrepancy indicator when trust signals are conflicting', () => {
            const conflictingJob = {
                id: '1501',
                title: 'Senior Systems Architect',
                company: 'Contradictory Tech',
                location: 'Austin, TX',
                trustAssessment: {
                    consistencyStatus: 'CONFLICTING',
                    overallAssessment: 'CONFLICTING_EVIDENCE',
                    reasonCodes: ['COMPANY_STATUS_MISMATCH']
                }
            };

            const html = renderJobDetailHTML(conflictingJob);
            assert.ok(html.includes('⚠️ Verification Discrepancy'), 'Should display verification discrepancy indicator');
            assert.ok(html.includes('Conflicting verification signals detected'), 'Should include title tooltip');
        });

        await t2.test('does not render discrepancy badge when trust assessment is CONSISTENT', () => {
            const consistentJob = {
                id: '1502',
                title: 'Staff Security Engineer',
                company: 'Verified Tech',
                location: 'Austin, TX',
                trustAssessment: {
                    consistencyStatus: 'CONSISTENT',
                    overallAssessment: 'CONSISTENT_EVIDENCE'
                }
            };

            const html = renderJobDetailHTML(consistentJob);
            assert.ok(!html.includes('⚠️ Verification Discrepancy'), 'Should not display discrepancy indicator for consistent job');
        });

        await t2.test('safely handles missing or null trustAssessment without throwing', () => {
            const legacyJob = {
                id: '1503',
                title: 'Data Analyst',
                company: 'Legacy Corp',
                location: 'Remote'
            };

            assert.doesNotThrow(() => {
                const html = renderJobDetailHTML(legacyJob);
                assert.ok(!html.includes('⚠️ Verification Discrepancy'));
            });
        });
    });
});

