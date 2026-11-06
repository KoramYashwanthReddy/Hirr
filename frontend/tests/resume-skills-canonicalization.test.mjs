import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';
import { SkillTaxonomyApi } from '../app/admin/skill-taxonomy/skill-taxonomy.api.js';

describe('Module 10 — Enterprise Skill Taxonomy, Canonicalization & Matching Frontend Test Suite', () => {

    describe('1. Candidate Resume Skills API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeSkills sends GET request and retrieves canonical skill extraction profile', async () => {
            const mockSkillsProfile = {
                id: 1,
                resumeVersionId: 10,
                documentId: 101,
                candidateId: 5,
                canonicalSkillsCount: 3,
                ambiguousSkillsCount: 1,
                unrecognizedSkillsCount: 1,
                status: 'COMPLETED',
                canonicalSkills: [
                    {
                        canonicalSkillId: 1,
                        canonicalName: 'Java',
                        searchKey: 'java',
                        categoryName: 'Backend Development',
                        rawExtractedTerm: 'Java 21',
                        matchedAlias: 'java',
                        matchMethod: 'NORMALIZED_RULE',
                        confidenceScore: 0.95,
                        sourceSection: 'SKILLS'
                    },
                    {
                        canonicalSkillId: 2,
                        canonicalName: 'PostgreSQL',
                        searchKey: 'postgresql',
                        categoryName: 'Databases',
                        rawExtractedTerm: 'Postgres',
                        matchedAlias: 'postgres',
                        matchMethod: 'EXACT_ALIAS',
                        confidenceScore: 0.98,
                        sourceSection: 'PROJECTS'
                    },
                    {
                        canonicalSkillId: 3,
                        canonicalName: 'Kubernetes',
                        searchKey: 'kubernetes',
                        categoryName: 'Cloud & DevOps',
                        rawExtractedTerm: 'k8s',
                        matchedAlias: 'k8s',
                        matchMethod: 'EXACT_ALIAS',
                        confidenceScore: 1.0,
                        sourceSection: 'SKILLS'
                    }
                ],
                ambiguousSkills: [
                    {
                        rawExtractedTerm: 'ES',
                        candidateSkills: ['Elasticsearch', 'ECMAScript'],
                        sourceSection: 'SKILLS',
                        requiresDisambiguation: true
                    }
                ],
                unrecognizedTerms: [
                    {
                        rawTerm: 'CustomEnterpriseFramework9000',
                        sourceSection: 'PROJECTS',
                        reviewStatus: 'PENDING'
                    }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/skills');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockSkillsProfile
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeSkills(101);

            assert.strictEqual(result.canonicalSkillsCount, 3);
            assert.strictEqual(result.ambiguousSkillsCount, 1);
            assert.strictEqual(result.unrecognizedSkillsCount, 1);
            assert.strictEqual(result.canonicalSkills[0].canonicalName, 'Java');
            assert.strictEqual(result.canonicalSkills[1].matchedAlias, 'postgres');
            assert.strictEqual(result.ambiguousSkills[0].rawExtractedTerm, 'ES');
            assert.strictEqual(result.unrecognizedTerms[0].rawTerm, 'CustomEnterpriseFramework9000');

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionSkills sends GET request for specific version number', async () => {
            const mockVersionSkills = {
                id: 2,
                resumeVersionId: 20,
                documentId: 101,
                canonicalSkillsCount: 1,
                ambiguousSkillsCount: 0,
                unrecognizedSkillsCount: 0,
                status: 'COMPLETED',
                canonicalSkills: [
                    {
                        canonicalSkillId: 5,
                        canonicalName: 'Python',
                        searchKey: 'python',
                        categoryName: 'Backend Development',
                        rawExtractedTerm: 'Python 3',
                        matchMethod: 'NORMALIZED_RULE',
                        confidenceScore: 0.95
                    }
                ],
                ambiguousSkills: [],
                unrecognizedTerms: []
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/2/skills');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockVersionSkills
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionSkills(101, 2);

            assert.strictEqual(result.canonicalSkillsCount, 1);
            assert.strictEqual(result.canonicalSkills[0].canonicalName, 'Python');

            globalThis.fetch = originalFetch;
        });

        it('canonicalizeResumeSkills sends POST request to trigger canonicalization engine', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/canonicalize-skills');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: {
                            id: 1,
                            status: 'COMPLETED',
                            canonicalSkillsCount: 5
                        }
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.canonicalizeResumeSkills(101);

            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.canonicalSkillsCount, 5);

            globalThis.fetch = originalFetch;
        });
    });

    describe('2. Admin Skill Taxonomy API Client (SkillTaxonomyApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getSkills sends GET request with search and filter parameters', async () => {
            const mockPage = {
                content: [
                    { id: 1, name: 'Java', searchKey: 'java', categoryName: 'Languages', isActive: true, deprecated: false, aliases: [] }
                ],
                totalElements: 1,
                totalPages: 1,
                number: 0
            };

            globalThis.fetch = async (url, options) => {
                assert(url.includes('/api/super-admin/taxonomy/skills'));
                assert(url.includes('q=java'));
                assert(url.includes('activeOnly=true'));
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockPage
                    })
                };
            };

            const api = new SkillTaxonomyApi('http://localhost:8080');
            const result = await api.getSkills({ query: 'java', activeOnly: true, page: 0, size: 20 });

            assert.strictEqual(result.totalElements, 1);
            assert.strictEqual(result.content[0].name, 'Java');

            globalThis.fetch = originalFetch;
        });

        it('createSkill sends POST request with payload', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/super-admin/taxonomy/skills');
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.name, 'Rust');
                assert.strictEqual(body.categoryId, 3);
                return {
                    ok: true,
                    status: 201,
                    json: async () => ({
                        success: true,
                        data: { id: 10, name: 'Rust', searchKey: 'rust', isActive: true, deprecated: false }
                    })
                };
            };

            const api = new SkillTaxonomyApi('http://localhost:8080');
            const result = await api.createSkill({ name: 'Rust', categoryId: 3, description: 'Systems language' });

            assert.strictEqual(result.id, 10);
            assert.strictEqual(result.name, 'Rust');

            globalThis.fetch = originalFetch;
        });

        it('deprecateSkill sends PATCH request with successor skill id', async () => {
            globalThis.fetch = async (url, options) => {
                assert(url.includes('/api/super-admin/taxonomy/skills/5/deprecate'));
                assert(url.includes('deprecated=true'));
                assert(url.includes('replacementSkillId=12'));
                assert.strictEqual(options.method, 'PATCH');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: { id: 5, name: 'Flash', deprecated: true, parentSkillId: 12 }
                    })
                };
            };

            const api = new SkillTaxonomyApi('http://localhost:8080');
            const result = await api.deprecateSkill(5, true, 12);

            assert.strictEqual(result.deprecated, true);
            assert.strictEqual(result.parentSkillId, 12);

            globalThis.fetch = originalFetch;
        });

        it('addAlias and removeAlias manage skill synonyms deterministically', async () => {
            let addCalled = false;
            let removeCalled = false;

            globalThis.fetch = async (url, options) => {
                if (options.method === 'POST') {
                    assert(url.includes('/api/super-admin/taxonomy/skills/1/aliases?alias=k8s'));
                    addCalled = true;
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: { id: 1, name: 'Kubernetes', aliases: [{ id: 101, alias: 'k8s' }] }
                        })
                    };
                }
                if (options.method === 'DELETE') {
                    assert(url.includes('/api/super-admin/taxonomy/skills/1/aliases/101'));
                    removeCalled = true;
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: { id: 1, name: 'Kubernetes', aliases: [] }
                        })
                    };
                }
                throw new Error('Unexpected call: ' + url);
            };

            const api = new SkillTaxonomyApi('http://localhost:8080');
            const added = await api.addAlias(1, 'k8s');
            assert.strictEqual(addCalled, true);
            assert.strictEqual(added.aliases[0].alias, 'k8s');

            const removed = await api.removeAlias(1, 101);
            assert.strictEqual(removeCalled, true);
            assert.strictEqual(removed.aliases.length, 0);

            globalThis.fetch = originalFetch;
        });

        it('getReviewItems, resolveReviewItem, and rejectReviewItem handle triage workflow', async () => {
            let resolveCalled = false;
            let rejectCalled = false;

            globalThis.fetch = async (url, options) => {
                if (url.includes('/api/super-admin/taxonomy/review-items/55/resolve')) {
                    resolveCalled = true;
                    const body = JSON.parse(options.body);
                    assert.strictEqual(body.action, 'MAP_AS_ALIAS');
                    assert.strictEqual(body.targetSkillId, 1);
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: { id: 55, rawTerm: 'k8s', status: 'MAPPED_AS_ALIAS' }
                        })
                    };
                }
                if (url.includes('/api/super-admin/taxonomy/review-items/56/reject')) {
                    rejectCalled = true;
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: { id: 56, rawTerm: 'irrelevant-word', status: 'REJECTED' }
                        })
                    };
                }
                if (url.includes('/api/super-admin/taxonomy/review-items')) {
                    return {
                        ok: true,
                        status: 200,
                        json: async () => ({
                            success: true,
                            data: {
                                content: [{ id: 55, rawTerm: 'k8s', reviewType: 'AMBIGUOUS', status: 'PENDING' }],
                                totalElements: 1
                            }
                        })
                    };
                }
                throw new Error('Unexpected: ' + url);
            };

            const api = new SkillTaxonomyApi('http://localhost:8080');
            const items = await api.getReviewItems();
            assert.strictEqual(items.totalElements, 1);

            const resolved = await api.resolveReviewItem(55, { action: 'MAP_AS_ALIAS', targetSkillId: 1 });
            assert.strictEqual(resolveCalled, true);
            assert.strictEqual(resolved.status, 'MAPPED_AS_ALIAS');

            const rejected = await api.rejectReviewItem(56, { notes: 'Noise word' });
            assert.strictEqual(rejectCalled, true);
            assert.strictEqual(rejected.status, 'REJECTED');

            globalThis.fetch = originalFetch;
        });
    });

    describe('3. Candidate Resume Upload Controller — Skills Rendering & Security', () => {
        let controller;
        let mockDOMElements;

        beforeEach(() => {
            mockDOMElements = {};
            const elementIds = [
                'ru-upload-input', 'ru-upload-zone', 'ru-file-details', 'ru-filename',
                'ru-filesize', 'ru-sha256', 'ru-upload-btn', 'ru-progress-container',
                'ru-progress-bar', 'ru-progress-text', 'ru-alert-box', 'ru-recent-uploads-list',
                'ru-empty-history', 'ru-refresh-history-btn', 'ru-security-status-badge',
                'ru-tab-skills', 'ru-skills-box', 'ru-canonicalize-skills-btn',
                'ru-kpi-skills-count'
            ];

            for (const id of elementIds) {
                mockDOMElements[id] = {
                    id,
                    innerHTML: '',
                    textContent: '',
                    value: '',
                    style: {},
                    classList: {
                        classes: new Set(),
                        add(c) { this.classes.add(c); },
                        remove(c) { this.classes.delete(c); },
                        contains(c) { return this.classes.has(c); }
                    },
                    addEventListener: () => {},
                    setAttribute: () => {},
                    getAttribute: () => null,
                    querySelectorAll: () => []
                };
            }

            globalThis.document = {
                getElementById: (id) => mockDOMElements[id] || null,
                querySelectorAll: () => [],
                addEventListener: () => {}
            };

            controller = new ResumeUploadController(new ResumeUploadApi());
        });

        it('renderExtractedSkills renders canonical skills, match methods, ambiguous warnings, and unrecognized terms', () => {
            const mockSkillsData = {
                canonicalSkillsCount: 2,
                ambiguousSkillsCount: 1,
                unrecognizedSkillsCount: 1,
                canonicalSkills: [
                    {
                        canonicalSkillId: 10,
                        canonicalName: 'Java',
                        categoryName: 'Backend Development',
                        rawExtractedTerm: 'Java 21',
                        matchedAlias: 'java',
                        matchMethod: 'NORMALIZED_RULE',
                        confidenceScore: 0.95,
                        sourceSection: 'SKILLS'
                    },
                    {
                        canonicalSkillId: 20,
                        canonicalName: 'Kubernetes',
                        categoryName: 'Cloud & Infrastructure',
                        rawExtractedTerm: 'k8s',
                        matchedAlias: 'k8s',
                        matchMethod: 'EXACT_ALIAS',
                        confidenceScore: 1.0,
                        sourceSection: 'PROJECTS'
                    }
                ],
                ambiguousSkills: [
                    {
                        rawExtractedTerm: 'ES',
                        candidateSkills: ['Elasticsearch', 'ECMAScript'],
                        sourceSection: 'SKILLS'
                    }
                ],
                unrecognizedTerms: [
                    {
                        rawTerm: 'NovelProprietaryTech',
                        sourceSection: 'WORK_EXPERIENCE'
                    }
                ]
            };

            controller.renderExtractedSkills(mockSkillsData);

            const html = mockDOMElements['ru-skills-box'].innerHTML;

            // Assert Canonical Skills rendered
            assert(html.includes('Java'), 'Must render canonical name Java');
            assert(html.includes('Kubernetes'), 'Must render canonical name Kubernetes');
            assert(html.includes('Backend Development'), 'Must render category name');
            assert(html.includes('Cloud &amp; Infrastructure'), 'Must render escaped category name');
            assert(html.includes('Rule: Java 21'), 'Must render normalized rule label');
            assert(html.includes('Alias: k8s'), 'Must render exact alias match label');
            assert(html.includes('95%'), 'Must render confidence percentage');
            assert(html.includes('100%'), 'Must render confidence percentage');

            // Assert Ambiguous Terms rendered
            assert(html.includes('Ambiguous Term: "ES"'), 'Must render ambiguous term warning');
            assert(html.includes('Elasticsearch'), 'Must render candidate candidate suggestion 1');
            assert(html.includes('ECMAScript'), 'Must render candidate candidate suggestion 2');

            // Assert Unrecognized Terms rendered
            assert(html.includes('NovelProprietaryTech'), 'Must render unrecognized term');
            assert(html.includes('Queued for admin taxonomy review'), 'Must show admin review queue note');

            // Assert KPI count updated
            assert.strictEqual(mockDOMElements['ru-kpi-skills-count'].textContent, '2');
        });

        it('renderExtractedSkills escapes malicious inputs to prevent XSS injection', () => {
            const maliciousData = {
                canonicalSkillsCount: 1,
                ambiguousSkillsCount: 1,
                unrecognizedSkillsCount: 1,
                canonicalSkills: [
                    {
                        canonicalSkillId: 99,
                        canonicalName: '<script>alert("pwned")</script>',
                        categoryName: '<img src=x onerror=alert(1)>',
                        rawExtractedTerm: '"><svg onload=alert(2)>',
                        matchedAlias: '<b>bold</b>',
                        matchMethod: 'EXACT_ALIAS',
                        confidenceScore: 0.99
                    }
                ],
                ambiguousSkills: [
                    {
                        rawExtractedTerm: '<iframe src="evil.com"></iframe>',
                        candidateSkills: ['<script>evil()</script>']
                    }
                ],
                unrecognizedTerms: [
                    {
                        rawTerm: '"><script>stealCookie()</script>'
                    }
                ]
            };

            controller.renderExtractedSkills(maliciousData);

            const html = mockDOMElements['ru-skills-box'].innerHTML;

            // Verify raw script tags are completely escaped
            assert(!html.includes('<script>alert("pwned")</script>'));
            assert(html.includes('&lt;script&gt;alert(&quot;pwned&quot;)&lt;/script&gt;'));

            assert(!html.includes('<img src=x onerror=alert(1)>'));
            assert(html.includes('&lt;img src=x onerror=alert(1)&gt;'));

            assert(!html.includes('<iframe src="evil.com"></iframe>'));
            assert(html.includes('&lt;iframe src=&quot;evil.com&quot;&gt;&lt;/iframe&gt;'));

            assert(!html.includes('"><script>stealCookie()</script>'));
            assert(html.includes('&quot;&gt;&lt;script&gt;stealCookie()&lt;/script&gt;'));
        });

        it('renderExtractedSkills gracefully renders empty state when no skills found', () => {
            const emptyData = {
                canonicalSkillsCount: 0,
                ambiguousSkillsCount: 0,
                unrecognizedSkillsCount: 0,
                canonicalSkills: [],
                ambiguousSkills: [],
                unrecognizedTerms: []
            };

            controller.renderExtractedSkills(emptyData);

            const html = mockDOMElements['ru-skills-box'].innerHTML;
            assert(html.includes('No skills were detected or canonicalized in this resume version yet.'));
            assert.strictEqual(mockDOMElements['ru-kpi-skills-count'].textContent, '0');
        });
    });
});

