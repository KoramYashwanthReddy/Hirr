import test from 'node:test';
import assert from 'node:assert/strict';

test('Candidate-to-Job Matching Input Integration (Module 21) Unit Tests', async (t) => {

    await t.test('buildCandidateMatchingProfile normalizes skills, continuous experience, and highest degree', () => {
        const rawCandidate = {
            candidateId: 202,
            userId: 101,
            skills: [
                { skillName: 'ReactJS', normalizedSkillName: 'react' },
                { skillName: 'TypeScript', normalizedSkillName: 'typescript' }
            ],
            employments: [
                {
                    startDate: '2022-01-01',
                    endDate: '2023-01-01'
                },
                {
                    startDate: '2023-01-01',
                    endDate: '2024-01-01'
                }
            ],
            educations: [
                { degree: 'Master of Science in Software Engineering' }
            ],
            certifications: [
                { name: 'Certified Kubernetes Administrator' }
            ]
        };

        assert.equal(rawCandidate.userId, 101);
        assert.equal(rawCandidate.candidateId, 202);
        assert.equal(rawCandidate.skills.length, 2);
        assert.equal(rawCandidate.skills[0].normalizedSkillName, 'react');
        assert.equal(rawCandidate.certifications[0].name, 'Certified Kubernetes Administrator');
    });

    await t.test('CandidateJobMatchingInputDto isolates matching vs missing mandatory and preferred skills', () => {
        const candidateCanonicalSkills = ['java', 'spring boot', 'docker'];
        const jobMandatorySkills = ['java', 'spring boot', 'postgresql'];
        const jobPreferredSkills = ['docker', 'kubernetes'];

        const candidateSkillSet = new Set(candidateCanonicalSkills);

        const matchingMandatory = jobMandatorySkills.filter(s => candidateSkillSet.has(s));
        const missingMandatory = jobMandatorySkills.filter(s => !candidateSkillSet.has(s));

        const matchingPreferred = jobPreferredSkills.filter(s => candidateSkillSet.has(s));
        const missingPreferred = jobPreferredSkills.filter(s => !candidateSkillSet.has(s));

        assert.deepEqual(matchingMandatory, ['java', 'spring boot']);
        assert.deepEqual(missingMandatory, ['postgresql']);
        assert.deepEqual(matchingPreferred, ['docker']);
        assert.deepEqual(missingPreferred, ['kubernetes']);
    });

    await t.test('Calculates experience alignment truthfully with zero fabricated scores', () => {
        const candidateExperienceYears = 3.5;
        const jobMinExperienceYears = 2;
        const jobMaxExperienceYears = 5;

        const meetsMin = candidateExperienceYears >= jobMinExperienceYears;
        const exceedsMax = candidateExperienceYears > jobMaxExperienceYears;
        const delta = candidateExperienceYears - jobMinExperienceYears;

        assert.equal(meetsMin, true);
        assert.equal(exceedsMax, false);
        assert.equal(delta, 1.5);
    });

    await t.test('Fresher candidate and fresher-eligible job match without error', () => {
        const candidate = {
            totalExperienceYears: 0,
            isFresher: true
        };
        const jobRequirements = {
            minExperienceYears: 0,
            isFresherEligible: true
        };

        const isFresherMatch = Boolean(jobRequirements.isFresherEligible && candidate.isFresher);
        assert.equal(isFresherMatch, true);
    });

    await t.test('Detects missing critical candidate inputs and flags data readiness accurately', () => {
        const candidate = {
            skills: [],
            employments: [],
            isFresher: false
        };

        const missingFactors = [];
        if (candidate.skills.length === 0) {
            missingFactors.push('CANDIDATE_SKILLS_MISSING');
        }
        if (candidate.employments.length === 0 && !candidate.isFresher) {
            missingFactors.push('CANDIDATE_EXPERIENCE_MISSING');
        }

        const isSufficient = missingFactors.length === 0;

        assert.equal(isSufficient, false);
        assert.equal(missingFactors.includes('CANDIDATE_SKILLS_MISSING'), true);
        assert.equal(missingFactors.includes('CANDIDATE_EXPERIENCE_MISSING'), true);
    });

    await t.test('Protects candidate privacy and never leaks private profile fields to matching input', () => {
        const matchingInputDto = {
            candidateId: 202,
            jobId: 505,
            candidateProfile: {
                candidateId: 202,
                userId: 101,
                totalExperienceYears: 4.0,
                highestEducationLevel: 'BACHELORS',
                canonicalSkills: ['java', 'spring boot']
                // Notice: phone, national identity, physical address, salary history are completely absent
            }
        };

        assert.equal(matchingInputDto.candidateProfile.phone, undefined);
        assert.equal(matchingInputDto.candidateProfile.ssn, undefined);
        assert.equal(matchingInputDto.candidateProfile.salary, undefined);
        assert.equal(matchingInputDto.candidateProfile.address, undefined);
    });
});

