import test from 'node:test';
import assert from 'node:assert/strict';
import { renderJobDetailHTML } from '../app/user/jobs/job-detail/job-detail.render.js';

test('Module 14 — Job Freshness & Completeness Frontend Integration Test Suite', async (t) => {

    await t.test('1. Freshness Status Reflection', async (t) => {
        await t.test('renders "Recently Confirmed" indicator when freshnessStatus is FRESH', () => {
            const job = {
                id: 101,
                title: 'Senior Software Engineer',
                company: 'Google',
                location: 'Mountain View, CA',
                createdAt: '2026-11-10T10:00:00',
                informationQuality: {
                    freshnessStatus: 'FRESH',
                    completenessStatus: 'COMPLETE',
                    freshnessAgeDays: 2,
                    completenessScore: 100
                }
            };
            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Recently Confirmed'), 'HTML should contain Recently Confirmed indicator');
            assert.ok(!html.includes('Information may need refresh'), 'HTML should not contain stale indicator');
        });

        await t.test('renders "Information may need refresh" indicator when freshnessStatus is STALE', () => {
            const job = {
                id: 102,
                title: 'Data Platform Engineer',
                company: 'Netflix',
                location: 'Los Gatos, CA',
                createdAt: '2026-08-01T10:00:00',
                informationQuality: {
                    freshnessStatus: 'STALE',
                    completenessStatus: 'PARTIALLY_COMPLETE',
                    freshnessAgeDays: 103,
                    completenessScore: 80
                }
            };
            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Information may need refresh'), 'HTML should contain stale indicator');
            assert.ok(!html.includes('Recently Confirmed'), 'HTML should not contain fresh indicator');
        });

        await t.test('omits freshness indicator gracefully when informationQuality is missing or unknown', () => {
            const job = {
                id: 103,
                title: 'Product Designer',
                company: 'Airbnb',
                location: 'San Francisco, CA',
                createdAt: '2026-11-01T10:00:00',
                informationQuality: {
                    freshnessStatus: 'UNKNOWN',
                    completenessStatus: 'COMPLETE'
                }
            };
            const html = renderJobDetailHTML(job);
            assert.ok(!html.includes('Recently Confirmed'), 'HTML should not claim fresh without evidence');
            assert.ok(!html.includes('Information may need refresh'), 'HTML should not claim stale when unknown');
        });
    });

    await t.test('2. Legacy Compatibility & Null Safety', async (t) => {
        await t.test('safely renders legacy job response without informationQuality structure', () => {
            const legacyJob = {
                id: 999,
                title: 'Legacy Job',
                company: 'Legacy Corp'
            };
            const html = renderJobDetailHTML(legacyJob);
            assert.ok(html.includes('Legacy Job'), 'Job title should render cleanly');
            assert.ok(!html.includes('undefined'), 'HTML should not contain undefined artifacts');
        });
    });
});

