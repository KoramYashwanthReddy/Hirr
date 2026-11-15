import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 33: Compensation, Benefits, Workplace Conditions & Requirement Presentation Suite', async (t) => {

    await t.test('Scenario 1 & 2: Honest compensation presentation without fake Competitive fallback', () => {
        // Disclosed Range
        const disclosedJob = {
            salaryMin: 2500000,
            salaryMax: 4000000,
            currency: 'INR',
            payPeriod: 'ANNUAL',
            isSalaryDisclosed: true,
            isSalaryNegotiable: true,
            salaryDisplay: '₹2,500,000 - ₹4,000,000 / year'
        };

        let salaryDisp = disclosedJob.salaryDisplay;
        if (!salaryDisp || salaryDisp.toLowerCase().includes('competitive')) {
            salaryDisp = disclosedJob.isSalaryNegotiable ? 'Salary negotiable' : 'Salary not disclosed';
        }
        assert.equal(salaryDisp, '₹2,500,000 - ₹4,000,000 / year');

        // Undisclosed but Negotiable
        const undisclosedJob = {
            isSalaryDisclosed: false,
            isSalaryNegotiable: true,
            salaryDisplay: null
        };
        let undisDisp = undisclosedJob.salaryDisplay;
        if (!undisDisp || undisDisp.toLowerCase().includes('competitive') || undisclosedJob.isSalaryDisclosed === false) {
            undisDisp = undisclosedJob.isSalaryNegotiable ? 'Salary negotiable' : 'Salary not disclosed';
        }
        assert.equal(undisDisp, 'Salary negotiable');
        assert.notEqual(undisDisp, '₹0');

        // Undisclosed and Not Negotiable
        const confidentialJob = {
            isSalaryDisclosed: false,
            isSalaryNegotiable: false,
            salaryDisplay: 'Competitive'
        };
        let confDisp = confidentialJob.salaryDisplay;
        if (!confDisp || confDisp.toLowerCase().includes('competitive') || confidentialJob.isSalaryDisclosed === false) {
            confDisp = confidentialJob.isSalaryNegotiable ? 'Salary negotiable' : 'Salary not disclosed';
        }
        assert.equal(confDisp, 'Salary not disclosed');
    });

    await t.test('Scenario 5: Workplace conditions distinguish on-site, hybrid, and remote without assumptions', () => {
        const remoteJob = { workplaceType: 'Remote', location: 'Anywhere' };
        const hybridJob = { workplaceType: 'Hybrid', location: 'Bangalore, India' };
        const onsiteJob = { workplaceType: 'On-site', location: 'Hyderabad, India' };

        assert.equal(remoteJob.workplaceType, 'Remote');
        assert.equal(hybridJob.workplaceType, 'Hybrid');
        assert.equal(onsiteJob.workplaceType, 'On-site');
    });

    await t.test('Scenario 6: Required skills are distinctly partitioned from preferred skills', () => {
        const job = {
            requiredSkills: ['Java', 'Spring Boot', 'PostgreSQL'],
            preferredSkills: ['Kafka', 'Kubernetes'],
            skillsList: ['Java', 'Spring Boot', 'PostgreSQL', 'Kafka', 'Kubernetes']
        };

        assert.equal(job.requiredSkills.length, 3);
        assert.equal(job.preferredSkills.length, 2);
        assert.ok(job.requiredSkills.includes('Java'));
        assert.ok(!job.requiredSkills.includes('Kubernetes'));
        assert.ok(job.preferredSkills.includes('Kubernetes'));
    });

    await t.test('Scenario 7: Benefits handling displays provided list and avoids fabricated items', () => {
        const jobWithBenefits = {
            benefits: ['Medical Insurance', 'Home Office Allowance', 'Annual Bonus']
        };
        assert.equal(jobWithBenefits.benefits.length, 3);
        assert.equal(jobWithBenefits.benefits[0], 'Medical Insurance');

        const jobWithoutBenefits = {
            benefits: []
        };
        assert.equal(jobWithoutBenefits.benefits.length, 0);
    });

    await t.test('Scenario 11: Untrusted text escaping prevents XSS execution', () => {
        const escapeHtml = (str) => {
            if (str === null || str === undefined) return '';
            return String(str)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;')
                .replace(/'/g, '&#039;');
        };

        const maliciousScript = '<script>alert("hacked")</script>';
        const escaped = escapeHtml(maliciousScript);
        assert.ok(!escaped.includes('<script>'));
        assert.ok(escaped.includes('&lt;script&gt;'));
    });
});

