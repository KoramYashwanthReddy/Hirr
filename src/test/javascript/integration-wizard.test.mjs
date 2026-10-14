import test from 'node:test';
import assert from 'node:assert/strict';
import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';

test('Universal Add Integration Wizard Frontend Contract & Core Logic (Module 06)', async (t) => {

    await t.test('IntegrationCoreApi provides all 10 Module 06 Wizard endpoints', () => {
        assert.equal(typeof IntegrationCoreApi.createWizardSession, 'function');
        assert.equal(typeof IntegrationCoreApi.getWizardSession, 'function');
        assert.equal(typeof IntegrationCoreApi.selectWizardProvider, 'function');
        assert.equal(typeof IntegrationCoreApi.selectWizardScope, 'function');
        assert.equal(typeof IntegrationCoreApi.getWizardRequirements, 'function');
        assert.equal(typeof IntegrationCoreApi.submitWizardConfiguration, 'function');
        assert.equal(typeof IntegrationCoreApi.authorizeWizardProvider, 'function');
        assert.equal(typeof IntegrationCoreApi.validateWizardConnection, 'function');
        assert.equal(typeof IntegrationCoreApi.completeWizardSetup, 'function');
        assert.equal(typeof IntegrationCoreApi.cancelWizardSession, 'function');
    });

    await t.test('createWizardSession issues POST to /api/v1/integrations/wizard/sessions', async () => {
        let capturedUrl = null;
        let capturedMethod = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            return {
                sessionId: 'wiz-session-uuid-1234',
                stage: 'SELECT_PROVIDER',
                status: 'ACTIVE'
            };
        };

        try {
            const res = await IntegrationCoreApi.createWizardSession();
            assert.equal(capturedUrl, '/api/v1/integrations/wizard/sessions');
            assert.equal(capturedMethod, 'POST');
            assert.equal(res.sessionId, 'wiz-session-uuid-1234');
            assert.equal(res.stage, 'SELECT_PROVIDER');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('selectWizardProvider sends PUT with providerId payload', async () => {
        let capturedUrl = null;
        let capturedBody = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedBody = JSON.parse(options.body);
            return {
                sessionId: 'wiz-session-uuid-1234',
                providerId: 10,
                stage: 'SELECT_SCOPE'
            };
        };

        try {
            const res = await IntegrationCoreApi.selectWizardProvider('wiz-session-uuid-1234', 10);
            assert.equal(capturedUrl, '/api/v1/integrations/wizard/sessions/wiz-session-uuid-1234/provider');
            assert.equal(capturedBody.providerId, 10);
            assert.equal(res.stage, 'SELECT_SCOPE');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('selectWizardScope sends PUT with scope and optional companyId', async () => {
        let capturedUrl = null;
        let capturedBody = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedBody = JSON.parse(options.body);
            return {
                sessionId: 'wiz-session-uuid-1234',
                scope: 'COMPANY',
                companyId: 42,
                stage: 'REVIEW_REQUIREMENTS'
            };
        };

        try {
            const res = await IntegrationCoreApi.selectWizardScope('wiz-session-uuid-1234', 'COMPANY', 42);
            assert.equal(capturedUrl, '/api/v1/integrations/wizard/sessions/wiz-session-uuid-1234/scope');
            assert.equal(capturedBody.scope, 'COMPANY');
            assert.equal(capturedBody.companyId, 42);
            assert.equal(res.stage, 'REVIEW_REQUIREMENTS');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('submitWizardConfiguration serializes safe JSON configuration and instanceName', async () => {
        let capturedUrl = null;
        let capturedBody = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedBody = JSON.parse(options.body);
            return {
                sessionId: 'wiz-session-uuid-1234',
                instanceName: 'Engineering Slack Alerts',
                stage: 'AUTHORIZE_PROVIDER'
            };
        };

        try {
            const config = { webhookUrl: 'https://hooks.slack.com/services/123/456', channel: '#recruiting' };
            const res = await IntegrationCoreApi.submitWizardConfiguration('wiz-session-uuid-1234', config, 'Engineering Slack Alerts');
            assert.equal(capturedUrl, '/api/v1/integrations/wizard/sessions/wiz-session-uuid-1234/configuration');
            assert.equal(capturedBody.instanceName, 'Engineering Slack Alerts');
            assert.equal(capturedBody.configuration.channel, '#recruiting');
            assert.equal(res.stage, 'AUTHORIZE_PROVIDER');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('validateWizardConnection issues POST and verifies connection status', async () => {
        let capturedUrl = null;
        let capturedMethod = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            return {
                sessionId: 'wiz-session-uuid-1234',
                validationStatus: 'PASSED',
                validationMessage: 'Successfully connected and verified.',
                stage: 'REVIEW_CONFIRM'
            };
        };

        try {
            const res = await IntegrationCoreApi.validateWizardConnection('wiz-session-uuid-1234');
            assert.equal(capturedUrl, '/api/v1/integrations/wizard/sessions/wiz-session-uuid-1234/validate');
            assert.equal(capturedMethod, 'POST');
            assert.equal(res.validationStatus, 'PASSED');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('completeWizardSetup requires confirmed flag and transitions to COMPLETED', async () => {
        let capturedUrl = null;
        let capturedBody = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedBody = JSON.parse(options.body);
            return {
                sessionId: 'wiz-session-uuid-1234',
                status: 'COMPLETED',
                stage: 'COMPLETE_SETUP',
                connectedInstanceId: 99
            };
        };

        try {
            const res = await IntegrationCoreApi.completeWizardSetup('wiz-session-uuid-1234', 'Production Slack', true);
            assert.equal(capturedUrl, '/api/v1/integrations/wizard/sessions/wiz-session-uuid-1234/complete');
            assert.equal(capturedBody.confirmed, true);
            assert.equal(capturedBody.instanceName, 'Production Slack');
            assert.equal(res.status, 'COMPLETED');
            assert.equal(res.connectedInstanceId, 99);
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('cancelWizardSession issues DELETE to remove temporary resources', async () => {
        let capturedUrl = null;
        let capturedMethod = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            return {
                sessionId: 'wiz-session-uuid-1234',
                status: 'CANCELLED'
            };
        };

        try {
            const res = await IntegrationCoreApi.cancelWizardSession('wiz-session-uuid-1234');
            assert.equal(capturedUrl, '/api/v1/integrations/wizard/sessions/wiz-session-uuid-1234');
            assert.equal(capturedMethod, 'DELETE');
            assert.equal(res.status, 'CANCELLED');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });
});
