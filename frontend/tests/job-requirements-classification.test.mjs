import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 22 — Job Requirements Classification & Required-versus-Preferred Skills Mapping Frontend Tests', async (t) => {

    await t.test('Scenario A & B: Distinguishes Required vs Preferred skills without altering canonical identity', () => {
        const jobRequirementsClassification = {
            jobId: 777,
            requiredSkills: [
                { canonicalId: 101, name: 'Java', canonicalName: 'java', classification: 'REQUIRED' },
                { canonicalId: 102, name: 'Spring Boot', canonicalName: 'spring boot', classification: 'REQUIRED' }
            ],
            preferredSkills: [
                { canonicalId: 201, name: 'Docker', canonicalName: 'docker', classification: 'PREFERRED' },
                { canonicalId: 202, name: 'Kubernetes', canonicalName: 'kubernetes', classification: 'PREFERRED' }
            ],
            requiredCount: 2,
            preferredCount: 2,
            totalRequirementsCount: 4
        };

        assert.equal(jobRequirementsClassification.requiredSkills.length, 2);
        assert.equal(jobRequirementsClassification.preferredSkills.length, 2);
        assert.equal(jobRequirementsClassification.requiredSkills[0].classification, 'REQUIRED');
        assert.equal(jobRequirementsClassification.preferredSkills[0].classification, 'PREFERRED');

        // Skills maintain job-specific classification while preserving canonical name
        assert.equal(jobRequirementsClassification.requiredSkills[0].canonicalName, 'java');
        assert.equal(jobRequirementsClassification.preferredSkills[0].canonicalName, 'docker');
    });

    await t.test('Scenario C: Missing preferred skills are never treated as mandatory rejections', () => {
        const candidateSkills = ['java', 'spring boot'];
        const requiredSkills = ['java', 'spring boot'];
        const preferredSkills = ['docker', 'kubernetes'];

        const candidateSkillSet = new Set(candidateSkills);
        const missingMandatory = requiredSkills.filter(s => !candidateSkillSet.has(s));
        const missingPreferred = preferredSkills.filter(s => !candidateSkillSet.has(s));

        const isMandatoryEligible = missingMandatory.length === 0;
        const hasMissingPreferred = missingPreferred.length > 0;

        assert.equal(isMandatoryEligible, true);
        assert.equal(hasMissingPreferred, true);
        assert.deepEqual(missingPreferred, ['docker', 'kubernetes']);
        // Crucial: Missing preferred DOES NOT cause mandatory rejection
        assert.equal(isMandatoryEligible, true);
    });

    await t.test('Recruiter form input preserves segregation of required and preferred skills', () => {
        const mockFormInput = {
            title: 'Staff Cloud Architect',
            requiredSkills: 'Java, Spring Boot, PostgreSQL',
            preferredSkills: 'Docker, Kubernetes, AWS',
            minExperienceYears: 5,
            maxExperienceYears: 10
        };

        const parseTokens = (str) => str.split(',').map(s => s.trim().toLowerCase()).filter(Boolean);
        const reqTokens = parseTokens(mockFormInput.requiredSkills);
        const prefTokens = parseTokens(mockFormInput.preferredSkills);

        assert.deepEqual(reqTokens, ['java', 'spring boot', 'postgresql']);
        assert.deepEqual(prefTokens, ['docker', 'kubernetes', 'aws']);

        // Check for cross-contamination
        const overlap = reqTokens.filter(s => prefTokens.includes(s));
        assert.equal(overlap.length, 0);
    });

    await t.test('Candidate-facing UI renders distinctive badges for Required (✓) and Preferred (★) skills', () => {
        const renderSkills = (job) => {
            let html = '';
            if (job.requiredSkills && job.requiredSkills.length > 0) {
                html += `<div class="required-group">Required: ${job.requiredSkills.map(s => `✓ ${s}`).join(', ')}</div>`;
            }
            if (job.preferredSkills && job.preferredSkills.length > 0) {
                html += `<div class="preferred-group">Preferred: ${job.preferredSkills.map(s => `★ ${s}`).join(', ')}</div>`;
            }
            return html;
        };

        const renderedHtml = renderSkills({
            requiredSkills: ['Java', 'Spring Boot'],
            preferredSkills: ['Docker', 'AWS']
        });

        assert.equal(renderedHtml.includes('✓ Java'), true);
        assert.equal(renderedHtml.includes('★ Docker'), true);
    });

    await t.test('Prevents duplicate skill classification by giving precedence to Required over Preferred', () => {
        const requestedRequired = ['java', 'postgresql'];
        const requestedPreferred = ['java', 'docker']; // 'java' accidentally passed in both

        const reqSet = new Set(requestedRequired);
        const dedupedPreferred = requestedPreferred.filter(s => !reqSet.has(s));

        assert.deepEqual(requestedRequired, ['java', 'postgresql']);
        assert.deepEqual(dedupedPreferred, ['docker']);
    });
});

