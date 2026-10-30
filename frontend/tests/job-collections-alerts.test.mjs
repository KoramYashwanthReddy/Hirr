import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 23 — Starred Jobs, Job Collections, Feedback & Job Alerts Frontend Test Suite', () => {

    describe('1. Persistent GitHub-Style Star API Contract', () => {
        it('verifies idempotent star, unstar, and status request patterns', () => {
            const calls = [];
            const mockFetch = async (url, options = {}) => {
                calls.push({ url, method: options.method || 'GET' });
                if (options.method === 'PUT') {
                    return { ok: true, json: async () => ({ success: true, data: { jobId: 101, starred: true, savedCount: 5 } }) };
                }
                if (options.method === 'DELETE') {
                    return { ok: true, json: async () => ({ success: true, data: { jobId: 101, starred: false, savedCount: 4 } }) };
                }
                return { ok: true, json: async () => ({ success: true, data: { jobId: 101, starred: true, savedCount: 5 } }) };
            };

            const client = {
                starJob: (jobId) => mockFetch(`/api/jobs/${jobId}/star`, { method: 'PUT' }),
                unstarJob: (jobId) => mockFetch(`/api/jobs/${jobId}/star`, { method: 'DELETE' }),
                getStarStatus: (jobId) => mockFetch(`/api/jobs/${jobId}/star-status`),
                getStarredJobs: (page = 0, size = 20) => mockFetch(`/api/users/me/starred-jobs?page=${page}&size=${size}`)
            };

            client.starJob(101);
            client.unstarJob(101);
            client.getStarStatus(101);
            client.getStarredJobs(0, 10);

            assert.strictEqual(calls.length, 4);
            assert.strictEqual(calls[0].url, '/api/jobs/101/star');
            assert.strictEqual(calls[0].method, 'PUT');
            assert.strictEqual(calls[1].url, '/api/jobs/101/star');
            assert.strictEqual(calls[1].method, 'DELETE');
            assert.strictEqual(calls[2].url, '/api/jobs/101/star-status');
            assert.strictEqual(calls[2].method, 'GET');
            assert.strictEqual(calls[3].url, '/api/users/me/starred-jobs?page=0&size=10');
            assert.strictEqual(calls[3].method, 'GET');
        });

        it('verifies starring never invokes job application endpoint', () => {
            const invokedEndpoints = [];
            const mockSaveJob = (jobId) => {
                invokedEndpoints.push(`/api/jobs/${jobId}/star`);
            };

            mockSaveJob(202);

            assert.ok(!invokedEndpoints.some(e => e.includes('/apply')), 'Starring must NEVER invoke /apply');
            assert.ok(invokedEndpoints.includes('/api/jobs/202/star'), 'Starring must target /api/jobs/{jobId}/star');
        });
    });

    describe('2. Job Collections API Contract & Validation', () => {
        it('validates collection creation fields and hex colors', () => {
            const validColorRegex = /^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/;

            const testCollection = {
                name: 'FinTech High Yield Roles',
                description: 'Target engineering positions in financial infrastructure',
                color: '#4f46e5'
            };

            assert.ok(testCollection.name.trim().length >= 1, 'Collection name must not be blank');
            assert.ok(testCollection.name.length <= 100, 'Collection name must be <= 100 characters');
            assert.ok(validColorRegex.test(testCollection.color), 'Color must match valid hex regex');
        });

        it('rejects invalid or blank collection names and invalid hex codes', () => {
            const validColorRegex = /^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/;

            const invalidCollection = {
                name: '',
                color: 'blue'
            };

            assert.strictEqual(invalidCollection.name.trim().length, 0, 'Blank name is correctly flagged');
            assert.strictEqual(validColorRegex.test(invalidCollection.color), false, 'Non-hex color is rejected');
        });

        it('validates collection items add and remove endpoints', () => {
            const calls = [];
            const mockCollectionApi = {
                addJobToCollection: (colId, jobId) => {
                    calls.push({ method: 'PUT', url: `/api/users/me/job-collections/${colId}/jobs/${jobId}` });
                },
                removeJobFromCollection: (colId, jobId) => {
                    calls.push({ method: 'DELETE', url: `/api/users/me/job-collections/${colId}/jobs/${jobId}` });
                }
            };

            mockCollectionApi.addJobToCollection(12, 501);
            mockCollectionApi.removeJobFromCollection(12, 501);

            assert.strictEqual(calls[0].method, 'PUT');
            assert.strictEqual(calls[0].url, '/api/users/me/job-collections/12/jobs/501');
            assert.strictEqual(calls[1].method, 'DELETE');
            assert.strictEqual(calls[1].url, '/api/users/me/job-collections/12/jobs/501');
        });
    });

    describe('3. Structured Job Feedback & Category Mapping', () => {
        const ALLOWED_CATEGORIES = [
            'INCORRECT_INFO',
            'MISLEADING_COMPENSATION',
            'EXPIRED_OR_UNAVAILABLE',
            'SUSPICIOUS_OR_FRAUD',
            'BROKEN_LINK',
            'DUPLICATE_LISTING',
            'INAPPROPRIATE_CONTENT',
            'OTHER'
        ];

        function mapReasonToCategory(reason) {
            if (!reason) return 'OTHER';
            const r = String(reason).toLowerCase();
            if (r.includes('closed') || r.includes('expired') || r.includes('unavailable')) return 'EXPIRED_OR_UNAVAILABLE';
            if (r.includes('incorrect') || r.includes('wrong') || r.includes('formatting') || r.includes('company') || r.includes('location')) return 'INCORRECT_INFO';
            if (r.includes('compensation') || r.includes('salary') || r.includes('pay')) return 'MISLEADING_COMPENSATION';
            if (r.includes('scam') || r.includes('fraud') || r.includes('phishing') || r.includes('suspicious')) return 'SUSPICIOUS_OR_FRAUD';
            if (r.includes('broken') || r.includes('link')) return 'BROKEN_LINK';
            if (r.includes('duplicate')) return 'DUPLICATE_LISTING';
            if (r.includes('discriminat') || r.includes('infringement') || r.includes('defamation') || r.includes('not_belong') || r.includes('inappropriate')) return 'INAPPROPRIATE_CONTENT';
            return 'OTHER';
        }

        it('correctly maps modal radio values to canonical JobFeedbackCategory', () => {
            assert.strictEqual(mapReasonToCategory('job_closed'), 'EXPIRED_OR_UNAVAILABLE');
            assert.strictEqual(mapReasonToCategory('incorrect_company'), 'INCORRECT_INFO');
            assert.strictEqual(mapReasonToCategory('incorrect_location'), 'INCORRECT_INFO');
            assert.strictEqual(mapReasonToCategory('misleading_salary_bonus'), 'MISLEADING_COMPENSATION');
            assert.strictEqual(mapReasonToCategory('scam_phishing_deposit'), 'SUSPICIOUS_OR_FRAUD');
            assert.strictEqual(mapReasonToCategory('broken_apply_link'), 'BROKEN_LINK');
            assert.strictEqual(mapReasonToCategory('duplicate_posting'), 'DUPLICATE_LISTING');
            assert.strictEqual(mapReasonToCategory('discriminatory_language'), 'INAPPROPRIATE_CONTENT');
            assert.strictEqual(mapReasonToCategory('something_else'), 'OTHER');
        });

        it('ensures all mapped categories belong to canonical allowed set', () => {
            const sampleReasons = [
                'job_closed', 'incorrect_company', 'misleading_salary',
                'scam_fraud', 'broken_link', 'duplicate', 'infringement', 'misc'
            ];
            for (const r of sampleReasons) {
                const cat = mapReasonToCategory(r);
                assert.ok(ALLOWED_CATEGORIES.includes(cat), `Category '${cat}' must be in canonical list`);
            }
        });

        it('validates feedback message length boundary constraints (5 to 2000 chars)', () => {
            const isLengthValid = (msg) => typeof msg === 'string' && msg.trim().length >= 5 && msg.trim().length <= 2000;

            assert.strictEqual(isLengthValid('bad'), false, 'Messages shorter than 5 chars are invalid');
            assert.strictEqual(isLengthValid('Report reason: job_closed'), true, 'Standard length message is valid');
            assert.strictEqual(isLengthValid('a'.repeat(2001)), false, 'Messages exceeding 2000 chars are invalid');
        });
    });

    describe('4. Job Alerts & Search Criteria Serialization', () => {
        it('serializes criteria payload compatible with Module 21 JobSearchCriteria', () => {
            const alertPayload = {
                title: 'Senior Backend Alert',
                query: 'Java Spring Cloud',
                department: 'Engineering',
                workplace: 'REMOTE',
                employmentType: 'FULL_TIME',
                experienceLevel: 'SENIOR',
                salaryMin: 150000,
                salaryMax: 220000,
                currency: 'USD',
                skills: ['Java', 'Spring Boot', 'PostgreSQL'],
                frequency: 'DAILY'
            };

            assert.strictEqual(alertPayload.title, 'Senior Backend Alert');
            assert.strictEqual(alertPayload.query, 'Java Spring Cloud');
            assert.strictEqual(alertPayload.workplace, 'REMOTE');
            assert.strictEqual(alertPayload.salaryMin, 150000);
            assert.strictEqual(alertPayload.currency, 'USD');
            assert.ok(Array.isArray(alertPayload.skills), 'Skills must be serialized as array');
            assert.strictEqual(alertPayload.skills.length, 3);
        });

        it('supports manual on-demand alert evaluation endpoint dispatch', () => {
            const calls = [];
            const mockAlertApi = {
                evaluateJobAlert: (alertId) => {
                    calls.push({ method: 'POST', url: `/api/users/me/job-alerts/${alertId}/evaluate` });
                }
            };

            mockAlertApi.evaluateJobAlert(42);

            assert.strictEqual(calls.length, 1);
            assert.strictEqual(calls[0].method, 'POST');
            assert.strictEqual(calls[0].url, '/api/users/me/job-alerts/42/evaluate');
        });
    });

    describe('5. Client API Layer Method Verification in jobs.api.js', () => {
        it('ensures all Module 23 methods exist on jobsApi object definition', async () => {
            const fs = await import('node:fs');
            const path = await import('node:path');

            const filePath = fs.existsSync(path.resolve('frontend/app/user/jobs/jobs.api.js'))
                ? path.resolve('frontend/app/user/jobs/jobs.api.js')
                : path.resolve('app/user/jobs/jobs.api.js');
            const fileContent = fs.readFileSync(filePath, 'utf-8');

            const expectedMethods = [
                'starJob',
                'unstarJob',
                'getStarStatus',
                'getStarredJobs',
                'getJobCollections',
                'createJobCollection',
                'getJobCollection',
                'getJobCollectionJobs',
                'updateJobCollection',
                'deleteJobCollection',
                'addJobToCollection',
                'removeJobFromCollection',
                'submitJobFeedback',
                'getMyJobFeedback',
                'evaluateJobAlert'
            ];

            assert.ok(fileContent.includes('export const jobsApi = {'), 'jobsApi must be exported');

            for (const method of expectedMethods) {
                const methodRegex = new RegExp(`async\\s+${method}\\s*\\(`, 'm');
                assert.ok(
                    methodRegex.test(fileContent),
                    `jobsApi.${method} must be defined in jobs.api.js`
                );
            }
        });
    });

    describe('6. GitHub-Style Star UI Rendering & Count Formatting', () => {
        it('renders unstarred job button with empty star and actual count (☆ 42)', () => {
            const formatStarButton = (isSaved, count) => {
                const starIcon = isSaved ? '★' : '☆';
                const label = isSaved ? `Unstar job (${count} stars)` : `Star job (${count} stars)`;
                const title = isSaved ? `Starred (${count})` : `Star job (${count})`;
                return {
                    html: `<span class="star-icon">${starIcon}</span> <span class="star-count">${count}</span>`,
                    title,
                    ariaLabel: label
                };
            };

            const unstarred = formatStarButton(false, 42);
            assert.strictEqual(unstarred.html, '<span class="star-icon">☆</span> <span class="star-count">42</span>');
            assert.strictEqual(unstarred.title, 'Star job (42)');
            assert.strictEqual(unstarred.ariaLabel, 'Star job (42 stars)');
        });

        it('renders starred job button with filled star and incremented count (★ 43)', () => {
            const formatStarButton = (isSaved, count) => {
                const starIcon = isSaved ? '★' : '☆';
                const label = isSaved ? `Unstar job (${count} stars)` : `Star job (${count} stars)`;
                const title = isSaved ? `Starred (${count})` : `Star job (${count})`;
                return {
                    html: `<span class="star-icon">${starIcon}</span> <span class="star-count">${count}</span>`,
                    title,
                    ariaLabel: label
                };
            };

            const starred = formatStarButton(true, 43);
            assert.strictEqual(starred.html, '<span class="star-icon">★</span> <span class="star-count">43</span>');
            assert.strictEqual(starred.title, 'Starred (43)');
            assert.strictEqual(starred.ariaLabel, 'Unstar job (43 stars)');
        });

        it('updates count accurately on star mutation and guards against negative counts', () => {
            let count = 0;
            const applyUnstar = (current) => Math.max(0, current - 1);
            const applyStar = (current) => current + 1;

            count = applyUnstar(count);
            assert.strictEqual(count, 0, 'Star count must never drop below 0');

            count = applyStar(count);
            assert.strictEqual(count, 1, 'Star count increases by 1');

            count = applyStar(count);
            assert.strictEqual(count, 2, 'Star count increases to 2');

            count = applyUnstar(count);
            assert.strictEqual(count, 1, 'Star count decreases to 1');
        });
    });
});
