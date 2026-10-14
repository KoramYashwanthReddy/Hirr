import test from 'node:test';
import assert from 'node:assert/strict';
import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';

test('Module 15 delivery API client contracts', async (t) => {
    await t.test('queues SMTP test mail with only the documented recipient field', async () => {
        const original = IntegrationCoreApi.request;
        let url; let options;
        IntegrationCoreApi.request = async (candidateUrl, candidateOptions) => { url = candidateUrl; options = candidateOptions; return { id: 7, status: 'QUEUED' }; };
        try {
            const result = await IntegrationCoreApi.sendTestEmail(41, 'person@example.com');
            assert.equal(url, '/api/v1/integrations/instances/41/deliveries/test-email');
            assert.equal(options.method, 'POST');
            assert.deepEqual(JSON.parse(options.body), { recipient: 'person@example.com' });
            assert.equal(result.status, 'QUEUED');
        } finally { IntegrationCoreApi.request = original; }
    });

    await t.test('queues Slack test messages with only the documented channel field', async () => {
        const original = IntegrationCoreApi.request;
        let url; let options;
        IntegrationCoreApi.request = async (candidateUrl, candidateOptions) => { url = candidateUrl; options = candidateOptions; return { id: 8, status: 'QUEUED' }; };
        try {
            await IntegrationCoreApi.sendTestMessage(42, '#recruiting-alerts');
            assert.equal(url, '/api/v1/integrations/instances/42/deliveries/test-message');
            assert.deepEqual(JSON.parse(options.body), { channel: '#recruiting-alerts' });
        } finally { IntegrationCoreApi.request = original; }
    });

    await t.test('retrieves paginated, instance-scoped delivery history and one delivery', async () => {
        const original = IntegrationCoreApi.request;
        const calls = [];
        IntegrationCoreApi.request = async (url) => { calls.push(url); return { content: [] }; };
        try {
            await IntegrationCoreApi.getDeliveryHistory(9, 2, 25);
            await IntegrationCoreApi.getDelivery(9, 88);
            assert.deepEqual(calls, [
                '/api/v1/integrations/instances/9/deliveries?page=2&size=25',
                '/api/v1/integrations/instances/9/deliveries/88'
            ]);
        } finally { IntegrationCoreApi.request = original; }
    });
});
