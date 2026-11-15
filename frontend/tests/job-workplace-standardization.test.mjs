import test from 'node:test';
import assert from 'node:assert/strict';
import { renderJobDetailHTML } from '../app/user/jobs/job-detail/job-detail.render.js';

test('Module 17 — Workplace Arrangement & Conditions Frontend Test Suite', async (t) => {

    await t.test('1. Work Mode & Employment Type Rendering', async (t2) => {
        await t2.test('renders canonical Remote and Contract labels accurately', () => {
            const job = {
                id: '1701',
                title: 'Senior Site Reliability Engineer',
                company: 'Distributed Systems Corp',
                location: 'Remote',
                workplaceArrangement: {
                    employmentType: 'CONTRACT',
                    employmentTypeDisplay: 'Contract',
                    workMode: 'REMOTE',
                    workModeDisplay: 'Remote',
                    location: {
                        formattedDisplay: 'Remote / India',
                        remoteEligibility: 'India Only'
                    }
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Remote'), 'Should render canonical Remote work mode');
            assert.ok(html.includes('Contract'), 'Should render canonical Contract employment type');
        });

        await t2.test('renders canonical Hybrid and Full-time labels accurately', () => {
            const job = {
                id: '1702',
                title: 'Platform Architect',
                company: 'Tech Solutions',
                location: 'Austin, TX',
                workplaceArrangement: {
                    employmentType: 'FULL_TIME',
                    employmentTypeDisplay: 'Full-time',
                    workMode: 'HYBRID',
                    workModeDisplay: 'Hybrid'
                }
            };

            const html = renderJobDetailHTML(job);
            assert.ok(html.includes('Hybrid'), 'Should render canonical Hybrid work mode');
            assert.ok(html.includes('Full-time'), 'Should render canonical Full-time employment type');
        });
    });

    await t.test('2. Fallback to Legacy Workplace Attributes', async (t2) => {
        await t2.test('safely falls back to legacy workplaceType and employmentType if DTO is omitted', () => {
            const legacyJob = {
                id: '1703',
                title: 'Data Analyst',
                company: 'Legacy Analytics',
                location: 'San Francisco, CA',
                workplaceType: 'On-site',
                employmentType: 'Part-time'
            };

            const html = renderJobDetailHTML(legacyJob);
            assert.ok(html.includes('On-site'), 'Should fall back to On-site');
            assert.ok(html.includes('Part-time'), 'Should fall back to Part-time');
        });
    });
});

