import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { renderJobCardHTML } from '../app/user/jobs/job-card.render.js';

describe('Module 27 — Trusted Job Search Cards, Employer Identity & Verification Badge', () => {

    it('renders Verified Employer badge and company profile link for verified companies', () => {
        const job = {
            id: '101',
            title: 'Senior Cloud Architect',
            company: 'Acme Cloud Inc',
            companyId: 42,
            companyProfileUrl: '/app/user/view-company/view-company.html?companyId=42',
            companyLogoUrl: 'https://cdn.example.com/logos/acme.png',
            location: 'Bengaluru, India',
            isCompanyVerified: true,
            employerVerificationStatus: 'VERIFIED',
            trustBadgeLabel: 'Verified Employer',
            salary: '₹35,00,000 - ₹45,00,000',
            workplaceType: 'Hybrid',
            employmentType: 'Full-time',
            experienceRangeFormatted: '5 - 8 years'
        };

        const html = renderJobCardHTML(job);

        // Verification badge check
        assert.ok(html.includes('lk-verified-employer-badge'), 'Should render .lk-verified-employer-badge');
        assert.ok(html.includes('Verified</span>'), 'Should display Verified badge text');
        assert.ok(html.includes('title="Verified Employer: Authenticated company credentials"'), 'Should display verified tooltip');

        // Company profile link check
        assert.ok(html.includes('href="/app/user/view-company/view-company.html?companyId=42"'), 'Should link to view-company with companyId');
        assert.ok(html.includes('lk-company-profile-link'), 'Should have .lk-company-profile-link class');
        assert.ok(html.includes('event.stopPropagation()'), 'Should prevent card click event propagation');

        // Real logo image check
        assert.ok(html.includes('src="https://cdn.example.com/logos/acme.png"'), 'Should render real logo src');
        assert.ok(html.includes('class="lk-job-real-logo"'), 'Should have .lk-job-real-logo class');
        assert.ok(html.includes('onerror='), 'Should have fallback error handler for image');
    });

    it('suppresses Verified badge for unverified companies and removes hardcoded badge from title', () => {
        const job = {
            id: '102',
            title: 'Junior Web Developer',
            company: 'Unverified Co',
            companyId: 99,
            companyProfileUrl: '/app/user/view-company/view-company.html?companyId=99',
            location: 'Remote',
            isCompanyVerified: false,
            employerVerificationStatus: 'UNVERIFIED',
            trustBadgeLabel: null
        };

        const html = renderJobCardHTML(job);

        assert.ok(!html.includes('lk-verified-employer-badge'), 'Should NOT render .lk-verified-employer-badge');
        assert.ok(!html.includes('title="Verified Posting"'), 'Should NOT render legacy unconditional title verified badge');
        assert.ok(!html.includes('lk-verified-badge'), 'Should NOT render any legacy verified badge class');
    });

    it('suppresses Verified badge for pending companies', () => {
        const job = {
            id: '103',
            title: 'Security Analyst',
            company: 'Pending Audits LLC',
            companyId: 105,
            isCompanyVerified: false,
            employerVerificationStatus: 'PENDING',
            trustBadgeLabel: null
        };

        const html = renderJobCardHTML(job);

        assert.ok(!html.includes('lk-verified-employer-badge'), 'Pending company must NOT display verified badge');
    });

    it('suppresses Verified badge for suspended companies', () => {
        const job = {
            id: '104',
            title: 'Data Engineer',
            company: 'Suspended Corp',
            companyId: 200,
            isCompanyVerified: false,
            employerVerificationStatus: 'SUSPENDED',
            trustBadgeLabel: null
        };

        const html = renderJobCardHTML(job);

        assert.ok(!html.includes('lk-verified-employer-badge'), 'Suspended company must NOT display verified badge');
    });

    it('renders fallback initial box cleanly when companyLogoUrl is null', () => {
        const job = {
            id: '105',
            title: 'Product Manager',
            company: 'Stripe',
            companyId: 300,
            companyLogoUrl: null,
            logoText: 'S',
            companyClass: 'stripe',
            isCompanyVerified: true
        };

        const html = renderJobCardHTML(job);

        assert.ok(!html.includes('<img src='), 'Should NOT render <img> tag when logoUrl is null');
        assert.ok(html.includes('lk-job-logo-box stripe'), 'Should render fallback logo box with class');
        assert.ok(html.includes('>S</div>'), 'Should render company initial inside logo box');
    });

    it('safely handles jobs without companyId or profile URL', () => {
        const job = {
            id: '106',
            title: 'Independent Consultant',
            company: 'Consulting Practice',
            companyId: null,
            companyProfileUrl: null,
            isCompanyVerified: false
        };

        const html = renderJobCardHTML(job);

        assert.ok(!html.includes('lk-company-profile-link'), 'Should NOT render company profile link if missing companyId');
        assert.ok(html.includes('<span>Consulting Practice</span>'), 'Should render safe span with company name');
        assert.ok(!html.includes('lk-verified-employer-badge'), 'Should not render badge');
    });
});

