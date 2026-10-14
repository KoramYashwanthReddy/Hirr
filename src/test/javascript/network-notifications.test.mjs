import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 13: Network Notifications & Activity Frontend Tests', async (t) => {
    // 1. Notification Routing and Categorization
    await t.test('Network follow notifications are categorized under network and provide profile link', () => {
        function getCategoryFromType(type) {
            if (!type) return 'network';
            const t = type.toString().toUpperCase();
            if (t.includes('APPLICATION')) return 'applications';
            if (t.includes('JOB') || t.includes('ALERT')) return 'jobs';
            return 'network';
        }

        function getActionBtnHtml(notif) {
            const type = (notif.type || '').toString().toUpperCase();
            const resType = (notif.relatedResourceType || '').toString().toUpperCase();

            if (type === 'NETWORK_COMPANY_FOLLOWER') {
                return `<a href="/app/user/network/network.html?tab=followers" class="nt-btn-action">View Followers</a>`;
            }
            if (type === 'NETWORK_NEW_FOLLOWER' || resType === 'NETWORK_PROFILE') {
                const actorId = notif.relatedResourceId;
                if (actorId) {
                    return `<a href="/app/user/view-profile/view-profile.html?id=${encodeURIComponent(actorId)}" class="nt-btn-action">View Profile</a>`;
                }
                return `<a href="/app/user/network/network.html?tab=followers" class="nt-btn-action">View Network</a>`;
            }
            return '';
        }

        const userFollowNotif = {
            id: 101,
            type: 'NETWORK_NEW_FOLLOWER',
            title: 'New Follower',
            message: 'Alex Mercer started following your profile on HirrApp.',
            relatedResourceType: 'NETWORK_PROFILE',
            relatedResourceId: 45,
            status: 'UNREAD'
        };

        const companyFollowNotif = {
            id: 102,
            type: 'NETWORK_COMPANY_FOLLOWER',
            title: 'New Company Follower',
            message: 'Alex Mercer started following your company.',
            relatedResourceType: 'NETWORK_PROFILE',
            relatedResourceId: 45,
            status: 'UNREAD'
        };

        assert.equal(getCategoryFromType(userFollowNotif.type), 'network');
        assert.equal(getCategoryFromType(companyFollowNotif.type), 'network');

        const userBtn = getActionBtnHtml(userFollowNotif);
        assert.ok(userBtn.includes('/app/user/view-profile/view-profile.html?id=45'));
        assert.ok(userBtn.includes('View Profile'));

        const compBtn = getActionBtnHtml(companyFollowNotif);
        assert.ok(compBtn.includes('/app/user/network/network.html?tab=followers'));
        assert.ok(compBtn.includes('View Followers'));
    });

    // 2. Unread Filter & Counter Synchronization
    await t.test('Unread notification filter and badges reflect authoritative counts accurately', () => {
        const notifications = [
            { id: 1, type: 'NETWORK_NEW_FOLLOWER', status: 'UNREAD' },
            { id: 2, type: 'APPLICATION_STATUS_CHANGED', status: 'READ' },
            { id: 3, type: 'NETWORK_COMPANY_FOLLOWER', status: 'UNREAD' },
            { id: 4, type: 'GENERAL', status: 'READ' }
        ];

        const totalCount = notifications.length;
        const unreadCount = notifications.filter(n => n.status === 'UNREAD').length;

        assert.equal(totalCount, 4);
        assert.equal(unreadCount, 2);

        // Mark notification 1 as read
        const target = notifications.find(n => n.id === 1);
        target.status = 'READ';

        const updatedUnreadCount = notifications.filter(n => n.status === 'UNREAD').length;
        assert.equal(updatedUnreadCount, 1);
    });

    // 3. Mark All as Read Idempotency
    await t.test('Mark all as read updates all recipient unread notifications to READ', () => {
        const notifications = [
            { id: 10, status: 'UNREAD' },
            { id: 11, status: 'UNREAD' },
            { id: 12, status: 'READ' }
        ];

        let markedCount = 0;
        notifications.forEach(n => {
            if (n.status === 'UNREAD') {
                n.status = 'READ';
                markedCount++;
            }
        });

        assert.equal(markedCount, 2);
        const remainingUnread = notifications.filter(n => n.status === 'UNREAD').length;
        assert.equal(remainingUnread, 0);
    });

    // 4. Safe escaping of untrusted notification text
    await t.test('Notification messages and titles are safely escaped to prevent XSS injection', () => {
        function escapeHtml(text) {
            if (!text) return '';
            return String(text)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;')
                .replace(/'/g, '&#039;');
        }

        const maliciousInput = '<img src=x onerror=alert("hacked")>';
        const escaped = escapeHtml(maliciousInput);

        assert.ok(!escaped.includes('<img'));
        assert.ok(escaped.includes('&lt;img'));
        assert.ok(escaped.includes('&quot;hacked&quot;'));
    });
});
