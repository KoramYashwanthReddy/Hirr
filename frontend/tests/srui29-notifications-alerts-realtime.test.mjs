import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '..', '..');

const CANONICAL_SUPPORT_ROLES = [
    { role: 'SUPPORT_AGENT', dir: 'support-agent' },
    { role: 'SUPPORT_TEAM_LEAD', dir: 'support-team-lead' },
    { role: 'SUPPORT_MANAGER', dir: 'support-manager' },
    { role: 'SUPPORT_ADMIN', dir: 'support-admin' },
    { role: 'TECHNICAL_SUPPORT_SPECIALIST', dir: 'technical-support-specialist' },
    { role: 'BILLING_SUPPORT_SPECIALIST', dir: 'billing-support-specialist' },
    { role: 'TRUST_SAFETY_SPECIALIST', dir: 'trust-safety-specialist' },
    { role: 'ESCALATION_MANAGER', dir: 'escalation-manager' },
    { role: 'CUSTOMER_SUCCESS_MANAGER', dir: 'customer-success-manager' },
    { role: 'SUPPORT_QUALITY_AUDITOR', dir: 'support-quality-auditor' }
];

describe('SRUI-29: Support Role Real-Time Notifications, Alerts & Interactive UI Integration', () => {

    describe('Backend Notification Architecture & Contracts', () => {
        it('NotificationController exposes real REST endpoints and SSE stream', () => {
            const controllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java');
            assert.ok(fs.existsSync(controllerPath), 'NotificationController.java must exist');

            const content = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(content.includes('/api/v1/notifications') || content.includes('/api/notifications'), 'Must expose notifications endpoint');
            assert.ok(content.includes('/unread-count'), 'Must expose /unread-count');
            assert.ok(content.includes('/stream-ticket'), 'Must expose /stream-ticket');
            assert.ok(content.includes('/stream'), 'Must expose /stream SSE endpoint');
            assert.ok(content.includes('markAsRead') || content.includes('/{id}/read'), 'Must support marking as read');
            assert.ok(content.includes('read-all'), 'Must support mark-all-read');
            assert.ok(content.includes('SseEmitter'), 'Must utilize SseEmitter for real-time push');
        });

        it('NotificationResponse DTO contains complete alert metadata', () => {
            const dtoPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/notification/dto/NotificationResponse.java');
            assert.ok(fs.existsSync(dtoPath), 'NotificationResponse.java must exist');

            const content = fs.readFileSync(dtoPath, 'utf8');
            assert.ok(content.includes('private Long id;'), 'Must have id');
            assert.ok(content.includes('private NotificationType type;'), 'Must have type');
            assert.ok(content.includes('private String title;'), 'Must have title');
            assert.ok(content.includes('private String message;'), 'Must have message');
            assert.ok(content.includes('private NotificationStatus status;'), 'Must have status');
            assert.ok(content.includes('relatedResourceId'), 'Must have relatedResourceId for ticket deep-linking');
        });
    });

    describe('All 10 Canonical Roles Include Shared Support Navigation with Notifications', () => {
        for (const item of CANONICAL_SUPPORT_ROLES) {
            it(`Role ${item.role} workspace integrates shared support navigation and styles`, () => {
                const htmlPath = path.join(rootDir, 'frontend', 'app', item.dir, 'index.html');
                assert.ok(fs.existsSync(htmlPath), `Workspace HTML must exist for ${item.role}`);

                const html = fs.readFileSync(htmlPath, 'utf8');
                assert.ok(html.includes('ticket-portal-header'), `${item.role} must contain .ticket-portal-header`);

                // Check script file for navigation integration
                const scriptPath = path.join(rootDir, 'frontend', 'app', item.dir, 'script.js');
                const appScriptPath = path.join(rootDir, 'frontend', 'app', item.dir, `${item.dir.replace(/-/g, '')}.js`);
                const resolvedScript = fs.existsSync(scriptPath) ? scriptPath : (fs.existsSync(appScriptPath) ? appScriptPath : null);

                assert.ok(resolvedScript, `Workspace script must exist for ${item.role}`);
                const scriptContent = fs.readFileSync(resolvedScript, 'utf8');
                assert.ok(
                    scriptContent.includes('support-nav') || html.includes('support-nav'),
                    `${item.role} must load support-nav`
                );
            });
        }
    });

    describe('Support Navigation Notification Component Implementation', () => {
        const navJsPath = path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.js');
        const navCssPath = path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.css');

        it('support-nav.js implements complete notification component lifecycle', () => {
            assert.ok(fs.existsSync(navJsPath), 'support-nav.js must exist');
            const js = fs.readFileSync(navJsPath, 'utf8');

            // Key functions
            assert.ok(js.includes('initSupportNotifications'), 'Must implement initSupportNotifications');
            assert.ok(js.includes('fetchUnreadCount'), 'Must implement fetchUnreadCount');
            assert.ok(js.includes('fetchNotificationList'), 'Must implement fetchNotificationList');
            assert.ok(js.includes('markNotificationRead'), 'Must implement markNotificationRead');
            assert.ok(js.includes('markNotificationUnread'), 'Must implement markNotificationUnread');
            assert.ok(js.includes('markAllNotificationsRead'), 'Must implement markAllNotificationsRead');
            assert.ok(js.includes('connectRealtimeNotifications'), 'Must implement connectRealtimeNotifications');
            assert.ok(js.includes('cleanupNotifications'), 'Must implement cleanupNotifications');

            // Notification DOM Elements
            assert.ok(js.includes('support-notification-bell-wrapper'), 'Must inject bell wrapper');
            assert.ok(js.includes('btn-support-notifications'), 'Must create bell button');
            assert.ok(js.includes('badge-support-notifications-count'), 'Must create unread count badge');
            assert.ok(js.includes('panel-support-notifications'), 'Must create notification dropdown panel');
            assert.ok(js.includes('support-notification-list'), 'Must create notification list container');
            assert.ok(js.includes('btn-support-mark-all-read'), 'Must provide mark-all-read button');
            assert.ok(js.includes('support-realtime-status-indicator'), 'Must provide realtime live indicator');

            // Real backend endpoints
            assert.ok(js.includes('/api/v1/notifications/unread-count'), 'Must call /api/v1/notifications/unread-count');
            assert.ok(js.includes('/api/v1/notifications/stream-ticket'), 'Must call /api/v1/notifications/stream-ticket');
            assert.ok(js.includes('/api/v1/notifications/stream?ticket='), 'Must connect to /api/v1/notifications/stream SSE');
            assert.ok(js.includes('/api/v1/notifications/read-all'), 'Must call /api/v1/notifications/read-all');

            // Screen reader announcements & security
            assert.ok(js.includes('announceToScreenReader'), 'Must announce alerts to assistive tech');
            assert.ok(js.includes('escapeHtml'), 'Must escape notification contents against XSS');
            assert.ok(js.includes('cleanupNotifications'), 'Must cleanup SSE and timers on logout/unload');
        });

        it('support-nav.css defines responsive notification styling and accessibility rings', () => {
            assert.ok(fs.existsSync(navCssPath), 'support-nav.css must exist');
            const css = fs.readFileSync(navCssPath, 'utf8');

            assert.ok(css.includes('.support-notification-bell-wrapper'), 'Must style bell wrapper');
            assert.ok(css.includes('.support-notification-btn'), 'Must style bell button');
            assert.ok(css.includes('.support-notification-badge'), 'Must style notification badge');
            assert.ok(css.includes('.support-notification-panel'), 'Must style dropdown panel');
            assert.ok(css.includes('.support-notification-item'), 'Must style notification item');
            assert.ok(css.includes('.support-notification-item.unread'), 'Must style unread notification items');
            assert.ok(css.includes('.support-notification-btn:focus-visible'), 'Must have focus-visible styling');
            assert.ok(css.includes('.support-badge-pulse') || css.includes('support-badge-pulse'), 'Must have pulse animation');
            assert.ok(css.includes('max-width: 480px'), 'Must adapt notification panel on mobile devices');
        });
    });

    describe('Zero Mock Verification Across Workspaces', () => {
        for (const item of CANONICAL_SUPPORT_ROLES) {
            it(`Workspace ${item.role} does not contain synthetic in-memory mock ticket stores`, () => {
                const dirPath = path.join(rootDir, 'frontend', 'app', item.dir);
                const files = fs.readdirSync(dirPath);
                for (const f of files) {
                    if (f.endsWith('.js')) {
                        const code = fs.readFileSync(path.join(dirPath, f), 'utf8');
                        assert.ok(
                            !code.includes('const mockTickets = [') &&
                            !code.includes('window.mockTickets = ['),
                            `File ${f} in ${item.role} must not declare synthetic mockTickets`
                        );
                    }
                }
            });
        }
    });

    describe('Screen Reader Announcement & Ticket Deep Linking', () => {
        const navJsPath = path.join(rootDir, 'frontend', 'app', 'common', 'support-nav.js');
        const js = fs.readFileSync(navJsPath, 'utf8');

        it('includes ticket deep-linking capability', () => {
            assert.ok(js.includes('getResourceDeepLink'), 'Must implement deep linking helper');
            assert.ok(js.includes('relatedResourceId'), 'Must check relatedResourceId');
            assert.ok(js.includes('#ticket-'), 'Must generate ticket anchor links');
        });

        it('manages ARIA attributes dynamically for assistive tech', () => {
            assert.ok(js.includes("aria-expanded', 'true'"), 'Must update aria-expanded on open');
            assert.ok(js.includes("aria-expanded', 'false'"), 'Must update aria-expanded on close');
            assert.ok(js.includes("aria-busy', 'true'"), 'Must set aria-busy while loading');
            assert.ok(js.includes("aria-busy', 'false'"), 'Must clear aria-busy when done');
        });
    });
});

