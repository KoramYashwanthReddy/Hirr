import { apiClient } from '../core/api-client.js';

export const calendarClient = {
    async getOverview() {
        const res = await apiClient.request('/api/v1/calendars/overview');
        return res && res.data ? res.data : res;
    },

    async getCalendars(filters = {}) {
        let url = '/api/v1/calendars';
        const params = new URLSearchParams();
        if (filters.scope) params.append('scope', filters.scope);
        if (filters.active !== undefined && filters.active !== null) params.append('active', filters.active);
        if (filters.page !== undefined && filters.page !== null) params.append('page', filters.page);
        if (filters.size !== undefined && filters.size !== null) params.append('size', filters.size);
        const query = params.toString();
        if (query) url += `?${query}`;

        const res = await apiClient.request(url);
        const data = res?.data;
        if (Array.isArray(data)) return data;
        if (data && Array.isArray(data.content)) return data.content;
        return data || [];
    },

    async getPrimaryCalendar() {
        const res = await apiClient.request('/api/v1/calendars/primary');
        return res && res.data ? res.data : res;
    },

    async getCalendar(calendarId) {
        const res = await apiClient.request(`/api/v1/calendars/${calendarId}`);
        return res && res.data ? res.data : res;
    },

    async createCalendar(calendarData) {
        const res = await apiClient.request('/api/v1/calendars', {
            method: 'POST',
            body: calendarData
        });
        return res && res.data ? res.data : res;
    },

    async updateCalendar(calendarId, updateData) {
        const res = await apiClient.request(`/api/v1/calendars/${calendarId}`, {
            method: 'PATCH',
            body: updateData
        });
        return res && res.data ? res.data : res;
    },

    async deleteCalendar(calendarId) {
        return await apiClient.request(`/api/v1/calendars/${calendarId}`, {
            method: 'DELETE'
        });
    },

    async getEvents(calendarId, options = {}) {
        let url = `/api/v1/calendars/${calendarId}/events`;
        const params = new URLSearchParams();
        const start = typeof options === 'string' ? options : options.start;
        const end = typeof options === 'object' ? options.end : arguments[2];
        if (start) params.append('start', start);
        if (end) params.append('end', end);
        if (typeof options === 'object') {
            if (options.type) params.append('type', options.type);
            if (options.status) params.append('status', options.status);
            if (options.page !== undefined) params.append('page', options.page);
            if (options.size !== undefined) params.append('size', options.size);
        }
        const query = params.toString();
        if (query) url += `?${query}`;

        const res = await apiClient.request(url);
        const data = res?.data;
        if (Array.isArray(data)) return data;
        if (data && Array.isArray(data.content)) return data.content;
        return data || [];
    },

    async getUnifiedEvents(start = null, end = null, options = {}) {
        let url = '/api/v1/calendars/views/events';
        const params = new URLSearchParams();
        if (start) params.append('start', start);
        if (end) params.append('end', end);
        if (typeof options === 'object' && options !== null) {
            if (options.type) params.append('type', options.type);
            if (options.status) params.append('status', options.status);
            if (options.search) params.append('search', options.search);
            if (options.interviewRound) params.append('interviewRound', options.interviewRound);
            if (options.participantUserId) params.append('participantUserId', options.participantUserId);
            if (options.meetingMode) params.append('meetingMode', options.meetingMode);
            if (options.showDeclined !== undefined) params.append('showDeclined', options.showDeclined);
            if (options.companyId) params.append('companyId', options.companyId);
        } else if (typeof options === 'string') {
            params.append('type', options);
        }
        const query = params.toString();
        if (query) url += `?${query}`;

        const res = await apiClient.request(url);
        const data = res?.data;
        if (Array.isArray(data)) return data;
        if (data && Array.isArray(data.content)) return data.content;
        return data || [];
    },

    async getCalendarPreferences() {
        const res = await apiClient.request('/api/v1/calendars/preferences');
        return res && res.data ? res.data : res;
    },

    async updateCalendarPreferences(preferences) {
        const res = await apiClient.request('/api/v1/calendars/preferences', {
            method: 'PUT',
            body: preferences
        });
        return res && res.data ? res.data : res;
    },

    async patchCalendarPreferences(preferences) {
        const res = await apiClient.request('/api/v1/calendars/preferences', {
            method: 'PATCH',
            body: preferences
        });
        return res && res.data ? res.data : res;
    },

    async resetCalendarPreferences() {
        const res = await apiClient.request('/api/v1/calendars/preferences/reset', {
            method: 'POST'
        });
        return res && res.data ? res.data : res;
    },

    async searchCalendarEvents(q, options = {}) {
        let url = '/api/v1/calendars/views/search';
        const params = new URLSearchParams();
        if (q) params.append('q', q);
        if (options.start) params.append('start', options.start);
        if (options.end) params.append('end', options.end);
        if (options.type) params.append('type', options.type);
        if (options.status) params.append('status', options.status);
        if (options.page !== undefined) params.append('page', options.page);
        if (options.size !== undefined) params.append('size', options.size);
        const query = params.toString();
        if (query) url += `?${query}`;

        const res = await apiClient.request(url);
        return res && res.data ? res.data : res;
    },

    async getTeamWorkload(start, end, options = {}) {
        let url = '/api/v1/calendars/views/workload';
        const params = new URLSearchParams();
        if (start) params.append('start', start);
        if (end) params.append('end', end);
        if (options.companyId) params.append('companyId', options.companyId);
        const query = params.toString();
        if (query) url += `?${query}`;

        const res = await apiClient.request(url);
        return res && res.data ? res.data : res;
    },

    async createEvent(calendarId, eventData) {
        const res = await apiClient.request(`/api/v1/calendars/${calendarId}/events`, {
            method: 'POST',
            body: eventData
        });
        return res && res.data ? res.data : res;
    },

    async getEvent(eventId) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}`);
        return res && res.data ? res.data : res;
    },

    async updateEvent(eventId, eventData) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}`, {
            method: 'PATCH',
            body: eventData
        });
        return res && res.data ? res.data : res;
    },

    async cancelEvent(eventId, cancelData = {}) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/cancel`, {
            method: 'POST',
            body: cancelData
        });
        return res && res.data ? res.data : res;
    },

    async deleteEvent(eventId, scope = 'THIS_EVENT') {
        const url = scope ? `/api/v1/calendar-events/${eventId}?scope=${encodeURIComponent(scope)}` : `/api/v1/calendar-events/${eventId}`;
        return await apiClient.request(url, {
            method: 'DELETE'
        });
    },


    async rsvpEvent(eventId, status) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/rsvp`, {
            method: 'POST',
            body: { status }
        });
        return res && res.data ? res.data : res;
    },

    async getEventParticipants(eventId) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/participants`);
        return res && res.data ? res.data : [];
    },

    async getEventParticipantSummary(eventId) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/participants/summary`);
        return res && res.data ? res.data : res;
    },

    async addParticipant(eventId, participantData) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/participants`, {
            method: 'POST',
            body: participantData
        });
        return res && res.data ? res.data : res;
    },

    async removeParticipant(eventId, participantId) {
        return await apiClient.request(`/api/v1/calendar-events/${eventId}/participants/${participantId}`, {
            method: 'DELETE'
        });
    },

    async getPermissions(calendarId) {
        const res = await apiClient.request(`/api/v1/calendars/${calendarId}/permissions`);
        return res && res.data ? res.data : [];
    },

    async grantPermission(calendarId, permissionData) {
        const payload = { ...permissionData };
        if (payload.accessLevel && !payload.permissionLevel) {
            payload.permissionLevel = payload.accessLevel;
        }
        const res = await apiClient.request(`/api/v1/calendars/${calendarId}/permissions`, {
            method: 'POST',
            body: payload
        });
        return res && res.data ? res.data : res;
    },

    async revokePermission(calendarId, permissionId) {
        return await apiClient.request(`/api/v1/calendars/${calendarId}/permissions/${permissionId}`, {
            method: 'DELETE'
        });
    },

    // Module 09: Availability & Working Hours APIs
    async getWorkingHours(userId = null) {
        const url = userId ? `/api/v1/availability/working-hours/${userId}` : '/api/v1/availability/working-hours';
        const res = await apiClient.request(url);
        return res && res.data ? res.data : res;
    },

    async updateWorkingHours(data, userId = null) {
        const url = userId ? `/api/v1/availability/working-hours/${userId}` : '/api/v1/availability/working-hours';
        const res = await apiClient.request(url, {
            method: 'PUT',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    async getExceptions(fromDate = null, toDate = null, userId = null) {
        let url = userId ? `/api/v1/availability/exceptions/${userId}` : '/api/v1/availability/exceptions';
        const params = new URLSearchParams();
        if (fromDate) params.append('fromDate', fromDate);
        if (toDate) params.append('toDate', toDate);
        const q = params.toString();
        if (q) url += `?${q}`;

        const res = await apiClient.request(url);
        return res && res.data ? res.data : [];
    },

    async createException(data, userId = null) {
        const url = userId ? `/api/v1/availability/exceptions/${userId}` : '/api/v1/availability/exceptions';
        const res = await apiClient.request(url, {
            method: 'POST',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    async deleteException(exceptionId) {
        return await apiClient.request(`/api/v1/availability/exceptions/${exceptionId}`, {
            method: 'DELETE'
        });
    },

    async checkConflicts(conflictCheckData) {
        const res = await apiClient.request('/api/v1/availability/conflicts/check', {
            method: 'POST',
            body: conflictCheckData
        });
        return res && res.data ? res.data : res;
    },

    async queryAvailability(queryData) {
        const res = await apiClient.request('/api/v1/availability/query', {
            method: 'POST',
            body: queryData
        });
        return res && res.data ? res.data : [];
    },

    async searchAvailableSlots(searchData) {
        const res = await apiClient.request('/api/v1/availability/slots/search', {
            method: 'POST',
            body: searchData
        });
        return res && res.data ? res.data : [];
    },

    // Module 10: Rescheduling & Attendance Management APIs
    async rescheduleEvent(eventId, rescheduleData) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/reschedule`, {
            method: 'POST',
            body: rescheduleData
        });
        return res && res.data ? res.data : res;
    },

    async getRescheduleHistory(eventId) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/reschedule-history`);
        return res && res.data ? res.data : [];
    },

    async getEventAttendance(eventId) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/attendance`);
        return res && res.data ? res.data : [];
    },

    async recordAttendance(eventId, participantId, attendanceData) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/attendance/${participantId}`, {
            method: 'POST',
            body: attendanceData
        });
        return res && res.data ? res.data : res;
    },

    async batchRecordAttendance(eventId, batchData) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/attendance/batch`, {
            method: 'POST',
            body: batchData
        });
        return res && res.data ? res.data : [];
    },

    async getAttendanceHistory(eventId) {
        const res = await apiClient.request(`/api/v1/calendar-events/${eventId}/attendance/history`);
        return res && res.data ? res.data : [];
    },

    // Module 11: Timezone & External Calendar Sync APIs
    async getUserTimezone() {
        const res = await apiClient.request('/api/v1/calendar/timezone');
        return res && res.data ? res.data : res;
    },

    async updateUserTimezone(timezone) {
        const res = await apiClient.request('/api/v1/calendar/timezone', {
            method: 'PUT',
            body: { timezone }
        });
        return res && res.data ? res.data : res;
    },

    async getSupportedTimezones() {
        const res = await apiClient.request('/api/v1/calendar/timezone/supported');
        return res && res.data ? res.data : [];
    },

    async convertTimezone(conversionData) {
        const res = await apiClient.request('/api/v1/calendar/timezone/convert', {
            method: 'POST',
            body: conversionData
        });
        return res && res.data ? res.data : res;
    },

    async getConnections() {
        const res = await apiClient.request('/api/v1/calendar/connections');
        return res && res.data ? res.data : [];
    },

    async disconnect(connectionId) {
        return await apiClient.request(`/api/v1/calendar/connections/${connectionId}`, {
            method: 'DELETE'
        });
    },

    async listProviderCalendars(connectionId) {
        const res = await apiClient.request(`/api/v1/calendar/connections/${connectionId}/calendars`);
        return res && res.data ? res.data : [];
    },

    async selectProviderCalendar(connectionId, calendarId, calendarName) {
        const res = await apiClient.request(`/api/v1/calendar/connections/${connectionId}/select-calendar`, {
            method: 'POST',
            body: { calendarId, calendarName }
        });
        return res && res.data ? res.data : res;
    },

    async updateConnectionSettings(connectionId, settings) {
        const res = await apiClient.request(`/api/v1/calendar/connections/${connectionId}/settings`, {
            method: 'PUT',
            body: settings
        });
        return res && res.data ? res.data : res;
    },

    async triggerSync(connectionId) {
        const res = await apiClient.request(`/api/v1/calendar/connections/${connectionId}/sync`, {
            method: 'POST'
        });
        return res && res.data ? res.data : res;
    },

    async getConnectionSyncHistory(connectionId) {
        const res = await apiClient.request(`/api/v1/calendar/connections/${connectionId}/history`);
        return res && res.data ? res.data : [];
    },

    async getUserSyncHistory() {
        const res = await apiClient.request('/api/v1/calendar/sync/history');
        return res && res.data ? res.data : [];
    },

    async syncEvent(eventId) {
        const res = await apiClient.request(`/api/v1/calendar/events/${eventId}/sync`, {
            method: 'POST'
        });
        return res && res.data ? res.data : res;
    },

    async getEventSyncStatus(eventId) {
        const res = await apiClient.request(`/api/v1/calendar/events/${eventId}/sync-status`);
        return res && res.data ? res.data : res;
    },

    async initiateOAuthConnect(provider) {
        const res = await apiClient.request(`/api/v1/calendar/${provider}/connect`);
        return res && res.data ? res.data : res;
    },

    // Module 21: Calendar Synchronization & Conflict Reconciliation
    async getConflicts(status = 'PENDING', page = 0, size = 50) {
        const query = new URLSearchParams();
        if (status) query.append('status', status === 'UNRESOLVED' ? 'PENDING' : status);
        query.append('page', page);
        query.append('size', size);
        const res = await apiClient.request(`/api/v1/calendar/conflicts?${query.toString()}`);
        return res && res.data ? res.data : { content: [] };
    },

    async getConflictSummary() {
        const res = await apiClient.request('/api/v1/calendar/conflicts/summary');
        return res && res.data ? res.data : { totalConflicts: 0, unresolvedCount: 0, resolvedCount: 0, discardedCount: 0 };
    },

    async getConflict(id) {
        const res = await apiClient.request(`/api/v1/calendar/conflicts/${id}`);
        return res && res.data ? res.data : res;
    },

    async resolveConflict(id, resolutionStrategy, resolutionNotes = null) {
        const res = await apiClient.request(`/api/v1/calendar/conflicts/${id}/resolve`, {
            method: 'POST',
            body: { resolutionStrategy, resolutionNotes }
        });
        return res && res.data ? res.data : res;
    },

    async retryFailedSyncs() {
        const res = await apiClient.request('/api/v1/calendar/sync/retry-failed', {
            method: 'POST'
        });
        return res && res.data ? res.data : res;
    },

    // Module 12: Notifications & Reminders
    async getReminders(page = 0, size = 20) {
        const res = await apiClient.request(`/api/v1/calendar/reminders?page=${page}&size=${size}`);
        return res && res.data ? res.data : { content: [] };
    },

    async cancelReminder(reminderId) {
        return await apiClient.request(`/api/v1/calendar/reminders/${reminderId}`, {
            method: 'DELETE'
        });
    },

    async getNotificationPreferences() {
        const res = await apiClient.request('/api/v1/calendar/preferences/notifications');
        return res && res.data ? res.data : res;
    },

    async updateNotificationPreferences(prefs) {
        const res = await apiClient.request('/api/v1/calendar/preferences/notifications', {
            method: 'PUT',
            body: prefs
        });
        return res && res.data ? res.data : res;
    },

    // Module 13: Video Meetings, Locations & Meeting Links
    async getMeetingProviders() {
        const res = await apiClient.request('/api/v1/calendar/meetings/providers');
        return res && res.data ? res.data : [];
    },

    async generateMeeting(meetingRequest) {
        const res = await apiClient.request('/api/v1/calendar/meetings/generate', {
            method: 'POST',
            body: meetingRequest
        });
        return res && res.data ? res.data : res;
    },

    async validateMeetingUrl(url) {
        const res = await apiClient.request('/api/v1/calendar/meetings/validate-url', {
            method: 'POST',
            body: { url }
        });
        return res && res.data ? res.data : res;
    },

    async getEventMeeting(eventId) {
        const res = await apiClient.request(`/api/v1/calendar/events/${eventId}/meeting`);
        return res && res.data ? res.data : res;
    },

    async updateEventMeeting(eventId, meetingRequest) {
        const res = await apiClient.request(`/api/v1/calendar/events/${eventId}/meeting`, {
            method: 'PUT',
            body: meetingRequest
        });
        return res && res.data ? res.data : res;
    },

    async getInterviewMeeting(interviewId) {
        const res = await apiClient.request(`/api/v1/calendar/interviews/${interviewId}/meeting`);
        return res && res.data ? res.data : res;
    },

    async updateInterviewMeeting(interviewId, meetingRequest) {
        const res = await apiClient.request(`/api/v1/calendar/interviews/${interviewId}/meeting`, {
            method: 'PUT',
            body: meetingRequest
        });
        return res && res.data ? res.data : res;
    },

    // Module 14: Administration, Analytics & Audit Logs
    async getCalendarAnalytics(params = {}) {
        const query = new URLSearchParams();
        if (params.timeRange) query.append('timeRange', params.timeRange);
        if (params.startDate) query.append('startDate', params.startDate);
        if (params.endDate) query.append('endDate', params.endDate);
        if (params.companyId) query.append('companyId', params.companyId);
        const qs = query.toString();
        const res = await apiClient.request(`/api/v1/calendar/admin/analytics${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : res;
    },

    async searchCalendarAuditLogs(filter = {}) {
        const query = new URLSearchParams();
        if (filter.startDate) query.append('startDate', filter.startDate);
        if (filter.endDate) query.append('endDate', filter.endDate);
        if (filter.action) query.append('action', filter.action);
        if (filter.actorEmail) query.append('actorEmail', filter.actorEmail);
        if (filter.outcome) query.append('outcome', filter.outcome);
        if (filter.severity) query.append('severity', filter.severity);
        if (filter.resourceType) query.append('resourceType', filter.resourceType);
        if (filter.companyId) query.append('companyId', filter.companyId);
        if (filter.search) query.append('search', filter.search);
        if (filter.page !== undefined) query.append('page', filter.page);
        if (filter.size !== undefined) query.append('size', filter.size);
        if (filter.sortBy) query.append('sortBy', filter.sortBy);
        if (filter.sortDirection) query.append('sortDirection', filter.sortDirection);
        const qs = query.toString();
        const res = await apiClient.request(`/api/v1/calendar/admin/audit-logs${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : res;
    },

    async getCalendarAuditLogDetail(id) {
        const res = await apiClient.request(`/api/v1/calendar/admin/audit-logs/${id}`);
        return res && res.data ? res.data : res;
    },

    async getCalendarIntegrationHealth(companyId) {
        let url = '/api/v1/calendar/admin/health';
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res && res.data ? res.data : res;
    },

    getCalendarAnalyticsExportUrl(params = {}) {
        const query = new URLSearchParams();
        if (params.timeRange) query.append('timeRange', params.timeRange);
        if (params.startDate) query.append('startDate', params.startDate);
        if (params.endDate) query.append('endDate', params.endDate);
        if (params.companyId) query.append('companyId', params.companyId);
        const qs = query.toString();
        return `/api/v1/calendar/admin/export/analytics${qs ? '?' + qs : ''}`;
    },

    getCalendarAuditExportUrl(filter = {}) {
        const query = new URLSearchParams();
        if (filter.startDate) query.append('startDate', filter.startDate);
        if (filter.endDate) query.append('endDate', filter.endDate);
        if (filter.action) query.append('action', filter.action);
        if (filter.actorEmail) query.append('actorEmail', filter.actorEmail);
        if (filter.outcome) query.append('outcome', filter.outcome);
        if (filter.severity) query.append('severity', filter.severity);
        if (filter.companyId) query.append('companyId', filter.companyId);
        if (filter.search) query.append('search', filter.search);
        const qs = query.toString();
        return `/api/v1/calendar/admin/export/audit-logs${qs ? '?' + qs : ''}`;
    },

    // Module 20: Advanced Recurrence & Scheduling Rules APIs
    async previewRecurrence(data) {
        const res = await apiClient.request('/api/v1/calendars/recurrence/preview', {
            method: 'POST',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    async getCompanyHolidays(companyId = null, year = null) {
        let url = '/api/v1/calendars/holidays';
        const query = new URLSearchParams();
        if (companyId) query.append('companyId', companyId);
        if (year) query.append('year', year);
        const qs = query.toString();
        const res = await apiClient.request(`${url}${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : [];
    },

    async createCompanyHoliday(data, companyId = null) {
        let url = '/api/v1/calendars/holidays';
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url, {
            method: 'POST',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    async deleteCompanyHoliday(id) {
        return await apiClient.request(`/api/v1/calendars/holidays/${id}`, {
            method: 'DELETE'
        });
    },

    async getCompanySchedulingPolicy(companyId = null) {
        let url = '/api/v1/calendars/scheduling-policy';
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res && res.data ? res.data : res;
    },

    async updateCompanySchedulingPolicy(data, companyId = null) {
        let url = '/api/v1/calendars/scheduling-policy';
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url, {
            method: 'PUT',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    // --- Module 22: Calendar Automation & Workflow Engine ---

    async getAutomationRules(params = {}) {
        let url = '/api/v1/calendar/automations/rules';
        const queryParams = new URLSearchParams();
        if (params.companyId) queryParams.append('companyId', params.companyId);
        if (params.scope) queryParams.append('scope', params.scope);
        const qs = queryParams.toString();
        if (qs) url += `?${qs}`;
        const res = await apiClient.request(url);
        return res && res.data ? res.data : (res || []);
    },

    async getAutomationRule(id) {
        const res = await apiClient.request(`/api/v1/calendar/automations/rules/${id}`);
        return res && res.data ? res.data : res;
    },

    async createAutomationRule(data) {
        const res = await apiClient.request('/api/v1/calendar/automations/rules', {
            method: 'POST',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    async updateAutomationRule(id, data) {
        const res = await apiClient.request(`/api/v1/calendar/automations/rules/${id}`, {
            method: 'PUT',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    async toggleAutomationRule(id) {
        const res = await apiClient.request(`/api/v1/calendar/automations/rules/${id}/toggle`, {
            method: 'PATCH'
        });
        return res && res.data ? res.data : res;
    },

    async deleteAutomationRule(id) {
        return await apiClient.request(`/api/v1/calendar/automations/rules/${id}`, {
            method: 'DELETE'
        });
    },

    async validateAutomationRule(data) {
        const res = await apiClient.request('/api/v1/calendar/automations/rules/validate', {
            method: 'POST',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    async previewAutomationRule(data) {
        const res = await apiClient.request('/api/v1/calendar/automations/rules/preview', {
            method: 'POST',
            body: data
        });
        return res && res.data ? res.data : res;
    },

    async getAutomationExecutions(params = {}) {
        let url = '/api/v1/calendar/automations/executions';
        const queryParams = new URLSearchParams();
        if (params.ruleId) queryParams.append('ruleId', params.ruleId);
        if (params.status) queryParams.append('status', params.status);
        if (params.page !== undefined && params.page !== null) queryParams.append('page', params.page);
        if (params.size !== undefined && params.size !== null) queryParams.append('size', params.size);
        const qs = queryParams.toString();
        if (qs) url += `?${qs}`;
        const res = await apiClient.request(url);
        return res && res.data ? res.data : res;
    },

    async retryAutomationExecution(id) {
        const res = await apiClient.request(`/api/v1/calendar/automations/executions/${id}/retry`, {
            method: 'POST'
        });
        return res && res.data ? res.data : res;
    },

    async cancelAutomationExecution(id) {
        const res = await apiClient.request(`/api/v1/calendar/automations/executions/${id}/cancel`, {
            method: 'POST'
        });
        return res && res.data ? res.data : res;
    },

    async getAutomationSummary(companyId = null) {
        let url = '/api/v1/calendar/automations/summary';
        if (companyId) url += `?companyId=${companyId}`;
        const res = await apiClient.request(url);
        return res && res.data ? res.data : res;
    },

    async getAutomationCatalog() {
        const res = await apiClient.request('/api/v1/calendar/automations/catalog');
        return res && res.data ? res.data : res;
    },

    // Module 23: Advanced Analytics, Reports & Business Intelligence
    async getCalendarBiOverview(params = {}) {
        const query = new URLSearchParams();
        if (params.timeRange) query.append('timeRange', params.timeRange);
        if (params.startDate) query.append('startDate', params.startDate);
        if (params.endDate) query.append('endDate', params.endDate);
        if (params.companyId) query.append('companyId', params.companyId);
        if (params.interviewerId) query.append('interviewerId', params.interviewerId);
        if (params.status) query.append('status', params.status);
        const qs = query.toString();
        const res = await apiClient.request(`/api/v1/calendar/analytics/overview${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : res;
    },

    async getCalendarTrends(params = {}) {
        const query = new URLSearchParams();
        if (params.timeRange) query.append('timeRange', params.timeRange);
        if (params.startDate) query.append('startDate', params.startDate);
        if (params.endDate) query.append('endDate', params.endDate);
        if (params.companyId) query.append('companyId', params.companyId);
        if (params.groupBy) query.append('groupBy', params.groupBy);
        const qs = query.toString();
        const res = await apiClient.request(`/api/v1/calendar/analytics/trends${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : res;
    },

    async getInterviewerWorkload(params = {}) {
        const query = new URLSearchParams();
        if (params.timeRange) query.append('timeRange', params.timeRange);
        if (params.startDate) query.append('startDate', params.startDate);
        if (params.endDate) query.append('endDate', params.endDate);
        if (params.companyId) query.append('companyId', params.companyId);
        const qs = query.toString();
        const res = await apiClient.request(`/api/v1/calendar/analytics/workload${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : res;
    },

    async getCalendarEfficiency(params = {}) {
        const query = new URLSearchParams();
        if (params.timeRange) query.append('timeRange', params.timeRange);
        if (params.startDate) query.append('startDate', params.startDate);
        if (params.endDate) query.append('endDate', params.endDate);
        if (params.companyId) query.append('companyId', params.companyId);
        const qs = query.toString();
        const res = await apiClient.request(`/api/v1/calendar/analytics/efficiency${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : res;
    },

    async getCalendarOperationalHealth(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.append('companyId', params.companyId);
        const qs = query.toString();
        const res = await apiClient.request(`/api/v1/calendar/analytics/operations${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : res;
    },

    async getCalendarDetailedReports(params = {}) {
        const query = new URLSearchParams();
        if (params.timeRange) query.append('timeRange', params.timeRange);
        if (params.startDate) query.append('startDate', params.startDate);
        if (params.endDate) query.append('endDate', params.endDate);
        if (params.companyId) query.append('companyId', params.companyId);
        if (params.interviewerId) query.append('interviewerId', params.interviewerId);
        if (params.status) query.append('status', params.status);
        if (params.round) query.append('round', params.round);
        if (params.meetingMode) query.append('meetingMode', params.meetingMode);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        if (params.sortBy) query.append('sortBy', params.sortBy);
        if (params.sortDirection) query.append('sortDirection', params.sortDirection);
        const qs = query.toString();
        const res = await apiClient.request(`/api/v1/calendar/analytics/reports${qs ? '?' + qs : ''}`);
        return res && res.data ? res.data : res;
    },

    getCalendarReportExportUrl(params = {}) {
        const query = new URLSearchParams();
        if (params.timeRange) query.append('timeRange', params.timeRange);
        if (params.startDate) query.append('startDate', params.startDate);
        if (params.endDate) query.append('endDate', params.endDate);
        if (params.companyId) query.append('companyId', params.companyId);
        if (params.interviewerId) query.append('interviewerId', params.interviewerId);
        if (params.status) query.append('status', params.status);
        const qs = query.toString();
        return `/api/v1/calendar/analytics/export${qs ? '?' + qs : ''}`;
    },

    async getCalendarMetricDefinitions() {
        const res = await apiClient.request('/api/v1/calendar/analytics/metadata');
        return res && res.data ? res.data : res;
    }
};

if (typeof window !== 'undefined') {
    window.calendarClient = calendarClient;
}

