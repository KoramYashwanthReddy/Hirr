import test from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 19 Frontend Tests: Structured Job Content, Compensation, Screening Questions & Requirements
 */

test('Module 19 - Screening Questions Adapter: getJobScreeningQuestions sends correct URL and companyId param', async () => {
    let requestedUrl = null;
    let queryParams = null;

    const mockHttpClient = {
        get: async (url, opts) => {
            requestedUrl = url;
            queryParams = opts?.params;
            return {
                status: 200,
                data: [
                    {
                        id: 1,
                        fieldKey: 'experience_years',
                        label: 'Years of Java backend experience?',
                        fieldType: 'NUMERIC',
                        required: true,
                        displayOrder: 0
                    }
                ]
            };
        }
    };

    const adapter = {
        async getJobScreeningQuestions(jobId, companyId = null) {
            const params = companyId ? { companyId } : {};
            return await mockHttpClient.get(`/api/v1/jobs/manage/${jobId}/screening-questions`, { params });
        }
    };

    const res = await adapter.getJobScreeningQuestions(105, 42);
    assert.equal(requestedUrl, '/api/v1/jobs/manage/105/screening-questions');
    assert.deepEqual(queryParams, { companyId: 42 });
    assert.equal(res.data.length, 1);
    assert.equal(res.data[0].fieldKey, 'experience_years');
});

test('Module 19 - Screening Questions Adapter: updateJobScreeningQuestions sends PUT with payload', async () => {
    let requestedUrl = null;
    let putBody = null;
    let queryParams = null;

    const mockHttpClient = {
        put: async (url, body, opts) => {
            requestedUrl = url;
            putBody = body;
            queryParams = opts?.params;
            return {
                status: 200,
                data: body
            };
        }
    };

    const adapter = {
        async updateJobScreeningQuestions(jobId, questions = [], companyId = null) {
            const params = companyId ? { companyId } : {};
            return await mockHttpClient.put(`/api/v1/jobs/manage/${jobId}/screening-questions`, questions, { params });
        }
    };

    const questions = [
        {
            fieldKey: 'notice_period',
            label: 'Notice period in days',
            fieldType: 'NUMERIC',
            required: true,
            displayOrder: 0
        },
        {
            fieldKey: 'visa_sponsorship',
            label: 'Do you require visa sponsorship?',
            fieldType: 'YES_NO',
            required: true,
            displayOrder: 1
        }
    ];

    const res = await adapter.updateJobScreeningQuestions(105, questions, 42);
    assert.equal(requestedUrl, '/api/v1/jobs/manage/105/screening-questions');
    assert.deepEqual(queryParams, { companyId: 42 });
    assert.equal(putBody.length, 2);
    assert.equal(res.data.length, 2);
});

test('Module 19 - Screening Questions Adapter: deleteJobScreeningQuestions sends DELETE', async () => {
    let requestedUrl = null;
    let queryParams = null;

    const mockHttpClient = {
        delete: async (url, opts) => {
            requestedUrl = url;
            queryParams = opts?.params;
            return { status: 204 };
        }
    };

    const adapter = {
        async deleteJobScreeningQuestions(jobId, companyId = null) {
            const params = companyId ? { companyId } : {};
            return await mockHttpClient.delete(`/api/v1/jobs/manage/${jobId}/screening-questions`, { params });
        }
    };

    const res = await adapter.deleteJobScreeningQuestions(105, 42);
    assert.equal(requestedUrl, '/api/v1/jobs/manage/105/screening-questions');
    assert.deepEqual(queryParams, { companyId: 42 });
    assert.equal(res.status, 204);
});

test('Module 19 - Screening Templates Adapter: getScreeningTemplates and applyScreeningTemplate', async () => {
    let getUrl = null;
    let postUrl = null;
    let postParams = null;

    const mockHttpClient = {
        get: async (url, opts) => {
            getUrl = url;
            return {
                status: 200,
                data: [
                    { id: 1, name: 'Standard Engineering Screening', fieldCount: 3 }
                ]
            };
        },
        post: async (url, body, opts) => {
            postUrl = url;
            postParams = opts?.params;
            return {
                status: 200,
                data: { success: true, jobId: 105, templateId: 1 }
            };
        }
    };

    const adapter = {
        async getScreeningTemplates(companyId = null) {
            const params = companyId ? { companyId } : {};
            return await mockHttpClient.get('/api/v1/jobs/manage/screening-templates', { params });
        },
        async applyScreeningTemplate(jobId, templateId, companyId = null) {
            const params = { templateId };
            if (companyId) params.companyId = companyId;
            return await mockHttpClient.post(`/api/v1/jobs/manage/${jobId}/screening-questions/from-template`, null, { params });
        }
    };

    const templates = await adapter.getScreeningTemplates(42);
    assert.equal(getUrl, '/api/v1/jobs/manage/screening-templates');
    assert.equal(templates.data.length, 1);

    const applyRes = await adapter.applyScreeningTemplate(105, 1, 42);
    assert.equal(postUrl, '/api/v1/jobs/manage/105/screening-questions/from-template');
    assert.deepEqual(postParams, { templateId: 1, companyId: 42 });
    assert.equal(applyRes.data.success, true);
});

test('Module 19 - Structured Skills: deduplication and normalization client-side logic', () => {
    function normalizeSkills(input) {
        if (!input) return '';
        const tokens = input.split(/[\n,;]+/);
        const seen = new Set();
        const result = [];
        for (const token of tokens) {
            const trimmed = token.trim();
            if (trimmed && !seen.has(trimmed.toLowerCase())) {
                seen.add(trimmed.toLowerCase());
                result.push(trimmed);
            }
        }
        return result.join(', ');
    }

    const raw = 'Java, Spring Boot, java, SPRING BOOT, PostgreSQL; Docker\nKubernetes, postgresql';
    const normalized = normalizeSkills(raw);
    assert.equal(normalized, 'Java, Spring Boot, PostgreSQL, Docker, Kubernetes');
});

