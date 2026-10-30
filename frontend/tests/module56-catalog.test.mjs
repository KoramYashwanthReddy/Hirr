import { test, describe } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 56 - Centralized Subscription Feature Catalog JS Tests', () => {

    test('should format category names into title case properly', () => {
        function formatCategory(cat) {
            if (!cat) return '';
            return cat.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
        }

        assert.equal(formatCategory('CANDIDATE_SERVICES'), 'Candidate Services');
        assert.equal(formatCategory('RECRUITER_WORKSPACE'), 'Recruiter Workspace');
        assert.equal(formatCategory('INTERVIEW_CALIBRATION'), 'Interview Calibration');
        assert.equal(formatCategory('CORE_PLATFORM'), 'Core Platform');
    });

    test('should sanitize and escape HTML tags in feature display values', () => {
        function escapeHtml(str) {
            if (!str) return '';
            return String(str)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;');
        }

        const raw = '<script>alert("xss")</script>&"test"';
        const escaped = escapeHtml(raw);
        assert.equal(escaped, '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;&amp;&quot;test&quot;');
    });

    test('should correctly classify badge types and labels', () => {
        function getAudienceBadge(audience) {
            switch (audience) {
                case 'INDIVIDUAL_USER': return { badge: 'badge-candidate', label: 'Candidate' };
                case 'COMPANY': return { badge: 'badge-company', label: 'Company' };
                default: return { badge: 'badge-all', label: 'All' };
            }
        }

        function getEntitlementBadge(type) {
            switch (type) {
                case 'BOOLEAN': return { badge: 'badge-boolean', label: 'Boolean' };
                case 'NUMERIC_LIMIT': return { badge: 'badge-numeric', label: 'Numeric Limit' };
                case 'STRUCTURED_CONFIG': return { badge: 'badge-structured', label: 'Structured' };
                default: return { badge: 'badge-controlled', label: type };
            }
        }

        const candidateAud = getAudienceBadge('INDIVIDUAL_USER');
        assert.equal(candidateAud.badge, 'badge-candidate');
        assert.equal(candidateAud.label, 'Candidate');

        const numericType = getEntitlementBadge('NUMERIC_LIMIT');
        assert.equal(numericType.badge, 'badge-numeric');
        assert.equal(numericType.label, 'Numeric Limit');
    });

    test('should validate feature key dot-notation naming pattern', () => {
        const pattern = /^[a-z0-9]+(\.[a-z0-9_-]+)+$/;

        assert.ok(pattern.test('candidate.applications.submission'));
        assert.ok(pattern.test('recruiter.jobs.active_concurrency'));
        assert.ok(pattern.test('platform.auth.basic'));
        assert.ok(pattern.test('interview.evaluation.structured_scorecards'));

        assert.ok(!pattern.test('INVALID_KEY'));
        assert.ok(!pattern.test('candidate..double_dot'));
        assert.ok(!pattern.test('singlename'));
        assert.ok(!pattern.test('.leading.dot'));
    });

    test('should filter catalog features by multiple criteria', () => {
        const features = [
            { featureKey: 'candidate.applications.submission', category: 'CANDIDATE_SERVICES', audience: 'INDIVIDUAL_USER', status: 'ACTIVE' },
            { featureKey: 'candidate.resume.variants', category: 'CANDIDATE_SERVICES', audience: 'INDIVIDUAL_USER', status: 'ACTIVE' },
            { featureKey: 'recruiter.jobs.active_concurrency', category: 'RECRUITER_WORKSPACE', audience: 'COMPANY', status: 'ACTIVE' },
            { featureKey: 'platform.auth.basic', category: 'CORE_PLATFORM', audience: 'ALL', status: 'ACTIVE' }
        ];

        const candidateFeatures = features.filter(f => f.audience === 'INDIVIDUAL_USER');
        assert.equal(candidateFeatures.length, 2);

        const companyFeatures = features.filter(f => f.audience === 'COMPANY');
        assert.equal(companyFeatures.length, 1);
        assert.equal(companyFeatures[0].featureKey, 'recruiter.jobs.active_concurrency');
    });
});

