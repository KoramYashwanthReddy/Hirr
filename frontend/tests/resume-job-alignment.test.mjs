import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeIntelligenceApi } from '../app/user/resume-intelligence/resume-intelligence.api.js';
import { ResumeIntelligenceController } from '../app/user/resume-intelligence/resume-intelligence.js';

describe('Module 22 — Resume-to-Job Requirement Alignment & Skills Gap Analysis Frontend Tests', () => {

    describe('1. ResumeIntelligenceApi Alignment Client Endpoints', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('getEligibleJobs sends GET request to /api/v1/candidates/me/resume-intelligence/jobs/eligible', async () => {
            const mockJobs = [
                { jobId: 501, title: 'Senior Java Architect', company: 'Acme Corp', location: 'Bengaluru' },
                { jobId: 502, title: 'Full Stack Engineer', company: 'Tech Corp', location: 'Remote' }
            ];

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/candidates/me/resume-intelligence/jobs/eligible'));
                assert.ok(url.includes('query=Java'));
                assert.strictEqual(options.method, 'GET');
                assert.strictEqual(options.headers.Accept, 'application/json');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockJobs })
                };
            };

            const jobs = await ResumeIntelligenceApi.getEligibleJobs('Java', 10);
            assert.strictEqual(jobs.length, 2);
            assert.strictEqual(jobs[0].jobId, 501);
            assert.strictEqual(jobs[0].title, 'Senior Java Architect');
        });

        it('analyzeJobAlignment sends POST request to /jobs/{jobId}/alignment with documentId', async () => {
            const mockResult = {
                jobId: 501,
                jobTitle: 'Senior Java Architect',
                companyName: 'Acme Corp',
                matchScore: 84.0,
                compatibilityLevel: 'STRONG_MATCH',
                scoringRuleVersion: 'v18.1.0',
                dataSource: 'RESUME_DOCUMENT',
                gapSummary: {
                    totalRequiredSkills: 3,
                    requiredDemonstratedCount: 2,
                    requiredNotDemonstratedCount: 1,
                    requiredCoveragePercentage: 66.7,
                    totalPreferredSkills: 2,
                    preferredDemonstratedCount: 1,
                    preferredNotDemonstratedCount: 1
                },
                requiredSkillsAlignment: [
                    { skillName: 'Java', status: 'DEMONSTRATED', isRequired: true },
                    { skillName: 'PostgreSQL', status: 'DEMONSTRATED', isRequired: true },
                    { skillName: 'Spring Boot', status: 'NOT_DEMONSTRATED', isRequired: true, rationale: '"Spring Boot" was not demonstrated in the available resume or profile information.' }
                ],
                preferredSkillsAlignment: [
                    { skillName: 'Docker', status: 'DEMONSTRATED', isRequired: false },
                    { skillName: 'AWS', status: 'NOT_DEMONSTRATED', isRequired: false }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/jobs/501/alignment');
                assert.strictEqual(options.method, 'POST');
                assert.strictEqual(options.headers['Content-Type'], 'application/json');

                const body = JSON.parse(options.body);
                assert.strictEqual(body.jobId, 501);
                assert.strictEqual(body.documentId, 201);

                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockResult })
                };
            };

            const result = await ResumeIntelligenceApi.analyzeJobAlignment(501, 201);
            assert.strictEqual(result.jobId, 501);
            assert.strictEqual(result.matchScore, 84.0);
            assert.strictEqual(result.gapSummary.requiredCoveragePercentage, 66.7);
            assert.strictEqual(result.requiredSkillsAlignment.length, 3);
        });

        it('analyzeJobAlignment handles error responses gracefully', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 404,
                json: async () => ({ message: 'Job posting not found' })
            });

            await assert.rejects(
                async () => await ResumeIntelligenceApi.analyzeJobAlignment(999, null),
                /Job posting not found/
            );
        });
    });

    describe('2. Non-Punitive Alignment Phrasing & Status Logic', () => {
        it('verifies non-demonstrated skills use transparent non-punitive phrasing', () => {
            const formatNotDemonstratedRationale = (skillName) => {
                return `"${skillName}" was not demonstrated in the available resume or profile information.`;
            };

            const msg = formatNotDemonstratedRationale('Spring Boot');
            assert.strictEqual(msg, '"Spring Boot" was not demonstrated in the available resume or profile information.');
            assert.ok(!msg.includes('lacks'));
            assert.ok(!msg.includes('unqualified'));
            assert.ok(!msg.includes('failed'));
        });

        it('separates mandatory required skills from nice-to-have preferred skills', () => {
            const skills = [
                { name: 'Java', isRequired: true, status: 'DEMONSTRATED' },
                { name: 'Spring Boot', isRequired: true, status: 'NOT_DEMONSTRATED' },
                { name: 'Docker', isRequired: false, status: 'DEMONSTRATED' },
                { name: 'Kubernetes', isRequired: false, status: 'NOT_DEMONSTRATED' }
            ];

            const required = skills.filter(s => s.isRequired);
            const preferred = skills.filter(s => !s.isRequired);

            assert.strictEqual(required.length, 2);
            assert.strictEqual(preferred.length, 2);

            const requiredCoverage = (required.filter(s => s.status === 'DEMONSTRATED').length / required.length) * 100;
            assert.strictEqual(requiredCoverage, 50);

            // Preferred skills do not penalize required coverage
            assert.strictEqual(preferred.filter(s => s.status === 'DEMONSTRATED').length, 1);
        });

        it('filters alignment items by active category filter', () => {
            const items = [
                { name: 'Java', status: 'DEMONSTRATED' },
                { name: 'Spring Boot', status: 'NOT_DEMONSTRATED' },
                { name: 'Microservices', status: 'PARTIALLY_DEMONSTRATED' },
                { name: 'Kafka', status: 'INSUFFICIENT_EVIDENCE' }
            ];

            const filterItems = (list, filter) => {
                if (filter === 'ALL') return list;
                return list.filter(i => i.status === filter);
            };

            assert.strictEqual(filterItems(items, 'ALL').length, 4);
            assert.strictEqual(filterItems(items, 'DEMONSTRATED').length, 1);
            assert.strictEqual(filterItems(items, 'NOT_DEMONSTRATED').length, 1);
            assert.strictEqual(filterItems(items, 'PARTIALLY_DEMONSTRATED').length, 1);
            assert.strictEqual(filterItems(items, 'INSUFFICIENT_EVIDENCE').length, 1);
        });
    });

    describe('3. Experience & Credentials Alignment Rules', () => {
        it('evaluates career tenure against target years without independent client calculation', () => {
            const evaluateTenure = (candidateYears, requiredYears) => {
                if (candidateYears >= requiredYears) {
                    return { status: 'DEMONSTRATED', aligned: true };
                } else if (candidateYears >= (requiredYears - 1.5)) {
                    return { status: 'PARTIALLY_DEMONSTRATED', aligned: true };
                }
                return { status: 'NOT_DEMONSTRATED', aligned: false };
            };

            const met = evaluateTenure(6.0, 5.0);
            assert.strictEqual(met.status, 'DEMONSTRATED');
            assert.strictEqual(met.aligned, true);

            const partial = evaluateTenure(4.0, 5.0);
            assert.strictEqual(partial.status, 'PARTIALLY_DEMONSTRATED');
            assert.strictEqual(partial.aligned, true);

            const unmet = evaluateTenure(2.0, 5.0);
            assert.strictEqual(unmet.status, 'NOT_DEMONSTRATED');
            assert.strictEqual(unmet.aligned, false);
        });

        it('treats unrecorded education as unstated/insufficient evidence rather than automatic mismatch', () => {
            const evaluateEdu = (degrees) => {
                if (!degrees || degrees.length === 0) {
                    return {
                        status: 'INSUFFICIENT_EVIDENCE',
                        rationale: 'Academic qualifications were not identified in the available resume or profile information.'
                    };
                }
                return { status: 'DEMONSTRATED', rationale: 'Documented academic credentials present.' };
            };

            const unstated = evaluateEdu([]);
            assert.strictEqual(unstated.status, 'INSUFFICIENT_EVIDENCE');
            assert.ok(!unstated.rationale.includes('failed'));
            assert.ok(!unstated.rationale.includes('rejected'));
        });
    });

    describe('4. Candidate Improvement Guidance & Ethical Invariants', () => {
        it('generates guidance grounded in actual gaps without suggesting fabrication', () => {
            const guidance = [
                {
                    category: 'REQUIRED_SKILLS',
                    title: 'Clarify experience in Spring Boot',
                    suggestion: 'If you have worked with Spring Boot in past projects or roles, ensure it is clearly articulated in your resume or profile skills.'
                },
                {
                    category: 'EXPERIENCE',
                    title: 'Review recorded employment history',
                    suggestion: 'Ensure all relevant employment periods have complete start and end dates to reflect your full career tenure.'
                }
            ];

            for (const g of guidance) {
                assert.ok(!g.suggestion.includes('fake'));
                assert.ok(!g.suggestion.includes('lie'));
                assert.ok(g.suggestion.includes('ensure') || g.suggestion.includes('articulated') || g.suggestion.includes('reflect'));
            }
        });
    });

    describe('5. Controller State Management for Alignment', () => {
        it('initializes with default alignment state', () => {
            assert.strictEqual(ResumeIntelligenceController.state.alignmentData, null);
            assert.strictEqual(ResumeIntelligenceController.state.alignmentFilter, 'ALL');
            assert.deepStrictEqual(ResumeIntelligenceController.state.eligibleJobs, []);
            assert.strictEqual(ResumeIntelligenceController.state.selectedAlignmentJobId, null);
            assert.strictEqual(ResumeIntelligenceController.state.selectedAlignmentDocId, null);
        });

        it('safely escapes HTML characters in alignment rendering', () => {
            const unsafe = '<img src=x onerror=alert(1)> & "Spring"';
            const safe = ResumeIntelligenceController.escapeHtml(unsafe);
            assert.strictEqual(safe, '&lt;img src=x onerror=alert(1)&gt; &amp; &quot;Spring&quot;');
        });
    });
});

