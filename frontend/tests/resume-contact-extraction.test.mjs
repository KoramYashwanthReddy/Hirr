import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 07 — Candidate Contact & Personal Information Extraction Frontend Test Suite', () => {

    describe('1. Contact Extraction API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeContact sends GET request and retrieves contact extraction payload', async () => {
            const mockContact = {
                id: 1,
                resumeVersionId: 10,
                documentId: 101,
                candidateId: 5,
                fullName: 'Jane Doe',
                firstName: 'Jane',
                lastName: 'Doe',
                primaryEmail: 'jane.doe@example.com',
                additionalEmails: ['jdoe.work@example.com'],
                primaryPhone: '+1-555-0199',
                phoneCountryCode: '+1',
                additionalPhones: [],
                city: 'San Francisco',
                stateOrRegion: 'CA',
                country: 'United States',
                postalCode: '94105',
                formattedLocation: 'San Francisco, CA 94105, United States',
                linkedinUrl: 'https://linkedin.com/in/janedoe',
                githubUrl: 'https://github.com/janedoe',
                portfolioUrl: 'https://janedoe.dev',
                websiteUrl: 'https://janedoe.com',
                status: 'COMPLETED',
                statusDisplay: 'Contact information extracted successfully',
                fieldsExtractedCount: 8,
                missingFields: [],
                ambiguousFields: [],
                warnings: [],
                durationMs: 32
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/contact');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockContact
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeContact(101);
            assert.strictEqual(result.fullName, 'Jane Doe');
            assert.strictEqual(result.primaryEmail, 'jane.doe@example.com');
            assert.strictEqual(result.primaryPhone, '+1-555-0199');
            assert.strictEqual(result.city, 'San Francisco');
            assert.strictEqual(result.linkedinUrl, 'https://linkedin.com/in/janedoe');
            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.fieldsExtractedCount, 8);

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionContact sends GET request for specific version number', async () => {
            const mockVersionContact = {
                id: 2,
                resumeVersionId: 20,
                documentId: 101,
                fullName: 'Jane Doe Updated',
                primaryEmail: 'jane.updated@example.com',
                status: 'COMPLETED'
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/2/contact');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockVersionContact
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionContact(101, 2);
            assert.strictEqual(result.fullName, 'Jane Doe Updated');
            assert.strictEqual(result.primaryEmail, 'jane.updated@example.com');

            globalThis.fetch = originalFetch;
        });

        it('extractResumeContact triggers POST request and returns extraction result', async () => {
            const mockExtracted = {
                id: 3,
                status: 'COMPLETED_WITH_WARNINGS',
                fieldsExtractedCount: 4,
                warnings: ['Candidate name could not be reliably extracted from resume header']
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/extract-contact');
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
            const result = await api.extractResumeContact(101);
            assert.strictEqual(result.status, 'COMPLETED_WITH_WARNINGS');
            assert.strictEqual(result.warnings.length, 1);

            globalThis.fetch = originalFetch;
        });
    });

    describe('2. Controller Contact UI State & Contact Card Rendering', () => {
        it('initializes with currentContactData as null', () => {
            const controller = new ResumeUploadController({});
            assert.strictEqual(controller.currentContactData, null);
            assert.strictEqual(controller.activeExtractionTab, 'normalized');
        });

        it('renderExtractedContact produces empty state placeholder when no contact data exists', () => {
            const controller = new ResumeUploadController({});
            const mockContainer = { innerHTML: '' };
            controller.renderExtractedContact(mockContainer);
            assert.match(mockContainer.innerHTML, /No contact information extracted yet/);
        });

        it('renderExtractedContact correctly renders personal identity, contact channels, and links', () => {
            const controller = new ResumeUploadController({});
            controller.currentContactData = {
                fullName: 'Alice Walker',
                firstName: 'Alice',
                lastName: 'Walker',
                primaryEmail: 'alice@example.com',
                additionalEmails: ['alice.backup@example.com'],
                primaryPhone: '+1-202-555-0147',
                phoneCountryCode: '+1',
                city: 'Washington',
                stateOrRegion: 'DC',
                country: 'United States',
                postalCode: '20001',
                formattedLocation: 'Washington, DC 20001, United States',
                linkedinUrl: 'https://linkedin.com/in/alicewalker',
                githubUrl: 'https://github.com/alicewalker',
                portfolioUrl: 'https://alicewalker.dev',
                websiteUrl: 'https://alicewalker.com',
                status: 'COMPLETED',
                statusDisplay: 'Extracted',
                fieldsExtractedCount: 8,
                missingFields: [],
                ambiguousFields: []
            };

            const mockContainer = { innerHTML: '' };
            controller.renderExtractedContact(mockContainer);

            assert.match(mockContainer.innerHTML, /Alice Walker/);
            assert.match(mockContainer.innerHTML, /alice@example.com/);
            assert.match(mockContainer.innerHTML, /alice.backup@example.com/);
            assert.match(mockContainer.innerHTML, /\+1-202-555-0147/);
            assert.match(mockContainer.innerHTML, /Washington, DC 20001, United States/);
            assert.match(mockContainer.innerHTML, /linkedin.com\/in\/alicewalker/);
            assert.match(mockContainer.innerHTML, /github.com\/alicewalker/);
            assert.match(mockContainer.innerHTML, /alicewalker.dev/);
            assert.match(mockContainer.innerHTML, /alicewalker.com/);
            assert.match(mockContainer.innerHTML, /ru-contact-card/);
            assert.match(mockContainer.innerHTML, /ru-contact-link-pill/);
        });

        it('renderVersionsList displays Contact chip when contactStatus is available', () => {
            const controller = new ResumeUploadController({});
            const mockContainer = { innerHTML: '', querySelectorAll: () => [] };

            const origGetEl = globalThis.document ? globalThis.document.getElementById : undefined;
            if (!globalThis.document) {
                globalThis.document = {
                    getElementById: (id) => id === 'ru-versions-list' ? mockContainer : null
                };
            }

            controller.renderVersionsList([
                {
                    versionNumber: 3,
                    isCurrent: true,
                    fileName: 'resume_v3.pdf',
                    fileSize: 2048,
                    mimeType: 'application/pdf',
                    processingStatus: 'COMPLETED',
                    sectionsCount: 6,
                    contactStatus: 'COMPLETED'
                }
            ]);

            assert.match(mockContainer.innerHTML, /Contact: COMPLETED/);

            if (origGetEl) {
                globalThis.document.getElementById = origGetEl;
            } else {
                delete globalThis.document;
            }
        });
    });
});

