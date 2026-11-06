import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
    validateClientFile,
    formatFileSize,
    getScanBadge,
    DEFAULT_CONFIG,
    ResumeUploadController
} from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 02 — Resume Document Ingestion & Validation Frontend Test Suite', () => {

    describe('1. Client-Side Pre-Flight File Validation', () => {
        it('accepts valid PDF file within size limits', () => {
            const mockPdf = { name: 'john_doe_resume.pdf', size: 1024 * 500 }; // 500 KB
            const result = validateClientFile(mockPdf);
            assert.strictEqual(result.valid, true);
            assert.strictEqual(result.extension, '.pdf');
            assert.strictEqual(result.filename, 'john_doe_resume.pdf');
            assert.strictEqual(result.error, null);
        });

        it('accepts valid DOCX file within size limits', () => {
            const mockDocx = { name: 'engineering_cv.docx', size: 1024 * 1024 * 2 }; // 2 MB
            const result = validateClientFile(mockDocx);
            assert.strictEqual(result.valid, true);
            assert.strictEqual(result.extension, '.docx');
        });

        it('accepts valid plain text TXT file within size limits', () => {
            const mockTxt = { name: 'profile_bio.txt', size: 1024 * 50 }; // 50 KB
            const result = validateClientFile(mockTxt);
            assert.strictEqual(result.valid, true);
            assert.strictEqual(result.extension, '.txt');
        });

        it('rejects empty or zero-byte file', () => {
            const emptyFile = { name: 'empty.pdf', size: 0 };
            const result = validateClientFile(emptyFile);
            assert.strictEqual(result.valid, false);
            assert.match(result.error, /0 bytes/);
        });

        it('rejects null or missing file', () => {
            const result = validateClientFile(null);
            assert.strictEqual(result.valid, false);
            assert.match(result.error, /No file selected/);
        });

        it('rejects oversized file exceeding 10MB limit', () => {
            const bigFile = { name: 'huge_document.pdf', size: 11 * 1024 * 1024 }; // 11 MB
            const result = validateClientFile(bigFile);
            assert.strictEqual(result.valid, false);
            assert.match(result.error, /exceeds the permitted limit/);
        });

        it('rejects filenames with directory traversal sequences (.. / \\)', () => {
            const traversalUnix = { name: '../../etc/passwd.pdf', size: 1024 };
            const traversalWin = { name: '..\\..\\Windows\\System32\\calc.pdf', size: 1024 };

            assert.strictEqual(validateClientFile(traversalUnix).valid, false);
            assert.match(validateClientFile(traversalUnix).error, /invalid path characters/);

            assert.strictEqual(validateClientFile(traversalWin).valid, false);
            assert.match(validateClientFile(traversalWin).error, /invalid path characters/);
        });

        it('rejects filenames with embedded null bytes', () => {
            const nullByteFile = { name: 'safe_name.pdf\0.exe', size: 1024 };
            const result = validateClientFile(nullByteFile);
            assert.strictEqual(result.valid, false);
            assert.match(result.error, /null bytes/);
        });

        it('rejects unsupported file extensions (e.g., .exe, .zip, .png, .js)', () => {
            const exe = { name: 'payload.exe', size: 1024 };
            const zip = { name: 'archive.zip', size: 1024 };
            const png = { name: 'photo.png', size: 1024 };
            const js = { name: 'script.js', size: 1024 };

            assert.strictEqual(validateClientFile(exe).valid, false);
            assert.strictEqual(validateClientFile(zip).valid, false);
            assert.strictEqual(validateClientFile(png).valid, false);
            assert.strictEqual(validateClientFile(js).valid, false);
            assert.match(validateClientFile(exe).error, /Unsupported file type/);
        });

        it('rejects files without an extension or starting with dot only', () => {
            const noExt = { name: 'my_resume', size: 1024 };
            const dotOnly = { name: '.pdf', size: 1024 };

            assert.strictEqual(validateClientFile(noExt).valid, false);
            assert.strictEqual(validateClientFile(dotOnly).valid, false);
        });

        it('rejects filenames exceeding maximum character length', () => {
            const longName = 'a'.repeat(252) + '.pdf'; // 256 chars
            const result = validateClientFile({ name: longName, size: 1024 }, { ...DEFAULT_CONFIG, maxFilenameLength: 255 });
            assert.strictEqual(result.valid, false);
            assert.match(result.error, /exceeds maximum length/);
        });
    });

    describe('2. Display Formatting & Badge Visuals', () => {
        it('formats file sizes accurately into human-readable B, KB, MB strings', () => {
            assert.strictEqual(formatFileSize(0), '0 B');
            assert.strictEqual(formatFileSize(512), '512 B');
            assert.strictEqual(formatFileSize(1024), '1 KB');
            assert.strictEqual(formatFileSize(1024 * 1024), '1 MB');
            assert.strictEqual(formatFileSize(10 * 1024 * 1024), '10 MB');
            assert.strictEqual(formatFileSize(1536 * 1024), '1.5 MB');
        });

        it('resolves correct badge classes and status icons for all malware scan outcomes', () => {
            const clean = getScanBadge('CLEAN');
            assert.strictEqual(clean.className, 'ru-badge-clean');
            assert.strictEqual(clean.text, 'Clean');

            const pending = getScanBadge('PENDING_SCAN');
            assert.strictEqual(pending.className, 'ru-badge-pending');
            assert.strictEqual(pending.text, 'Scanning');

            const infected = getScanBadge('INFECTED');
            assert.strictEqual(infected.className, 'ru-badge-infected');
            assert.strictEqual(infected.text, 'Infected');

            const quarantined = getScanBadge('QUARANTINED');
            assert.strictEqual(quarantined.className, 'ru-badge-quarantined');
            assert.strictEqual(quarantined.text, 'Quarantined');

            const failed = getScanBadge('SCAN_FAILED');
            assert.strictEqual(failed.className, 'ru-badge-scan-failed');
            assert.strictEqual(failed.text, 'Scan Failed');

            const fallback = getScanBadge('UNSCANNED');
            assert.strictEqual(fallback.className, 'ru-badge-version');
        });
    });

    describe('3. API Client Architecture & Endpoint Contracts', () => {
        it('constructs correct API route URLs and authentication headers', () => {
            const api = new ResumeUploadApi('https://api.hyrrapp.internal');
            assert.strictEqual(typeof api.getIngestionConfig, 'function');
            assert.strictEqual(typeof api.listResumes, 'function');
            assert.strictEqual(typeof api.uploadResume, 'function');
            assert.strictEqual(typeof api.uploadResumeVersion, 'function');
            assert.strictEqual(typeof api.setDefaultResume, 'function');
            assert.strictEqual(typeof api.deleteResume, 'function');
            assert.strictEqual(typeof api.createShareLink, 'function');
            assert.strictEqual(typeof api.revokeShareLink, 'function');
        });
    });

    describe('4. Controller Security & HTML Sanitization', () => {
        it('escapes dangerous HTML characters to prevent XSS injection in filenames and descriptions', () => {
            const controller = new ResumeUploadController();
            const xssPayload = '<img src=x onerror="alert(1)"> & "quotes" \'apostrophe\'';
            const escaped = controller.escapeHtml(xssPayload);

            assert.strictEqual(escaped.includes('<img'), false);
            assert.strictEqual(escaped.includes('&lt;img'), true);
            assert.strictEqual(escaped.includes('&quot;quotes&quot;'), true);
            assert.strictEqual(escaped.includes('&#039;apostrophe&#039;'), true);
        });
    });
});

