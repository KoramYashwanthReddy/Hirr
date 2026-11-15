import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 27: Guided Support Request Creation Frontend Governance Tests', () => {
    const catalogPath = path.resolve('src/main/resources/architecture/guided-ticket-creation-catalog.json');
    const helpHtmlPath = path.resolve('frontend/app/user/help/help.html');
    const helpJsPath = path.resolve('frontend/app/user/help/help.js');
    const apiClientPath = path.resolve('frontend/app/user/help/guided-ticket-creation.api.js');

    it('should have a valid architectural catalog defining guided ticket creation invariants', () => {
        assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');
        const raw = fs.readFileSync(catalogPath, 'utf-8');
        const catalog = JSON.parse(raw);
        assert.equal(catalog.module, 'MODULE_27');
        assert.equal(catalog.phase, 'PHASE_6_CUSTOMER_SUPPORT_EXPERIENCE');
        assert.ok(Array.isArray(catalog.workflowSteps), 'workflowSteps must be an array');
        assert.equal(catalog.workflowSteps.length, 5);
        assert.equal(catalog.idempotencyPolicy.operationType, 'SUPPORT_TICKET_CREATION');
        assert.equal(catalog.idempotencyPolicy.conflictStrategy, 'REJECT_WITH_409');
    });

    it('should have guided ticket creation API client with configuration, dynamic custom fields, and submit endpoints', () => {
        assert.ok(fs.existsSync(apiClientPath), 'API client must exist');
        const clientCode = fs.readFileSync(apiClientPath, 'utf-8');
        assert.ok(clientCode.includes('/api/v1/support/ticket-requests/configuration'), 'Must call configuration API');
        assert.ok(clientCode.includes('/api/v1/support/ticket-requests/custom-fields'), 'Must call custom-fields API');
        assert.ok(clientCode.includes('/api/v1/support/ticket-requests/guided-submit'), 'Must call guided-submit API');
        assert.ok(clientCode.includes('Idempotency-Key'), 'Must propagate Idempotency-Key header');
    });

    it('should have 5-step guided wizard and review modal in help.html', () => {
        assert.ok(fs.existsSync(helpHtmlPath), 'help.html must exist');
        const html = fs.readFileSync(helpHtmlPath, 'utf-8');
        assert.ok(html.includes('id="hlp-guided-ticket-form"'), 'Guided ticket form must exist');
        assert.ok(html.includes('id="wizard-step-1"'), 'Step 1 Request Context must exist');
        assert.ok(html.includes('id="wizard-step-2"'), 'Step 2 Category must exist');
        assert.ok(html.includes('id="wizard-step-3"'), 'Step 3 Description must exist');
        assert.ok(html.includes('id="wizard-step-4"'), 'Step 4 Custom fields must exist');
        assert.ok(html.includes('id="wizard-step-5"'), 'Step 5 Review must exist');
        assert.ok(html.includes('id="wizard-step-success"'), 'Success screen must exist');
        assert.ok(html.includes('id="hlp-stepper-progress"'), 'Progress bar must exist');
    });

    it('should have help.js implementing step validation, review step population, and idempotency key creation', () => {
        assert.ok(fs.existsSync(helpJsPath), 'help.js must exist');
        const js = fs.readFileSync(helpJsPath, 'utf-8');
        assert.ok(js.includes('fetchGuidedTicketConfig'), 'Must import fetchGuidedTicketConfig');
        assert.ok(js.includes('submitGuidedTicketRequest'), 'Must import submitGuidedTicketRequest');
        assert.ok(js.includes('goToWizardStep'), 'Must have step switcher');
        assert.ok(js.includes('validateStep'), 'Must have step validator');
        assert.ok(js.includes('populateReviewStep'), 'Must populate review summary');
        assert.ok(js.includes('currentIdempotencyKey'), 'Must generate idempotency key');
    });
});

