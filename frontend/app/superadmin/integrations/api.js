/**
 * HYRR Super Admin - Integrations API Layer
 * Feature: static/app/superadmin/integrations/
 */
window.IntegrationsAPI = (function() {
    const BASE_URL = '/api/super-admin/integrations';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    const defaultIntegrations = [
        {
            id: 1,
            name: 'Google OAuth 2.0',
            category: 'Authentication',
            status: 'Connected',
            env: 'Production',
            lastSync: '2 minutes ago',
            health: '99.99%',
            updated: '22/09/2026',
            provider: 'Google',
            desc: 'Authentication provider for user login and Google services.',
            clientId: '••••••••••••9X42',
            clientSecret: '••••••••••••••••',
            redirectUri: 'https://api.hyrrapp.com/auth/google/callback',
            lastTest: '22/09/2026, 10:42 PM',
            healthStatus: 'Operational',
            scopes: ['openid', 'email', 'profile'],
            logoSvg: `<svg width="18" height="18" viewBox="0 0 24 24"><path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"/><path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"/><path fill="#FBBC05" d="M5.84 14.1c-.22-.66-.35-1.36-.35-2.1s.13-1.44.35-2.1V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.62z"/><path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z"/></svg>`
        },
        {
            id: 2,
            name: 'PostgreSQL Database',
            category: 'Database',
            status: 'Connected',
            env: 'Production',
            lastSync: '30 seconds ago',
            health: '99.95%',
            updated: '22/09/2026',
            provider: 'Postgres',
            desc: 'Primary relational database for storage and data persistence.',
            clientId: 'db_prod_hyrr_user',
            clientSecret: '••••••••••••••••',
            redirectUri: 'postgres://db.internal.hyrrapp.com:5432/hyrr_prod',
            lastTest: '22/09/2026, 09:12 PM',
            healthStatus: 'Operational',
            scopes: ['read', 'write', 'admin'],
            logoSvg: `<svg width="18" height="18" fill="#336791" viewBox="0 0 24 24"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z"/></svg>`
        },
        {
            id: 3,
            name: 'SMTP / Email Gateway',
            category: 'Email & Messaging',
            status: 'Connected',
            env: 'Production',
            lastSync: '5 minutes ago',
            health: '99.92%',
            updated: '21/09/2026',
            provider: 'SendGrid',
            desc: 'Transactional and marketing email delivery gateway service.',
            clientId: 'SG.api_key_hyrr_prod',
            clientSecret: '••••••••••••••••',
            redirectUri: 'smtp.sendgrid.net:587',
            lastTest: '21/09/2026, 06:30 PM',
            healthStatus: 'Operational',
            scopes: ['mail.send', 'templates.read'],
            logoSvg: `<svg width="18" height="18" fill="#1A82E2" viewBox="0 0 24 24"><path d="M20 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 4l-8 5-8-5V6l8 5 8-5v2z"/></svg>`
        },
        {
            id: 4,
            name: 'Google Calendar',
            category: 'Calendar',
            status: 'Configuration Required',
            env: 'Production',
            lastSync: '-',
            health: '82.4%',
            updated: '20/09/2026',
            provider: 'Google',
            desc: 'Calendar sync for automated interview scheduling and invites.',
            clientId: '••••••••••••1B90',
            clientSecret: '••••••••••••••••',
            redirectUri: 'https://api.hyrrapp.com/auth/calendar/callback',
            lastTest: '20/09/2026, 11:12 AM',
            healthStatus: 'Needs Re-auth',
            scopes: ['calendar.events', 'calendar.readonly'],
            logoSvg: `<svg width="18" height="18" fill="#4285F4" viewBox="0 0 24 24"><path d="M19 4h-1V2h-2v2H8V2H6v2H5c-1.11 0-1.99.9-1.99 2L3 20c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 16H5V10h14v10zm0-12H5V6h14v2z"/></svg>`
        },
        {
            id: 5,
            name: 'Cloud Storage (AWS S3)',
            category: 'Storage',
            status: 'Disconnected',
            env: 'Staging',
            lastSync: '-',
            health: '0%',
            updated: '18/09/2026',
            provider: 'AWS',
            desc: 'Object storage for resumes, candidate attachments, and documents.',
            clientId: 'AKIAIOSFODNN7EXAMPLE',
            clientSecret: '••••••••••••••••',
            redirectUri: 's3://hyrr-staging-uploads',
            lastTest: '18/09/2026, 03:20 PM',
            healthStatus: 'Connection Failed',
            scopes: ['s3:PutObject', 's3:GetObject'],
            logoSvg: `<svg width="18" height="18" fill="#FF9900" viewBox="0 0 24 24"><path d="M19.35 10.04C18.67 6.59 15.64 4 12 4 9.11 4 6.6 5.64 5.35 8.04 2.34 8.36 0 10.91 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96z"/></svg>`
        },
        {
            id: 6,
            name: 'Stripe Payments',
            category: 'Payments',
            status: 'Connected',
            env: 'Production',
            lastSync: '10 minutes ago',
            health: '99.98%',
            updated: '18/09/2026',
            provider: 'Stripe',
            desc: 'Billing provider for tenant subscriptions and enterprise invoicing.',
            clientId: 'pk_live_51HyrrStripeKey',
            clientSecret: '••••••••••••••••',
            redirectUri: 'https://api.hyrrapp.com/webhooks/stripe',
            lastTest: '18/09/2026, 11:00 AM',
            healthStatus: 'Operational',
            scopes: ['charges', 'subscriptions', 'customers'],
            logoSvg: `<svg width="18" height="18" fill="#635BFF" viewBox="0 0 24 24"><path d="M13.976 9.15c-2.172-.806-3.356-1.426-3.356-2.409 0-.831.683-1.305 1.901-1.305 2.227 0 4.515.858 6.09 1.631l.89-4.332C17.753 1.83 15.344 1.1 12.871 1.1 7.747 1.1 4.254 3.84 4.254 8.163c0 4.965 4.316 6.136 7.425 7.18 2.227.75 3.011 1.487 3.011 2.454 0 1.047-.947 1.572-2.316 1.572-2.28 0-5.11-1.047-6.938-2.02l-.947 4.41c1.947 1.047 4.775 1.83 7.552 1.83 5.372 0 8.784-2.54 8.784-7.07 0-4.992-4.149-6.046-6.849-7.169z"/></svg>`
        },
        {
            id: 7,
            name: 'OpenAI',
            category: 'AI Services',
            status: 'Connected',
            env: 'Production',
            lastSync: '15 minutes ago',
            health: '99.90%',
            updated: '17/09/2026',
            provider: 'OpenAI',
            desc: 'AI LLM service for resume parsing, job descriptions, and candidate matching.',
            clientId: 'sk-proj-hyrr-openai-key',
            clientSecret: '••••••••••••••••',
            redirectUri: 'https://api.openai.com/v1',
            lastTest: '17/09/2026, 04:15 PM',
            healthStatus: 'Operational',
            scopes: ['gpt-4o', 'text-embedding-3-small'],
            logoSvg: `<svg width="18" height="18" fill="#10A37F" viewBox="0 0 24 24"><path d="M22.2819 9.8211a5.9847 5.9847 0 0 0-.5157-4.9108 6.0462 6.0462 0 0 0-6.5098-2.9A6.0651 6.0651 0 0 0 4.9807 4.1818a5.9847 5.9847 0 0 0-3.9977 2.9 6.0462 6.0462 0 0 0 .7427 7.0966 5.98 5.98 0 0 0 .511 4.9107 6.051 6.051 0 0 0 6.5146 2.9001A5.9847 5.9847 0 0 0 13.259 23.5a6.0557 6.0557 0 0 0 5.7607-4.1818 5.9847 5.9847 0 0 0 3.9977-2.9 6.0557 6.0557 0 0 0-.7355-6.5971z"/></svg>`
        },
        {
            id: 8,
            name: 'Platform Webhooks',
            category: 'Webhooks',
            status: 'Degraded',
            env: 'Production',
            lastSync: '1 hour ago',
            health: '91.2%',
            updated: '16/09/2026',
            provider: 'Hyrr Webhooks',
            desc: 'Outbound HTTP webhook notifications dispatcher for platform events.',
            clientId: 'whsec_hyrr_prod_secret',
            clientSecret: '••••••••••••••••',
            redirectUri: 'https://api.hyrrapp.com/webhooks/dispatch',
            lastTest: '16/09/2026, 02:00 PM',
            healthStatus: 'Intermittent Retries',
            scopes: ['events.all', 'retries.auto'],
            logoSvg: `<svg width="18" height="18" fill="#6366F1" viewBox="0 0 24 24"><path d="M13 10V3L4 14h7v7l9-11h-7z"/></svg>`
        }
    ];

        async fetchIntegrations() {
            try {
                const res = await fetch(`${BASE_URL}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch integrations');
                const data = await res.json();
                return data.data || defaultIntegrations;
            } catch (err) {
                return defaultIntegrations;
            }
        },

        async fetchInboundWebhooks(page = 0, size = 20, provider = '', status = '') {
            try {
                const params = new URLSearchParams({ page: String(page), size: String(size) });
                if (provider) params.set('provider', provider);
                if (status) params.set('status', status);
                const res = await fetch(`/api/v1/integrations/webhooks/inbound/events?${params.toString()}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch inbound webhooks');
                const json = await res.json();
                return json.data || { content: [] };
            } catch (err) {
                console.warn('Failed fetching inbound webhooks:', err);
                return { content: [] };
            }
        },

        async fetchInboundWebhookStats() {
            try {
                const res = await fetch('/api/v1/integrations/webhooks/inbound/stats', { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch webhook stats');
                const json = await res.json();
                return json.data || null;
            } catch (err) {
                console.warn('Failed fetching inbound webhook stats:', err);
                return null;
            }
        },

        async replayInboundWebhook(id) {
            try {
                const res = await fetch(`/api/v1/integrations/webhooks/inbound/events/${id}/replay`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error('Failed to replay inbound webhook');
                return await res.json();
            } catch (err) {
                console.warn('Failed replaying inbound webhook:', err);
                return null;
            }
        }
    };
})();
