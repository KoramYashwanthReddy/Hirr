import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { renderJobCardHTML } from '../app/user/jobs/job-card.render.js';

describe('Module 28 — Salary, Employment Conditions, Job Freshness & Match Indicator Presentation', () => {

    it('renders accurate disclosed salary range and employment condition pills', () => {
        const job = {
            id: '201',
            title: 'Staff Platform Engineer',
            company: 'Tech Corp',
            companyId: 10,
            location: 'Bengaluru, India',
            salary: '₹2,500,000 - ₹4,000,000 / yr',
            isSalaryDisclosed: true,
            workplaceType: 'Hybrid',
            employmentType: 'Full-time',
            experienceRangeFormatted: '6 - 10 years',
            freshnessLabel: 'Posted 2 hours ago',
            isCompanyVerified: true
        };

        const html = renderJobCardHTML(job);

        // Salary transparency pill
        assert.ok(html.includes('lk-card-transparency-pill salary'), 'Should render salary pill');
        assert.ok(html.includes('₹2,500,000 - ₹4,000,000 / yr'), 'Should display formatted salary');
        assert.ok(!html.includes('undisclosed'), 'Disclosed salary should not have undisclosed class');

        // Employment conditions
        assert.ok(html.includes('lk-card-transparency-pill workplace'), 'Should render workplace pill');
        assert.ok(html.includes('>Hybrid</span>'), 'Should display Hybrid work mode');
        assert.ok(html.includes('lk-card-transparency-pill emp-type'), 'Should render employment type pill');
        assert.ok(html.includes('>Full-time</span>'), 'Should display Full-time');
        assert.ok(html.includes('lk-card-transparency-pill experience'), 'Should render experience pill');
        assert.ok(html.includes('6 - 10 years'), 'Should display experience range');

        // Freshness
        assert.ok(html.includes('Posted 2 hours ago'), 'Should display authoritative freshness label');

        // Verified company preserved
        assert.ok(html.includes('lk-verified-employer-badge'), 'Should preserve verified badge');
    });

    it('renders undisclosed salary honestly without fabricating numbers', () => {
        const job = {
            id: '202',
            title: 'Product Lead',
            company: 'Secret Venture',
            companyId: 20,
            location: 'Remote',
            isSalaryDisclosed: false,
            salary: 'Salary not disclosed',
            workplaceType: 'Remote',
            employmentType: 'Full-time',
            freshnessLabel: 'Posted 1 day ago',
            isCompanyVerified: false
        };

        const html = renderJobCardHTML(job);

        assert.ok(html.includes('Salary not disclosed'), 'Should display honest undisclosed text');
        assert.ok(html.includes('undisclosed'), 'Should have undisclosed pill class');
        assert.ok(!html.includes('₹'), 'Should not fabricate currency or amount');
    });

    it('renders negotiable salary indicator honestly', () => {
        const job = {
            id: '203',
            title: 'Solutions Architect',
            company: 'Agile Systems',
            companyId: 30,
            location: 'Hyderabad, India',
            isSalaryDisclosed: true,
            isSalaryNegotiable: true,
            salary: '₹3,000,000 - ₹4,500,000 / yr (Negotiable)',
            workplaceType: 'On-site',
            employmentType: 'Contract',
            freshnessLabel: 'Updated today'
        };

        const html = renderJobCardHTML(job);

        assert.ok(html.includes('(Negotiable)'), 'Should display negotiable indicator');
        assert.ok(html.includes('Updated today'), 'Should display updated freshness label');
        assert.ok(html.includes('Contract'), 'Should display Contract employment type');
    });

    it('renders closing soon pill when isClosingSoon is true', () => {
        const job = {
            id: '204',
            title: 'Data Analyst',
            company: 'Analytics Co',
            companyId: 40,
            location: 'Mumbai, India',
            isSalaryDisclosed: false,
            isClosingSoon: true,
            freshnessCategory: 'CLOSING_SOON',
            freshnessLabel: 'Closing in 24 hours'
        };

        const html = renderJobCardHTML(job);

        assert.ok(html.includes('lk-card-transparency-pill closing-soon'), 'Should render closing soon pill');
        assert.ok(html.includes('Closing in 24 hours'), 'Should display closing soon text in pill');
        assert.ok(html.includes('lk-job-freshness-meta closing-soon'), 'Footer freshness should carry closing-soon class');
    });

    it('renders genuine match score and matched skills only when match score is available', () => {
        const job = {
            id: '205',
            title: 'Senior Java Developer',
            company: 'Enterprise Cloud',
            companyId: 50,
            location: 'Remote',
            matchScore: 85,
            isMatchScoreAvailable: true,
            matchSummaryExplanation: 'Strong alignment with Java and Spring requirements',
            matchedSkills: ['Java', 'Spring Boot', 'PostgreSQL', 'Docker'],
            freshnessLabel: 'Posted 3 days ago'
        };

        const html = renderJobCardHTML(job);

        assert.ok(html.includes('lk-match-badge-wrap high'), 'Should render high tier match badge');
        assert.ok(html.includes('85% Match'), 'Should display 85% match');
        assert.ok(html.includes('title="Strong alignment with Java and Spring requirements"'), 'Should display match tooltip');
        assert.ok(html.includes('lk-skills-match-pills'), 'Should render matched skills pills container');
        assert.ok(html.includes('✓ Java'), 'Should render matched skill Java');
        assert.ok(html.includes('✓ Spring Boot'), 'Should render matched skill Spring Boot');
    });

    it('omits match score badge completely when match score is unavailable (unauthenticated candidate)', () => {
        const job = {
            id: '206',
            title: 'Frontend Engineer',
            company: 'Web Studio',
            companyId: 60,
            location: 'Delhi, India',
            matchScore: null,
            isMatchScoreAvailable: false,
            matchedSkills: [],
            freshnessLabel: 'Posted 5 days ago'
        };

        const html = renderJobCardHTML(job);

        assert.ok(!html.includes('lk-match-badge-wrap'), 'Should NOT render match badge when score is unavailable');
        assert.ok(!html.includes('% Match'), 'Should NOT fabricate any match percentage');
        assert.ok(!html.includes('lk-skills-match-pills'), 'Should NOT render matched skills when empty');
    });
});

