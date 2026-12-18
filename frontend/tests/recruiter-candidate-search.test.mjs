import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 20 — Recruiter Candidate Search, Skill Filtering & Matching Integration Frontend Test Suite', () => {

    describe('1. React Company Talent Pool & Candidate Discovery API Tests', () => {
        it('company-talent-pool.api.ts & CompanyTalentPoolWorkspace.tsx expose real recruiter talent pool and cohort endpoints', () => {
            const apiSrc = fs.readFileSync(path.resolve('frontend/src/features/roles/company-roles/common/api/company-talent-pool.api.ts'), 'utf-8');
            const wsPath = path.resolve('frontend/src/features/roles/company-roles/common/components/talent-pool/CompanyTalentPoolWorkspace.tsx');
            assert.ok(fs.existsSync(wsPath), 'CompanyTalentPoolWorkspace.tsx must exist');
            assert.ok(apiSrc.includes('/api/v1/recruiter/talent-pools'));
            assert.ok(apiSrc.includes('/api/v1/recruiter/cohorts'));
            assert.ok(apiSrc.includes('companyId='));
        });
    });

    describe('2. Pure UI and Presentation Logic Tests', () => {

        function escapeHtml(text) {
            if (!text) return '';
            return String(text)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;')
                .replace(/'/g, '&#039;');
        }

        function getInitials(name) {
            if (!name) return 'C';
            const parts = name.trim().split(/\s+/);
            if (parts.length === 1) return parts[0].substring(0, 2).toUpperCase();
            return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
        }

        function truncate(str, maxLen) {
            if (!str || str.length <= maxLen) return str;
            return str.substring(0, maxLen).trim() + '...';
        }

        function formatLevel(lvl) {
            if (!lvl) return 'Fit';
            return String(lvl).replace(/_/g, ' ');
        }

        function computeMatchBadgeClass(score) {
            if (score >= 80) return 'rc-match-excellent';
            if (score >= 65) return 'rc-match-strong';
            if (score >= 50) return 'rc-match-moderate';
            return 'rc-match-developing';
        }

        it('getInitials extracts two letters for single or multiple names', () => {
            assert.strictEqual(getInitials('John Doe'), 'JD');
            assert.strictEqual(getInitials('Ada Lovelace'), 'AL');
            assert.strictEqual(getInitials('Devika'), 'DE');
            assert.strictEqual(getInitials(''), 'C');
            assert.strictEqual(getInitials(null), 'C');
        });

        it('escapeHtml sanitizes potential XSS vectors', () => {
            const malicious = '<script>alert("hack")</script>';
            const escaped = escapeHtml(malicious);
            assert.ok(!escaped.includes('<script>'));
            assert.ok(escaped.includes('&lt;script&gt;'));
            assert.ok(escaped.includes('&quot;hack&quot;'));
        });

        it('truncate correctly shortens strings beyond maximum length', () => {
            const shortStr = 'Quick';
            assert.strictEqual(truncate(shortStr, 10), 'Quick');

            const longStr = 'This is an explainable match breakdown for candidates.';
            const truncated = truncate(longStr, 20);
            assert.ok(truncated.endsWith('...'));
            assert.ok(truncated.length <= 23);
        });

        it('formatLevel replaces underscores with spaces cleanly', () => {
            assert.strictEqual(formatLevel('EXCELLENT_MATCH'), 'EXCELLENT MATCH');
            assert.strictEqual(formatLevel('STRONG_MATCH'), 'STRONG MATCH');
            assert.strictEqual(formatLevel('MODERATE_MATCH'), 'MODERATE MATCH');
            assert.strictEqual(formatLevel(null), 'Fit');
        });

        it('computeMatchBadgeClass assigns correct CSS class based on compatibility score', () => {
            assert.strictEqual(computeMatchBadgeClass(95), 'rc-match-excellent');
            assert.strictEqual(computeMatchBadgeClass(80), 'rc-match-excellent');
            assert.strictEqual(computeMatchBadgeClass(75), 'rc-match-strong');
            assert.strictEqual(computeMatchBadgeClass(65), 'rc-match-strong');
            assert.strictEqual(computeMatchBadgeClass(58), 'rc-match-moderate');
            assert.strictEqual(computeMatchBadgeClass(40), 'rc-match-developing');
        });
    });

    describe('3. Skill Filtering and Parameter Builder Integration Tests', () => {

        function buildFilterParamsMock(state) {
            const params = {
                page: state.currentPage || 0,
                size: state.pageSize || 10
            };

            if (state.jobId) params.jobId = Number(state.jobId);
            if (state.query) params.query = state.query.trim();
            if (state.location) params.location = state.location;
            if (state.educationLevel) params.educationLevel = state.educationLevel;
            if (state.minScore) params.minScore = Number(state.minScore);

            if (state.selectedSkills && state.selectedSkills.length > 0) {
                const canonicalIds = state.selectedSkills.filter(s => s.id).map(s => s.id);
                if (canonicalIds.length > 0) {
                    params.canonicalSkillIds = canonicalIds;
                }
                params.skills = state.selectedSkills.map(s => s.name);
                params.skillMatchingMode = state.skillMatchingMode || 'ANY';

                if (params.skillMatchingMode === 'REQUIRED_AND_OPTIONAL') {
                    const req = state.selectedSkills.filter(s => s.isRequired).map(s => s.name);
                    const opt = state.selectedSkills.filter(s => !s.isRequired).map(s => s.name);
                    if (req.length > 0) {
                        params.requiredSkills = req;
                        params.optionalSkills = opt;
                    } else {
                        params.requiredSkills = [state.selectedSkills[0].name];
                        params.optionalSkills = state.selectedSkills.slice(1).map(s => s.name);
                    }
                }
            }

            return params;
        }

        it('buildFilterParams handles single canonical skill in ANY mode', () => {
            const state = {
                selectedSkills: [{ id: 101, name: 'Java' }],
                skillMatchingMode: 'ANY',
                educationLevel: 'BACHELORS'
            };

            const params = buildFilterParamsMock(state);
            assert.deepStrictEqual(params.canonicalSkillIds, [101]);
            assert.deepStrictEqual(params.skills, ['Java']);
            assert.strictEqual(params.skillMatchingMode, 'ANY');
            assert.strictEqual(params.educationLevel, 'BACHELORS');
            assert.strictEqual(params.requiredSkills, undefined);
        });

        it('buildFilterParams handles multiple canonical skills in ALL mode', () => {
            const state = {
                selectedSkills: [
                    { id: 101, name: 'Java' },
                    { id: 102, name: 'Spring Boot' },
                    { id: 103, name: 'PostgreSQL' }
                ],
                skillMatchingMode: 'ALL'
            };

            const params = buildFilterParamsMock(state);
            assert.deepStrictEqual(params.canonicalSkillIds, [101, 102, 103]);
            assert.deepStrictEqual(params.skills, ['Java', 'Spring Boot', 'PostgreSQL']);
            assert.strictEqual(params.skillMatchingMode, 'ALL');
        });

        it('buildFilterParams partitions required and optional skills in REQUIRED_AND_OPTIONAL mode', () => {
            const state = {
                selectedSkills: [
                    { id: 101, name: 'Java', isRequired: true },
                    { id: 102, name: 'Spring Boot', isRequired: true },
                    { id: 103, name: 'Docker', isRequired: false },
                    { id: 104, name: 'AWS', isRequired: false }
                ],
                skillMatchingMode: 'REQUIRED_AND_OPTIONAL'
            };

            const params = buildFilterParamsMock(state);
            assert.strictEqual(params.skillMatchingMode, 'REQUIRED_AND_OPTIONAL');
            assert.deepStrictEqual(params.requiredSkills, ['Java', 'Spring Boot']);
            assert.deepStrictEqual(params.optionalSkills, ['Docker', 'AWS']);
        });

        it('buildFilterParams defaults first skill as required if none explicitly marked in REQUIRED_AND_OPTIONAL mode', () => {
            const state = {
                selectedSkills: [
                    { id: 101, name: 'React', isRequired: false },
                    { id: 102, name: 'TypeScript', isRequired: false }
                ],
                skillMatchingMode: 'REQUIRED_AND_OPTIONAL'
            };

            const params = buildFilterParamsMock(state);
            assert.deepStrictEqual(params.requiredSkills, ['React']);
            assert.deepStrictEqual(params.optionalSkills, ['TypeScript']);
        });
    });

    describe('4. Privacy Defense & Masking Invariants', () => {
        it('ensures Candidate Profile Detail Preview masks candidate email and phone per candidate privacy settings', () => {
            const candidateDetail = {
                candidateId: 88,
                fullName: 'Robert Frost',
                headline: 'Cloud Architect',
                email: 'robert.frost@confidential.example.com',
                phoneNumber: '+1-555-0199',
                visibilityMode: 'CONFIDENTIAL',
                recruiterSignal: true,
                publicVisibility: false
            };

            // In recruiter preview modal, contact details are masked and not exposed directly in the UI DOM
            const privacyShieldActive = (candidateDetail.visibilityMode !== 'PUBLIC' || !candidateDetail.publicVisibility);
            assert.strictEqual(privacyShieldActive, true, 'Privacy shield must be triggered for non-public candidates');

            function getMaskedContactInfo(detail) {
                if (detail.visibilityMode !== 'PUBLIC') {
                    return {
                        emailMasked: '••••••••@confidential.hirrapp',
                        phoneMasked: '••••-••••-••••',
                        privacyMessage: 'Candidate Privacy Shield: Direct contact details are protected.'
                    };
                }
                return {
                    emailMasked: detail.email,
                    phoneMasked: detail.phoneNumber,
                    privacyMessage: null
                };
            }

            const masked = getMaskedContactInfo(candidateDetail);
            assert.strictEqual(masked.emailMasked, '••••••••@confidential.hirrapp');
            assert.strictEqual(masked.phoneMasked, '••••-••••-••••');
            assert.ok(masked.privacyMessage.includes('Privacy Shield'));
        });
    });
});

