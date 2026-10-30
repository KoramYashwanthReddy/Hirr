import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function getCategoryFromType(type) {
    if (!type) return 'network';
    const t = type.toString().toUpperCase();
    if (t.includes('APPLICATION')) return 'applications';
    if (t.includes('JOB') || t.includes('ALERT')) return 'jobs';
    return 'network';
}

function formatRelativeTime(dateStr, mockNow) {
    if (!dateStr) return 'Recently';
    const date = new Date(dateStr);
    if (isNaN(date.getTime())) return 'Recently';

    const now = mockNow ? new Date(mockNow) : new Date();
    const diffMs = now - date;
    const diffMins = Math.floor(diffMs / 60000);
    const diffHours = Math.floor(diffMs / 3600000);
    const diffDays = Math.floor(diffMs / 86400000);

    if (diffMins < 60) return `${Math.max(1, diffMins)}m ago`;
    if (diffHours < 24) return `${diffHours} hours ago`;
    if (diffDays === 1) return '1 day ago';
    if (diffDays < 30) return `${diffDays} days ago`;
    return date.toLocaleDateString();
}

function getAvatarForNotif(notif) {
    const title = notif.title || '';
    let initials = '';
    if (title) {
        const words = title.trim().split(/\s+/);
        if (words.length >= 2) {
            initials = (words[0][0] + words[1][0]).toUpperCase();
        } else if (words[0].length >= 2) {
            initials = words[0].substring(0, 2).toUpperCase();
        } else {
            initials = words[0][0].toUpperCase();
        }
    } else {
        initials = 'NT';
    }
    return initials;
}

function getActionBtnHtml(notif) {
    const type = (notif.type || '').toString().toUpperCase();
    const resType = (notif.relatedResourceType || '').toString().toUpperCase();
    const title = (notif.title || '').toLowerCase();
    const msg = (notif.message || '').toLowerCase();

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
    if (resType === 'APPLICATION' || type.includes('APPLICATION') || msg.includes('application')) {
        return `<a href="/app/user/applications/applications.html" class="nt-btn-action">View Application</a>`;
    }
    if (resType === 'INTERVIEW' || type.includes('INTERVIEW') || msg.includes('inmail') || title.includes('inmail')) {
        return `<a href="/app/user/interviews/interviews.html" class="nt-btn-action">View Message</a>`;
    }
    if (resType === 'JOB' || resType === 'JOB_POSTING' || type.includes('JOB') || title.includes('job alert') || msg.includes('matching your alert')) {
        return `<a href="/app/user/jobs/jobs.html" class="nt-btn-action">View Job</a>`;
    }
    return '';
}

describe('Module 27 Frontend: Notification Center & Rules Automation', () => {

    it('should categorize notification types into appropriate filter tabs', () => {
        assert.equal(getCategoryFromType('JOB_PUBLISHED'), 'jobs');
        assert.equal(getCategoryFromType('JOB_CLOSING_SOON'), 'jobs');
        assert.equal(getCategoryFromType('JOB_ALERT'), 'jobs');
        assert.equal(getCategoryFromType('APPLICATION_CREATED'), 'applications');
        assert.equal(getCategoryFromType('APPLICATION_STATUS_CHANGED'), 'applications');
        assert.equal(getCategoryFromType('APPLICATION_WITHDRAWN'), 'applications');
        assert.equal(getCategoryFromType('INTERVIEW_CREATED'), 'network');
        assert.equal(getCategoryFromType('CALENDAR_EVENT_REMINDER'), 'network');
    });

    it('should calculate avatar initials correctly from titles', () => {
        assert.equal(getAvatarForNotif({ title: 'Senior Software Engineer' }), 'SS');
        assert.equal(getAvatarForNotif({ title: 'Google' }), 'GO');
        assert.equal(getAvatarForNotif({ title: '' }), 'NT');
    });

    it('should format relative timestamps reliably', () => {
        const base = new Date('2026-10-27T10:00:00Z');
        const fiveMinsAgo = new Date('2026-10-27T09:55:00Z');
        const twoHoursAgo = new Date('2026-10-27T08:00:00Z');
        const yesterday = new Date('2026-10-26T10:00:00Z');

        assert.equal(formatRelativeTime(fiveMinsAgo.toISOString(), base), '5m ago');
        assert.equal(formatRelativeTime(twoHoursAgo.toISOString(), base), '2 hours ago');
        assert.equal(formatRelativeTime(yesterday.toISOString(), base), '1 day ago');
    });

    it('should generate authorized navigation links based on resource type', () => {
        const jobNotif = { type: 'JOB_PUBLISHED', relatedResourceType: 'JOB' };
        assert.match(getActionBtnHtml(jobNotif), /href="\/app\/user\/jobs\/jobs\.html"/);

        const appNotif = { type: 'APPLICATION_STATUS_CHANGED', relatedResourceType: 'APPLICATION' };
        assert.match(getActionBtnHtml(appNotif), /href="\/app\/user\/applications\/applications\.html"/);

        const intNotif = { type: 'INTERVIEW_CREATED', relatedResourceType: 'INTERVIEW' };
        assert.match(getActionBtnHtml(intNotif), /href="\/app\/user\/interviews\/interviews\.html"/);
    });

    it('should escape malicious HTML to prevent cross-site scripting (XSS)', () => {
        const input = '<img src=x onerror=alert(1)> & "hello" \'world\'';
        const escaped = escapeHtml(input);
        assert.equal(escaped.includes('<img'), false);
        assert.equal(escaped.includes('&lt;img'), true);
        assert.equal(escaped.includes('&amp;'), true);
        assert.equal(escaped.includes('&quot;'), true);
        assert.equal(escaped.includes('&#039;'), true);
    });
});
