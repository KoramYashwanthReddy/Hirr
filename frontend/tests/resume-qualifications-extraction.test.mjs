import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 09 — Education, Certification, Project & Language Extraction Frontend Test Suite', () => {

    describe('1. Qualifications Extraction API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeQualifications sends GET request and retrieves qualifications extraction payload', async () => {
            const mockQualifications = {
                id: 1,
                resumeVersionId: 10,
                documentId: 101,
                candidateId: 5,
                educationCount: 2,
                certificationsCount: 1,
                projectsCount: 1,
                languagesCount: 2,
                status: 'COMPLETED',
                statusDisplay: 'Qualifications extracted successfully',
                education: [
                    {
                        degree: 'Bachelor of Science in Computer Science',
                        degreeType: 'BACHELORS',
                        degreeTypeDisplay: 'Bachelors',
                        fieldOfStudy: 'Computer Science',
                        institution: 'University of California, Berkeley',
                        location: 'Berkeley, CA',
                        graduationDate: '2020-05',
                        rawDateRange: '2016 - 2020',
                        grade: '3.85 / 4.00',
                        academicDistinctions: 'Magna Cum Laude',
                        sourceSection: 'EDUCATION',
                        completeness: 'COMPLETE',
                        completenessDisplay: 'Complete'
                    }
                ],
                certifications: [
                    {
                        name: 'AWS Certified Solutions Architect - Associate',
                        issuingOrganization: 'Amazon Web Services',
                        issueDate: '2022-04',
                        expirationDate: '2025-04',
                        credentialId: 'AWS-123456',
                        credentialUrl: 'https://aws.amazon.com/verify?id=AWS-123456',
                        status: 'ACTIVE',
                        sourceSection: 'CERTIFICATIONS',
                        completeness: 'COMPLETE'
                    }
                ],
                projects: [
                    {
                        name: 'Distributed Event Streaming Engine',
                        description: 'High-throughput event broker in Java 21.',
                        technologies: ['Java 21', 'Spring Boot', 'Kafka', 'Redis'],
                        responsibilities: ['Engineered log-structured storage', 'Achieved 50k msgs/sec throughput'],
                        repositoryUrl: 'https://github.com/candidate/event-streamer',
                        sourceSection: 'PROJECTS',
                        completeness: 'COMPLETE'
                    }
                ],
                languages: [
                    {
                        language: 'English',
                        proficiency: 'NATIVE',
                        proficiencyDisplay: 'Native / Bilingual',
                        isNative: true,
                        reading: 'Fluent',
                        writing: 'Fluent',
                        speaking: 'Fluent',
                        listening: 'Fluent'
                    },
                    {
                        language: 'German',
                        proficiency: 'PROFESSIONAL_WORKING',
                        proficiencyDisplay: 'Professional Working',
                        isNative: false,
                        reading: 'Advanced',
                        speaking: 'Conversational'
                    }
                ],
                warnings: [],
                durationMs: 38
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/qualifications');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockQualifications
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeQualifications(101);
            assert.strictEqual(result.educationCount, 2);
            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.education[0].institution, 'University of California, Berkeley');
            assert.strictEqual(result.certifications[0].name, 'AWS Certified Solutions Architect - Associate');
            assert.strictEqual(result.projects[0].technologies.length, 4);
            assert.strictEqual(result.languages[0].language, 'English');
            assert.strictEqual(result.languages[0].isNative, true);

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionQualifications sends GET request for specific version number', async () => {
            const mockVersionQualifications = {
                id: 2,
                resumeVersionId: 20,
                documentId: 101,
                educationCount: 1,
                certificationsCount: 0,
                projectsCount: 0,
                languagesCount: 1,
                status: 'COMPLETED',
                education: [
                    {
                        degree: 'Master of Science',
                        institution: 'MIT',
                        completeness: 'COMPLETE'
                    }
                ],
                languages: [
                    {
                        language: 'Spanish',
                        proficiency: 'FLUENT'
                    }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/2/qualifications');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockVersionQualifications
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionQualifications(101, 2);
            assert.strictEqual(result.educationCount, 1);
            assert.strictEqual(result.education[0].institution, 'MIT');
            assert.strictEqual(result.languages[0].language, 'Spanish');

            globalThis.fetch = originalFetch;
        });

        it('extractResumeQualifications triggers POST request and returns extraction payload', async () => {
            const mockExtracted = {
                id: 3,
                status: 'COMPLETED_WITH_WARNINGS',
                educationCount: 1,
                certificationsCount: 1,
                projectsCount: 1,
                languagesCount: 1,
                warnings: ['Institution name not recognized in canonical registry; kept raw text'],
                education: [
                    {
                        degree: 'BS',
                        institution: 'Unknown Academy',
                        rawDateRange: '2020 - 2024'
                    }
                ],
                certifications: [],
                projects: [],
                languages: []
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/extract-qualifications');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockExtracted
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.extractResumeQualifications(101);
            assert.strictEqual(result.status, 'COMPLETED_WITH_WARNINGS');
            assert.strictEqual(result.warnings.length, 1);
            assert.strictEqual(result.education[0].institution, 'Unknown Academy');

            globalThis.fetch = originalFetch;
        });

        it('handles API errors gracefully when service throws error', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 500,
                json: async () => ({
                    message: 'Internal parsing error'
                })
            });

            const api = new ResumeUploadApi('http://localhost:8080');
            await assert.rejects(
                async () => await api.getResumeQualifications(999),
                /Internal parsing error/
            );

            globalThis.fetch = originalFetch;
        });
    });

    describe('2. Education Rendering (renderExtractedEducation)', () => {
        let controller;

        beforeEach(() => {
            controller = new ResumeUploadController();
        });

        it('renders empty placeholder when no education records exist', () => {
            const container = { innerHTML: '' };
            controller.currentQualificationsData = { education: [] };
            controller.renderExtractedEducation(container);
            assert.match(container.innerHTML, /No education records extracted yet/);
        });

        it('renders education cards with degree, institution, GPA, dates and honors', () => {
            const container = { innerHTML: '' };
            controller.currentQualificationsData = {
                education: [
                    {
                        degree: 'Bachelor of Technology',
                        degreeType: 'BACHELORS',
                        degreeTypeDisplay: 'Bachelors',
                        fieldOfStudy: 'Computer Science & Engineering',
                        institution: 'Indian Institute of Technology, Bombay',
                        location: 'Mumbai, India',
                        rawDateRange: '2017 - 2021',
                        isCurrent: false,
                        grade: '9.4 / 10 CGPA',
                        academicDistinctions: 'Institute Gold Medalist',
                        description: 'Specialization in Systems and Algorithms.',
                        sourceSection: 'EDUCATION',
                        completeness: 'COMPLETE',
                        completenessDisplay: 'Complete',
                        warnings: []
                    },
                    {
                        degree: 'Master of Science',
                        degreeType: 'MASTERS',
                        degreeTypeDisplay: 'Masters',
                        fieldOfStudy: 'Distributed Systems',
                        institution: 'Stanford University',
                        location: 'Stanford, CA',
                        rawDateRange: '2022 - Present',
                        isCurrent: true,
                        completeness: 'COMPLETE',
                        completenessDisplay: 'Complete',
                        warnings: ['Currently enrolled; expected graduation June 2026']
                    }
                ]
            };

            controller.renderExtractedEducation(container);
            assert.match(container.innerHTML, /Bachelor of Technology/);
            assert.match(container.innerHTML, /Computer Science &amp; Engineering/);
            assert.match(container.innerHTML, /Indian Institute of Technology, Bombay/);
            assert.match(container.innerHTML, /9.4 \/ 10 CGPA/);
            assert.match(container.innerHTML, /Institute Gold Medalist/);
            assert.match(container.innerHTML, /Stanford University/);
            assert.match(container.innerHTML, /In Progress/);
            assert.match(container.innerHTML, /Currently enrolled/);
        });
    });

    describe('3. Certification Rendering (renderExtractedCertifications)', () => {
        let controller;

        beforeEach(() => {
            controller = new ResumeUploadController();
        });

        it('renders empty placeholder when no certifications exist', () => {
            const container = { innerHTML: '' };
            controller.currentQualificationsData = { certifications: [] };
            controller.renderExtractedCertifications(container);
            assert.match(container.innerHTML, /No certifications or professional credentials extracted yet/);
        });

        it('renders certification cards with issuer, date, credential link and ID', () => {
            const container = { innerHTML: '' };
            controller.currentQualificationsData = {
                certifications: [
                    {
                        name: 'Certified Kubernetes Administrator (CKA)',
                        issuingOrganization: 'Cloud Native Computing Foundation',
                        rawDateRange: 'Issued Jan 2023 - Expires Jan 2026',
                        status: 'ACTIVE',
                        credentialId: 'LF-cka-99281',
                        credentialUrl: 'https://www.credly.com/badges/cka-99281',
                        description: 'Demonstrates container orchestration proficiency.',
                        sourceSection: 'CERTIFICATIONS',
                        completeness: 'COMPLETE',
                        completenessDisplay: 'Complete',
                        warnings: []
                    }
                ]
            };

            controller.renderExtractedCertifications(container);
            assert.match(container.innerHTML, /Certified Kubernetes Administrator/);
            assert.match(container.innerHTML, /Cloud Native Computing Foundation/);
            assert.match(container.innerHTML, /LF-cka-99281/);
            assert.match(container.innerHTML, /href="https:\/\/www.credly.com\/badges\/cka-99281"/);
            assert.match(container.innerHTML, /Verify Credential/);
        });
    });

    describe('4. Project Rendering (renderExtractedProjects)', () => {
        let controller;

        beforeEach(() => {
            controller = new ResumeUploadController();
        });

        it('renders empty placeholder when no projects exist', () => {
            const container = { innerHTML: '' };
            controller.currentQualificationsData = { projects: [] };
            controller.renderExtractedProjects(container);
            assert.match(container.innerHTML, /No projects extracted yet/);
        });

        it('renders project cards with technologies, responsibilities, and code links', () => {
            const container = { innerHTML: '' };
            controller.currentQualificationsData = {
                projects: [
                    {
                        name: 'Real-Time Fraud Detection Pipeline',
                        status: 'COMPLETED',
                        rawDateRange: 'Jan 2024 - Jun 2024',
                        description: 'Stream processing architecture analyzing financial transactions.',
                        responsibilities: [
                            'Integrated Kafka streaming with Flink stateful operators',
                            'Benchmarked sub-10ms latency under 20k transactions/sec'
                        ],
                        technologies: ['Java 21', 'Apache Flink', 'Apache Kafka', 'PostgreSQL'],
                        projectUrl: 'https://fraud-shield.example.com',
                        repositoryUrl: 'https://github.com/candidate/fraud-shield',
                        demoUrl: 'https://demo.fraud-shield.example.com',
                        completeness: 'COMPLETE',
                        warnings: []
                    }
                ]
            };

            controller.renderExtractedProjects(container);
            assert.match(container.innerHTML, /Real-Time Fraud Detection Pipeline/);
            assert.match(container.innerHTML, /Apache Flink/);
            assert.match(container.innerHTML, /Apache Kafka/);
            assert.match(container.innerHTML, /Integrated Kafka streaming/);
            assert.match(container.innerHTML, /Project Link/);
            assert.match(container.innerHTML, /Source Code/);
            assert.match(container.innerHTML, /Live Demo/);
        });
    });

    describe('5. Language Rendering (renderExtractedLanguages)', () => {
        let controller;

        beforeEach(() => {
            controller = new ResumeUploadController();
        });

        it('renders empty placeholder when no languages exist', () => {
            const container = { innerHTML: '' };
            controller.currentQualificationsData = { languages: [] };
            controller.renderExtractedLanguages(container);
            assert.match(container.innerHTML, /No natural human languages extracted yet/);
        });

        it('renders natural language cards with proficiency and modalities', () => {
            const container = { innerHTML: '' };
            controller.currentQualificationsData = {
                languages: [
                    {
                        language: 'French',
                        proficiency: 'NATIVE',
                        proficiencyDisplay: 'Native / Bilingual',
                        isNative: true,
                        reading: 'Native',
                        writing: 'Native',
                        speaking: 'Native',
                        listening: 'Native'
                    },
                    {
                        language: 'Japanese',
                        proficiency: 'INTERMEDIATE',
                        proficiencyDisplay: 'Intermediate (JLPT N3)',
                        isNative: false,
                        reading: 'Intermediate',
                        speaking: 'Conversational'
                    }
                ]
            };

            controller.renderExtractedLanguages(container);
            assert.match(container.innerHTML, /French/);
            assert.match(container.innerHTML, /\(Native\)/);
            assert.match(container.innerHTML, /Japanese/);
            assert.match(container.innerHTML, /Intermediate/);
            assert.match(container.innerHTML, /Reading: Intermediate/);
            assert.match(container.innerHTML, /Speaking: Conversational/);
        });
    });

    describe('6. Security & Anti-XSS Sanitization', () => {
        let controller;

        beforeEach(() => {
            controller = new ResumeUploadController();
        });

        it('properly escapes malicious HTML tags in education, certs, projects and languages', () => {
            const eduContainer = { innerHTML: '' };
            const certContainer = { innerHTML: '' };
            const projContainer = { innerHTML: '' };
            const langContainer = { innerHTML: '' };

            controller.currentQualificationsData = {
                education: [
                    {
                        degree: '<script>alert("xss-degree")</script>',
                        institution: '<img src=x onerror=alert(1)>',
                        fieldOfStudy: '<b onmouseover=evil()>Malicious Field</b>',
                        grade: '<script>',
                        completeness: 'COMPLETE'
                    }
                ],
                certifications: [
                    {
                        name: '<script>alert("xss-cert")</script>',
                        issuingOrganization: '<svg onload=alert(2)>',
                        completeness: 'COMPLETE'
                    }
                ],
                projects: [
                    {
                        name: '<iframe src="evil.com"></iframe>',
                        technologies: ['<script>evil()</script>'],
                        responsibilities: ['<b onclick="alert(1)">Injected Responsibility</b>'],
                        completeness: 'COMPLETE'
                    }
                ],
                languages: [
                    {
                        language: '<script>alert("lang")</script>',
                        proficiency: 'NATIVE',
                        reading: '<svg onload=evil()>'
                    }
                ]
            };

            controller.renderExtractedEducation(eduContainer);
            assert.doesNotMatch(eduContainer.innerHTML, /<script>alert\("xss-degree"\)<\/script>/);
            assert.match(eduContainer.innerHTML, /&lt;script&gt;alert\(&quot;xss-degree&quot;\)&lt;\/script&gt;/);
            assert.match(eduContainer.innerHTML, /&lt;img src=x onerror=alert\(1\)&gt;/);

            controller.renderExtractedCertifications(certContainer);
            assert.doesNotMatch(certContainer.innerHTML, /<script>alert\("xss-cert"\)<\/script>/);
            assert.match(certContainer.innerHTML, /&lt;svg onload=alert\(2\)&gt;/);

            controller.renderExtractedProjects(projContainer);
            assert.doesNotMatch(projContainer.innerHTML, /<iframe src="evil.com">/);
            assert.match(projContainer.innerHTML, /&lt;iframe src=&quot;evil.com&quot;&gt;&lt;\/iframe&gt;/);

            controller.renderExtractedLanguages(langContainer);
            assert.doesNotMatch(langContainer.innerHTML, /<script>alert\("lang"\)<\/script>/);
            assert.match(langContainer.innerHTML, /&lt;script&gt;alert\(&quot;lang&quot;\)&lt;\/script&gt;/);
        });
    });
});