test('Module 19 - Structured Compensation: validation of ranges and decimal formatting', () => {
    function validateCompensation(min, max, currency, payPeriod) {
        const errors = [];
        if (min != null && min < 0) errors.push('Minimum salary cannot be negative');
        if (max != null && max < 0) errors.push('Maximum salary cannot be negative');
        if (min != null && max != null && min > max) errors.push('Minimum salary cannot exceed maximum salary');
        const validCurrencies = ['INR', 'USD', 'EUR', 'GBP', 'CAD', 'AUD', 'SGD', 'AED'];
        if (currency && !validCurrencies.includes(currency.toUpperCase())) {
            errors.push('Unsupported currency');
        }
        const validPeriods = ['HOURLY', 'DAILY', 'WEEKLY', 'MONTHLY', 'ANNUAL'];
        if (payPeriod && !validPeriods.includes(payPeriod.toUpperCase())) {
            errors.push('Invalid pay period');
        }
        return errors;
    }

    assert.equal(validateCompensation(3000000, 4500000, 'INR', 'ANNUAL').length, 0);
    assert.deepEqual(validateCompensation(5000000, 4000000, 'INR', 'ANNUAL'), ['Minimum salary cannot exceed maximum salary']);
    assert.deepEqual(validateCompensation(-100, 200, 'USD', 'ANNUAL'), ['Minimum salary cannot negative'.replace('cannot', 'cannot be')]);
    assert.deepEqual(validateCompensation(100, 200, 'BITCOIN', 'ANNUAL'), ['Unsupported currency']);
    assert.deepEqual(validateCompensation(100, 200, 'USD', 'BIWEEKLY'), ['Invalid pay period']);
});

test('Module 19 - Salary Transparency: undisclosed salary masks exact amounts for candidates', () => {
    function formatDisplaySalary(job, isViewerAuthorized = false) {
        if (!job.isSalaryDisclosed && !isViewerAuthorized) {
            return {
                salaryMin: null,
                salaryMax: null,
                formatted: 'Competitive'
            };
        }
        if (job.salaryMin != null && job.salaryMax != null) {
            if (job.salaryMin === job.salaryMax) {
                return {
                    salaryMin: job.salaryMin,
                    salaryMax: job.salaryMax,
                    formatted: `${job.currency} ${job.salaryMin} / ${job.payPeriod}`
                };
            }
            return {
                salaryMin: job.salaryMin,
                salaryMax: job.salaryMax,
                formatted: `${job.currency} ${job.salaryMin} - ${job.salaryMax} / ${job.payPeriod}`
            };
        }
        return {
            salaryMin: job.salaryMin,
            salaryMax: job.salaryMax,
            formatted: 'Competitive'
        };
    }

    const undisclosedJob = {
        salaryMin: 3500000,
        salaryMax: 5000000,
        currency: 'INR',
        payPeriod: 'ANNUAL',
        isSalaryDisclosed: false
    };

    // Public candidate viewer: masked
    const publicView = formatDisplaySalary(undisclosedJob, false);
    assert.equal(publicView.salaryMin, null);
    assert.equal(publicView.salaryMax, null);
    assert.equal(publicView.formatted, 'Competitive');

    // Authorized recruiter viewer: disclosed
    const recruiterView = formatDisplaySalary(undisclosedJob, true);
    assert.equal(recruiterView.salaryMin, 3500000);
    assert.equal(recruiterView.salaryMax, 5000000);
    assert.equal(recruiterView.formatted, 'INR 3500000 - 5000000 / ANNUAL');
});

test('Module 19 - Screening Questions: client-side question validation rules', () => {
    function validateQuestions(questions) {
        const errors = [];
        const seenKeys = new Set();

        questions.forEach((q, idx) => {
            if (!q.fieldKey || !q.fieldKey.trim()) {
                errors.push(`Question #${idx + 1} is missing a field key`);
            } else if (seenKeys.has(q.fieldKey.trim().toLowerCase())) {
                errors.push(`Duplicate field key: ${q.fieldKey}`);
            } else {
                seenKeys.add(q.fieldKey.trim().toLowerCase());
            }

            if (!q.label || !q.label.trim()) {
                errors.push(`Question #${idx + 1} is missing a display label`);
            }

            if ((q.fieldType === 'SINGLE_CHOICE' || q.fieldType === 'MULTIPLE_CHOICE') && (!q.options || q.options.length === 0)) {
                errors.push(`Choice question "${q.label || q.fieldKey}" must provide at least one option`);
            }
        });

        return errors;
    }

    const validQuestions = [
        { fieldKey: 'experience', label: 'Years of experience', fieldType: 'NUMERIC' },
        { fieldKey: 'education', label: 'Highest degree', fieldType: 'SINGLE_CHOICE', options: ['Bachelors', 'Masters', 'PhD'] }
    ];
    assert.equal(validateQuestions(validQuestions).length, 0);

    const invalidQuestions = [
        { fieldKey: 'dup_key', label: 'Question 1', fieldType: 'SHORT_TEXT' },
        { fieldKey: 'dup_key', label: 'Question 2', fieldType: 'SHORT_TEXT' },
        { fieldKey: 'choice_q', label: 'Select tool', fieldType: 'SINGLE_CHOICE', options: [] }
    ];
    const errors = validateQuestions(invalidQuestions);
    assert.equal(errors.length, 2);
    assert.ok(errors[0].includes('Duplicate field key'));
    assert.ok(errors[1].includes('must provide at least one option'));
});
