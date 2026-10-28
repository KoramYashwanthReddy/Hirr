/**
 * ==========================================================================
 * HIRRAPP ENTERPRISE CALENDAR SYSTEM — SHARED CALENDAR COMPONENT
 * Module: 05 (Calendar Views, Events & Interactive Scheduling)
 * Location: static/js/calendar/calendar-view.js
 * ==========================================================================
 */

import { calendarClient } from './calendar-client.js';
import { storage } from '../core/storage.js';

export class CalendarView {
    constructor(container, options = {}) {
        this.container = typeof container === 'string' ? document.querySelector(container) : container;
        if (!this.container) {
            console.error('[CalendarView] Target container element not found.');
            return;
        }

        // Configuration & Context
        this.user = storage.getUser() || {};
        this.role = options.role || this.user.role || 'USER';
        this.title = options.title || this.getDefaultTitleForRole(this.role);
        this.showCreate = options.showCreate !== undefined ? options.showCreate : this.canCreateForRole(this.role);
        this.showSharing = options.showSharing !== undefined ? options.showSharing : this.canShareForRole(this.role);

        // State
        this.currentDate = new Date();
        this.selectedDate = new Date();
        this.currentView = options.defaultView || 'month'; // 'month' | 'week' | 'day' | 'agenda' | 'timeline'
        this.calendars = [];
        this.selectedCalendarId = options.defaultCalendarId || 'all';
        this.events = [];
        this.isLoading = false;
        this.loadError = null;
        this.isForbidden = false;

        // Preferences & Layout State (Module 19)
        this.preferences = null;
        this.weekStartDay = 'MONDAY';
        this.showWeekends = true;
        this.compactDensity = false;
        this.timezone = 'UTC';
        this.highlightConflicts = true;

        // Filter & Search State
        this.typeFilter = 'ALL';
        this.statusFilter = 'ALL';
        this.searchQuery = '';
        this.interviewRoundFilter = 'ALL';
        this.meetingModeFilter = 'ALL';

        // Race Condition Guard
        this.requestCounter = 0;

        // Live Indicator Timer
        this.currentTimeInterval = null;

        this.init();
    }

    static mount(container, options = {}) {
        return new CalendarView(container, options);
    }

    getDefaultTitleForRole(role) {
        switch (role) {
            case 'SUPER_ADMIN': return 'Platform Calendar Administration';
            case 'ADMIN': return 'Administrative Calendar & Schedules';
            case 'COMPANY_OWNER': return 'Company Recruitment & Team Calendar';
            case 'COMPANY_ADMIN': return 'Company Calendar & Schedules';
            case 'RECRUITER': return 'Recruitment & Candidate Calendar';
            case 'HIRING_MANAGER': return 'Hiring & Interview Calendar';
            case 'INTERVIEWER': return 'Interviews & Evaluation Calendar';
            case 'USER': default: return 'Interview Calendar & Career Schedules';
        }
    }

    canCreateForRole(role) {
        return ['SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'USER'].includes(role);
    }

    canShareForRole(role) {
        return ['SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER'].includes(role);
    }

    async init() {
        this.readUrlParams();
        await this.loadPreferences();
        this.renderShell();
        this.setupKeyboardListeners();
        this.setupPopStateListener();
        await this.loadCalendars();
        await this.loadEvents();
    }

    async loadPreferences() {
        try {
            const pref = await calendarClient.getCalendarPreferences();
            if (pref) {
                this.preferences = pref;
                const urlParams = new URLSearchParams(window.location.search);
                if (!urlParams.has('view') && pref.defaultView) {
                    this.currentView = pref.defaultView.toLowerCase();
                }
                if (pref.weekStartDay) this.weekStartDay = pref.weekStartDay;
                if (pref.showWeekends !== undefined) this.showWeekends = pref.showWeekends;
                if (pref.compactDensity !== undefined) this.compactDensity = pref.compactDensity;
                if (pref.timezone) this.timezone = pref.timezone;
                if (pref.highlightConflicts !== undefined) this.highlightConflicts = pref.highlightConflicts;
            }
        } catch (err) {
            console.warn('[CalendarView] Could not load calendar preferences, using defaults:', err);
        }
    }

    readUrlParams() {
        if (typeof window === 'undefined') return;
        const params = new URLSearchParams(window.location.search);
        if (params.has('view')) {
            const v = params.get('view').toLowerCase();
            if (['month', 'week', 'day', 'agenda', 'timeline'].includes(v)) {
                this.currentView = v;
            }
        }
        if (params.has('date')) {
            const d = new Date(params.get('date'));
            if (!isNaN(d.getTime())) {
                this.currentDate = d;
                this.selectedDate = d;
            }
        }
    }

    syncUrlParams() {
        if (typeof window === 'undefined' || !window.history) return;
        const y = this.currentDate.getFullYear();
        const m = String(this.currentDate.getMonth() + 1).padStart(2, '0');
        const d = String(this.currentDate.getDate()).padStart(2, '0');
        const dateStr = `${y}-${m}-${d}`;
        const newUrl = `${window.location.pathname}?view=${this.currentView}&date=${dateStr}`;
        window.history.replaceState({ view: this.currentView, date: dateStr }, '', newUrl);
    }

    setupPopStateListener() {
        if (typeof window === 'undefined') return;
        window.addEventListener('popstate', () => {
            this.readUrlParams();
            this.render();
            this.loadEvents();
        });
    }

    setupKeyboardListeners() {
        document.addEventListener('keydown', (e) => {
            const activeTag = document.activeElement ? document.activeElement.tagName.toLowerCase() : '';
            if (['input', 'textarea', 'select'].includes(activeTag)) {
                if (e.key === 'Escape') {
                    this.closeModal();
                    this.closePopover();
                }
                return;
            }

            if (e.key === 'Escape') {
                this.closeModal();
                this.closePopover();
            } else if (e.key === 'ArrowLeft') {
                e.preventDefault();
                this.navigatePeriod(-1);
            } else if (e.key === 'ArrowRight') {
                e.preventDefault();
                this.navigatePeriod(1);
            } else if (e.key === 't' || e.key === 'T') {
                e.preventDefault();
                this.resetToToday();
            } else if (e.key === '1') {
                this.switchView('month');
            } else if (e.key === '2') {
                this.switchView('week');
            } else if (e.key === '3') {
                this.switchView('day');
            } else if (e.key === '4') {
                this.switchView('agenda');
            } else if (e.key === '5') {
                this.switchView('timeline');
            }
        });
    }

    switchView(targetView) {
        if (targetView && targetView !== this.currentView) {
            this.currentView = targetView;
            this.syncUrlParams();
            this.clearCurrentTimeInterval();
            this.loadEvents();
        }
    }

    async loadCalendars() {
        try {
            const list = await calendarClient.getCalendars();
            this.calendars = Array.isArray(list) ? list : [];
            if (this.selectedCalendarId === 'all' && this.calendars.length > 0 && this.role !== 'SUPER_ADMIN') {
                const primary = this.calendars.find(c => c.primary) || this.calendars[0];
                if (primary && primary.id) {
                    this.selectedCalendarId = String(primary.id);
                }
            }
        } catch (err) {
            console.warn('[CalendarView] Failed to retrieve calendars list, defaulting to unified:', err);
            this.calendars = [];
        }
    }

    getRangeForCurrentView() {
        const year = this.currentDate.getFullYear();
        const month = this.currentDate.getMonth();
        let start, end;

        if (this.currentView === 'month') {
            const firstDay = new Date(year, month, 1);
            const lastDay = new Date(year, month + 1, 0);
            const startDayIndex = this.weekStartDay === 'SUNDAY' ? firstDay.getDay() : (firstDay.getDay() + 6) % 7;
            const startPad = new Date(firstDay);
            startPad.setDate(startPad.getDate() - startDayIndex);
            const endPad = new Date(lastDay);
            const endDayIndex = this.weekStartDay === 'SUNDAY' ? lastDay.getDay() : (lastDay.getDay() + 6) % 7;
            endPad.setDate(endPad.getDate() + (7 - endDayIndex - 1));

            start = this.formatDateISO(startPad, '00:00:00');
            end = this.formatDateISO(endPad, '23:59:59');
        } else if (this.currentView === 'week') {
            const curr = new Date(this.currentDate);
            const dayOfWeek = this.weekStartDay === 'SUNDAY' ? curr.getDay() : (curr.getDay() + 6) % 7;
            const weekStart = new Date(curr);
            weekStart.setDate(curr.getDate() - dayOfWeek);
            const weekEnd = new Date(weekStart);
            weekEnd.setDate(weekStart.getDate() + 6);

            start = this.formatDateISO(weekStart, '00:00:00');
            end = this.formatDateISO(weekEnd, '23:59:59');
        } else if (this.currentView === 'day') {
            start = this.formatDateISO(this.currentDate, '00:00:00');
            end = this.formatDateISO(this.currentDate, '23:59:59');
        } else if (this.currentView === 'timeline') {
            const curr = new Date(this.currentDate);
            const startDay = new Date(curr.getFullYear(), curr.getMonth(), curr.getDate());
            const endDay = new Date(startDay);
            endDay.setDate(startDay.getDate() + 7);
            start = this.formatDateISO(startDay, '00:00:00');
            end = this.formatDateISO(endDay, '23:59:59');
        } else {
            // Agenda: 60 days window from start of current month
            const first = new Date(year, month, 1);
            const last = new Date(year, month + 2, 0);
            start = this.formatDateISO(first, '00:00:00');
            end = this.formatDateISO(last, '23:59:59');
        }

        return { start, end };
    }

    formatDateISO(date, timePart = '00:00:00') {
        const y = date.getFullYear();
        const m = String(date.getMonth() + 1).padStart(2, '0');
        const d = String(date.getDate()).padStart(2, '0');
        return `${y}-${m}-${d}T${timePart}`;
    }

    async loadEvents() {
        this.isLoading = true;
        this.loadError = null;
        this.isForbidden = false;
        this.renderBodyState();

        const currentReq = ++this.requestCounter;
        const { start, end } = this.getRangeForCurrentView();

        const options = { start, end };
        if (this.typeFilter && this.typeFilter !== 'ALL') {
            options.type = this.typeFilter;
        }
        if (this.statusFilter && this.statusFilter !== 'ALL') {
            options.status = this.statusFilter;
        }
        if (this.searchQuery) {
            options.search = this.searchQuery;
        }
        if (this.interviewRoundFilter && this.interviewRoundFilter !== 'ALL') {
            options.interviewRound = this.interviewRoundFilter;
        }
        if (this.meetingModeFilter && this.meetingModeFilter !== 'ALL') {
            options.meetingMode = this.meetingModeFilter;
        }

        try {
            let data = [];
            if (this.selectedCalendarId && this.selectedCalendarId !== 'all') {
                data = await calendarClient.getEvents(this.selectedCalendarId, options);
            } else {
                data = await calendarClient.getUnifiedEvents(start, end, options);
            }

            // Stale response guard
            if (currentReq !== this.requestCounter) {
                return;
            }

            this.events = Array.isArray(data) ? data : [];
            this.isForbidden = false;
        } catch (err) {
            if (currentReq !== this.requestCounter) return;
            console.error('[CalendarView] Failed to fetch events:', err);
            if (err && (err.status === 403 || err.statusCode === 403)) {
                this.isForbidden = true;
            } else if (err && (err.status === 401 || err.statusCode === 401)) {
                window.location.replace('/auth/login/');
                return;
            } else {
                this.loadError = err;
            }
            this.events = [];
        } finally {
            if (currentReq === this.requestCounter) {
                this.isLoading = false;
                this.render();
                this.checkSyncConflictsBadge();
            }
        }
    }

    getFilteredEvents() {
        let list = this.events || [];
        if (this.typeFilter && this.typeFilter !== 'ALL') {
            list = list.filter(e => (e.eventType || '').toUpperCase() === this.typeFilter);
        }
        if (this.statusFilter && this.statusFilter !== 'ALL') {
            list = list.filter(e => (e.status || '').toUpperCase() === this.statusFilter);
        }
        if (this.interviewRoundFilter && this.interviewRoundFilter !== 'ALL') {
            list = list.filter(e => (e.round || '').toUpperCase() === this.interviewRoundFilter);
        }
        if (this.meetingModeFilter && this.meetingModeFilter !== 'ALL') {
            list = list.filter(e => (e.meetingMode || '').toUpperCase() === this.meetingModeFilter);
        }
        if (this.searchQuery) {
            const q = this.searchQuery.toLowerCase().trim();
            list = list.filter(e => {
                const title = (e.title || '').toLowerCase();
                const desc = (e.description || '').toLowerCase();
                const loc = (e.location || '').toLowerCase();
                return title.includes(q) || desc.includes(q) || loc.includes(q);
            });
        }
        return list;
    }

    // =========================================================================
    // RENDERING LOGIC
    // =========================================================================
    renderShell() {
        this.container.innerHTML = `
            <div class="hyrr-calendar-wrapper ${this.compactDensity ? 'hyrr-cal-compact' : ''}" id="hyrr-cal-root">
                <!-- Header Component -->
                <div class="hyrr-cal-header" id="hyrr-cal-header"></div>
                <!-- Controls Component -->
                <div class="hyrr-cal-controls" id="hyrr-cal-controls"></div>
                <!-- Filters Component -->
                <div class="hyrr-cal-filters-bar" id="hyrr-cal-filters"></div>
                <!-- Main Body Card -->
                <div class="hyrr-cal-body-card" id="hyrr-cal-body" aria-live="polite"></div>
            </div>
            <div id="hyrr-cal-pref-mount"></div>
            <div id="hyrr-cal-popover-mount"></div>
            <div id="hyrr-cal-modal-mount"></div>
        `;
    }

    render() {
        this.renderHeader();
        this.renderControls();
        this.renderFilters();
        this.renderBody();
    }

    renderHeader() {
        const headerEl = this.container.querySelector('#hyrr-cal-header');
        if (!headerEl) return;

        let roleBadgeClass = 'user';
        if (this.role === 'SUPER_ADMIN') roleBadgeClass = 'superadmin';
        else if (this.role.includes('COMPANY') || this.role === 'RECRUITER') roleBadgeClass = 'company';

        const roleDisplay = this.role.replace('_', ' ');

        const calendarOptions = [
            `<option value="all" ${this.selectedCalendarId === 'all' ? 'selected' : ''}>Unified (All Calendars)</option>`
        ];

        this.calendars.forEach(cal => {
            const label = `${cal.name || 'Calendar'} (${cal.scope || 'PERSONAL'})`;
            const isSel = String(cal.id) === String(this.selectedCalendarId);
            calendarOptions.push(`<option value="${cal.id}" ${isSel ? 'selected' : ''}>${label}</option>`);
        });

        headerEl.innerHTML = `
            <div class="hyrr-cal-header-left">
                <div class="hyrr-cal-title-row">
                    <h1 class="hyrr-cal-title">${this.escapeHtml(this.title)}</h1>
                    <span class="hyrr-cal-role-badge ${roleBadgeClass}">${this.escapeHtml(roleDisplay)}</span>
                </div>
                <p class="hyrr-cal-subtitle">Synchronized enterprise calendar events, interviews, and team availability.</p>
            </div>
            <div class="hyrr-cal-header-actions">
                ${this.calendars.length > 0 ? `
                    <div class="hyrr-cal-select-wrap">
                        <label for="hyrr-cal-switcher" class="sr-only" style="position:absolute; width:1px; height:1px; overflow:hidden;">Select Calendar</label>
                        <select class="hyrr-cal-select" id="hyrr-cal-switcher" title="Select Calendar Context">
                            ${calendarOptions.join('')}
                        </select>
                        <span class="hyrr-cal-select-icon">▾</span>
                    </div>
                ` : ''}

                ${this.showSharing && this.selectedCalendarId !== 'all' ? `
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-share-cal" title="Manage calendar access & permissions">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
                        Share
                    </button>
                ` : ''}

                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-timezone" title="Manage time zone preferences and convert times">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
                    Timezone
                </button>

                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-sync-providers" title="External calendar integrations and synchronization">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><polyline points="1 20 1 14 7 14"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/></svg>
                    Sync & Providers <span id="hyrr-cal-conflict-badge" style="display:none; background:#DC2626; color:white; border-radius:10px; padding:1px 6px; font-size:0.7rem; font-weight:700; margin-left:4px;">0</span>
                </button>

                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-availability" title="Manage working hours, buffers, and availability exceptions">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    Availability
                </button>

                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-notifications-reminders" title="Manage notification and reminder preferences">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                    Reminders
                </button>

                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-automations" title="Calendar workflows, automation rules, triggers and execution history">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>
                    Automations
                </button>

                ${['SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER'].includes(this.role) ? `
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-admin-analytics" title="Calendar administration, audit logs, analytics and integration health">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 20V10M12 20V4M6 20v-6"/></svg>
                        Analytics & Audit
                    </button>
                ` : ''}

                ${this.showCreate ? `
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-create-event" title="Schedule new event">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                        New Event
                    </button>
                ` : ''}
            </div>
        `;

        const switcher = headerEl.querySelector('#hyrr-cal-switcher');
        if (switcher) {
            switcher.addEventListener('change', async (e) => {
                this.selectedCalendarId = e.target.value;
                await this.loadEvents();
            });
        }

        const adminBtn = headerEl.querySelector('#btn-admin-analytics');
        if (adminBtn) {
            adminBtn.addEventListener('click', () => this.openAdminAnalyticsModal());
        }

        const autoBtn = headerEl.querySelector('#btn-automations');
        if (autoBtn) {
            autoBtn.addEventListener('click', () => this.openAutomationsModal());
        }

        const createBtn = headerEl.querySelector('#btn-create-event');
        if (createBtn) {
            createBtn.addEventListener('click', () => this.openCreateEventModal());
        }

        const shareBtn = headerEl.querySelector('#btn-share-cal');
        if (shareBtn) {
            shareBtn.addEventListener('click', () => this.openSharingModal());
        }

        const availBtn = headerEl.querySelector('#btn-availability');
        if (availBtn) {
            availBtn.addEventListener('click', () => this.openAvailabilityModal());
        }

        const tzBtn = headerEl.querySelector('#btn-timezone');
        if (tzBtn) {
            tzBtn.addEventListener('click', () => this.openTimezoneModal());
        }

        const syncBtn = headerEl.querySelector('#btn-sync-providers');
        if (syncBtn) {
            syncBtn.addEventListener('click', () => this.openSyncProvidersModal());
        }

        const notifBtn = headerEl.querySelector('#btn-notifications-reminders');
        if (notifBtn) {
            notifBtn.addEventListener('click', () => this.openNotificationsRemindersModal());
        }
    }

    renderControls() {
        const controlsEl = this.container.querySelector('#hyrr-cal-controls');
        if (!controlsEl) return;

        const periodText = this.getFormattedPeriodLabel();

        controlsEl.innerHTML = `
            <div class="hyrr-cal-nav-group">
                <button type="button" class="hyrr-cal-icon-btn" id="hyrr-cal-prev" title="Previous period" aria-label="Previous period">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="15 18 9 12 15 6"/></svg>
                </button>
                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="hyrr-cal-today" title="Jump to today">Today</button>
                <button type="button" class="hyrr-cal-icon-btn" id="hyrr-cal-next" title="Next period" aria-label="Next period">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg>
                </button>
                <span class="hyrr-cal-period-label">${this.escapeHtml(periodText)}</span>
            </div>

            <div class="hyrr-cal-view-pills" role="tablist" aria-label="Calendar view switcher">
                <button type="button" role="tab" class="hyrr-cal-view-pill ${this.currentView === 'month' ? 'active' : ''}" data-view="month" aria-selected="${this.currentView === 'month'}">Month</button>
                <button type="button" role="tab" class="hyrr-cal-view-pill ${this.currentView === 'week' ? 'active' : ''}" data-view="week" aria-selected="${this.currentView === 'week'}">Week</button>
                <button type="button" role="tab" class="hyrr-cal-view-pill ${this.currentView === 'day' ? 'active' : ''}" data-view="day" aria-selected="${this.currentView === 'day'}">Day</button>
                <button type="button" role="tab" class="hyrr-cal-view-pill ${this.currentView === 'agenda' ? 'active' : ''}" data-view="agenda" aria-selected="${this.currentView === 'agenda'}">Agenda</button>
                <button type="button" role="tab" class="hyrr-cal-view-pill ${this.currentView === 'timeline' ? 'active' : ''}" data-view="timeline" aria-selected="${this.currentView === 'timeline'}">Timeline</button>
            </div>
        `;

        controlsEl.querySelector('#hyrr-cal-prev')?.addEventListener('click', () => this.navigatePeriod(-1));
        controlsEl.querySelector('#hyrr-cal-next')?.addEventListener('click', () => this.navigatePeriod(1));
        controlsEl.querySelector('#hyrr-cal-today')?.addEventListener('click', () => this.resetToToday());

        controlsEl.querySelectorAll('.hyrr-cal-view-pill').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const targetView = e.currentTarget.getAttribute('data-view');
                this.switchView(targetView);
            });
        });
    }

    renderFilters() {
        const filtersEl = this.container.querySelector('#hyrr-cal-filters');
        if (!filtersEl) return;

        const activeCount = (this.typeFilter !== 'ALL' ? 1 : 0) +
                            (this.statusFilter !== 'ALL' ? 1 : 0) +
                            (this.interviewRoundFilter !== 'ALL' ? 1 : 0) +
                            (this.meetingModeFilter !== 'ALL' ? 1 : 0) +
                            (this.searchQuery ? 1 : 0);

        filtersEl.innerHTML = `
            <div class="hyrr-cal-filters-left">
                <div class="hyrr-cal-search-wrap">
                    <svg class="hyrr-cal-search-icon" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                    <input type="text" class="hyrr-cal-search-input" id="cal-search-input" placeholder="Search events & candidates..." value="${this.escapeHtml(this.searchQuery)}" aria-label="Search calendar events">
                </div>

                <select class="hyrr-cal-filter-select" id="cal-type-filter" title="Filter by Event Type" aria-label="Filter by Event Type">
                    <option value="ALL" ${this.typeFilter === 'ALL' ? 'selected' : ''}>All Types</option>
                    <option value="INTERVIEW" ${this.typeFilter === 'INTERVIEW' ? 'selected' : ''}>Interview</option>
                    <option value="SCREENING" ${this.typeFilter === 'SCREENING' ? 'selected' : ''}>Screening</option>
                    <option value="MEETING" ${this.typeFilter === 'MEETING' ? 'selected' : ''}>Meeting</option>
                    <option value="DEADLINE" ${this.typeFilter === 'DEADLINE' ? 'selected' : ''}>Deadline</option>
                    <option value="REVIEW" ${this.typeFilter === 'REVIEW' ? 'selected' : ''}>Review</option>
                </select>

                <select class="hyrr-cal-filter-select" id="cal-status-filter" title="Filter by Event Status" aria-label="Filter by Event Status">
                    <option value="ALL" ${this.statusFilter === 'ALL' ? 'selected' : ''}>All Statuses</option>
                    <option value="SCHEDULED" ${this.statusFilter === 'SCHEDULED' ? 'selected' : ''}>Scheduled</option>
                    <option value="CONFIRMED" ${this.statusFilter === 'CONFIRMED' ? 'selected' : ''}>Confirmed</option>
                    <option value="COMPLETED" ${this.statusFilter === 'COMPLETED' ? 'selected' : ''}>Completed</option>
                    <option value="CANCELLED" ${this.statusFilter === 'CANCELLED' ? 'selected' : ''}>Cancelled</option>
                </select>

                <select class="hyrr-cal-filter-select" id="cal-round-filter" title="Filter by Interview Round" aria-label="Filter by Interview Round">
                    <option value="ALL" ${this.interviewRoundFilter === 'ALL' ? 'selected' : ''}>All Rounds</option>
                    <option value="HR" ${this.interviewRoundFilter === 'HR' ? 'selected' : ''}>HR Round</option>
                    <option value="TECHNICAL" ${this.interviewRoundFilter === 'TECHNICAL' ? 'selected' : ''}>Technical</option>
                    <option value="MANAGERIAL" ${this.interviewRoundFilter === 'MANAGERIAL' ? 'selected' : ''}>Managerial</option>
                    <option value="SYSTEM_DESIGN" ${this.interviewRoundFilter === 'SYSTEM_DESIGN' ? 'selected' : ''}>System Design</option>
                    <option value="BEHAVIORAL" ${this.interviewRoundFilter === 'BEHAVIORAL' ? 'selected' : ''}>Behavioral</option>
                </select>

                <select class="hyrr-cal-filter-select" id="cal-mode-filter" title="Filter by Meeting Format" aria-label="Filter by Meeting Format">
                    <option value="ALL" ${this.meetingModeFilter === 'ALL' ? 'selected' : ''}>All Formats</option>
                    <option value="VIDEO" ${this.meetingModeFilter === 'VIDEO' ? 'selected' : ''}>Video Meeting</option>
                    <option value="IN_PERSON" ${this.meetingModeFilter === 'IN_PERSON' ? 'selected' : ''}>In-Person</option>
                    <option value="PHONE" ${this.meetingModeFilter === 'PHONE' ? 'selected' : ''}>Phone Call</option>
                </select>

                ${activeCount > 0 ? `
                    <span class="hyrr-cal-filter-badge" id="hyrr-cal-active-badge">${activeCount} active</span>
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="cal-clear-filters" style="padding: 4px 10px; font-size: 0.75rem;">
                        Clear All
                    </button>
                ` : ''}
            </div>

            <div class="hyrr-cal-filters-right">
                <button type="button" class="hyrr-cal-icon-btn" id="hyrr-cal-pref-btn" title="Calendar Preferences" aria-label="Calendar Preferences">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                </button>
                <button type="button" class="hyrr-cal-icon-btn" id="cal-refresh-btn" title="Refresh calendar events" aria-label="Refresh calendar">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                </button>
            </div>
        `;

        const searchInput = filtersEl.querySelector('#cal-search-input');
        if (searchInput) {
            searchInput.addEventListener('input', (e) => {
                this.searchQuery = e.target.value;
                this.renderBody();
            });
        }

        const typeSelect = filtersEl.querySelector('#cal-type-filter');
        if (typeSelect) {
            typeSelect.addEventListener('change', async (e) => {
                this.typeFilter = e.target.value;
                await this.loadEvents();
            });
        }

        const statusSelect = filtersEl.querySelector('#cal-status-filter');
        if (statusSelect) {
            statusSelect.addEventListener('change', async (e) => {
                this.statusFilter = e.target.value;
                await this.loadEvents();
            });
        }

        const roundSelect = filtersEl.querySelector('#cal-round-filter');
        if (roundSelect) {
            roundSelect.addEventListener('change', async (e) => {
                this.interviewRoundFilter = e.target.value;
                await this.loadEvents();
            });
        }

        const modeSelect = filtersEl.querySelector('#cal-mode-filter');
        if (modeSelect) {
            modeSelect.addEventListener('change', async (e) => {
                this.meetingModeFilter = e.target.value;
                await this.loadEvents();
            });
        }

        filtersEl.querySelector('#cal-clear-filters')?.addEventListener('click', async () => {
            this.typeFilter = 'ALL';
            this.statusFilter = 'ALL';
            this.interviewRoundFilter = 'ALL';
            this.meetingModeFilter = 'ALL';
            this.searchQuery = '';
            await this.loadEvents();
        });

        filtersEl.querySelector('#hyrr-cal-pref-btn')?.addEventListener('click', () => {
            this.openPreferencesModal();
        });

        filtersEl.querySelector('#cal-refresh-btn')?.addEventListener('click', async () => {
            await this.loadEvents();
        });
    }

    getFormattedPeriodLabel() {
        const monthNames = [
            'January', 'February', 'March', 'April', 'May', 'June',
            'July', 'August', 'September', 'October', 'November', 'December'
        ];
        const m = monthNames[this.currentDate.getMonth()];
        const y = this.currentDate.getFullYear();

        if (this.currentView === 'month' || this.currentView === 'agenda') {
            return `${m} ${y}`;
        }
        if (this.currentView === 'day') {
            const weekday = this.currentDate.toLocaleDateString(undefined, { weekday: 'long' });
            return `${weekday}, ${m} ${this.currentDate.getDate()}, ${y}`;
        }
        if (this.currentView === 'week' || this.currentView === 'timeline') {
            const curr = new Date(this.currentDate);
            const dayOfWeek = (curr.getDay() + 6) % 7;
            const monday = new Date(curr);
            monday.setDate(curr.getDate() - dayOfWeek);
            const sunday = new Date(monday);
            sunday.setDate(monday.getDate() + 6);

            const m1 = monthNames[monday.getMonth()].slice(0, 3);
            const m2 = monthNames[sunday.getMonth()].slice(0, 3);
            if (monday.getMonth() === sunday.getMonth()) {
                return `${m1} ${monday.getDate()} – ${sunday.getDate()}, ${y}`;
            } else {
                return `${m1} ${monday.getDate()} – ${m2} ${sunday.getDate()}, ${sunday.getFullYear()}`;
            }
        }
        return `${m} ${y}`;
    }

    navigatePeriod(delta) {
        this.clearCurrentTimeInterval();
        if (this.currentView === 'month') {
            this.currentDate.setMonth(this.currentDate.getMonth() + delta);
        } else if (this.currentView === 'week' || this.currentView === 'timeline') {
            this.currentDate.setDate(this.currentDate.getDate() + (delta * 7));
        } else if (this.currentView === 'day') {
            this.currentDate.setDate(this.currentDate.getDate() + delta);
        } else {
            this.currentDate.setMonth(this.currentDate.getMonth() + delta);
        }
        this.syncUrlParams();
        this.loadEvents();
    }

    resetToToday() {
        this.clearCurrentTimeInterval();
        this.currentDate = new Date();
        this.selectedDate = new Date();
        this.syncUrlParams();
        this.loadEvents();
    }

    renderBodyState() {
        const bodyEl = this.container.querySelector('#hyrr-cal-body');
        if (!bodyEl) return;

        if (this.isLoading) {
            bodyEl.innerHTML = `
                <div class="hyrr-cal-state-box" aria-busy="true">
                    <div class="hyrr-cal-spinner"></div>
                    <div class="hyrr-cal-state-title">Loading calendar events...</div>
                    <div class="hyrr-cal-state-desc">Synchronizing appointments and interview schedules from HirrApp backend.</div>
                </div>
            `;
        }
    }

    renderBody() {
        const bodyEl = this.container.querySelector('#hyrr-cal-body');
        if (!bodyEl) return;

        if (this.isForbidden) {
            bodyEl.innerHTML = `
                <div class="hyrr-cal-state-box hyrr-cal-state-forbidden">
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>
                    <div class="hyrr-cal-state-title">Access Restricted</div>
                    <div class="hyrr-cal-state-desc">You do not have permission to view this calendar. Contact the organization administrator or calendar owner.</div>
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-forbidden-reset">Switch to Unified View</button>
                </div>
            `;
            bodyEl.querySelector('#btn-forbidden-reset')?.addEventListener('click', () => {
                this.selectedCalendarId = 'all';
                this.loadEvents();
            });
            return;
        }

        if (this.loadError) {
            bodyEl.innerHTML = `
                <div class="hyrr-cal-state-box hyrr-cal-state-error">
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#DC2626" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>
                    <div class="hyrr-cal-state-title">Unable to Load Calendar Data</div>
                    <div class="hyrr-cal-state-desc">A network or server error occurred while retrieving your schedule.</div>
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-cal-retry">Retry Connection</button>
                </div>
            `;
            bodyEl.querySelector('#btn-cal-retry')?.addEventListener('click', () => this.loadEvents());
            return;
        }

        if (this.currentView === 'month') {
            this.renderMonthGrid(bodyEl);
        } else if (this.currentView === 'week') {
            this.renderWeekGrid(bodyEl);
        } else if (this.currentView === 'day') {
            this.renderDayGrid(bodyEl);
        } else if (this.currentView === 'agenda') {
            this.renderAgendaView(bodyEl);
        } else if (this.currentView === 'timeline') {
            this.renderTimelineView(bodyEl);
        }
    }

    // =========================================================================
    // MONTH VIEW IMPLEMENTATION
    // =========================================================================
    renderMonthGrid(bodyEl) {
        const year = this.currentDate.getFullYear();
        const month = this.currentDate.getMonth();
        const today = new Date();
        const isCurrentMonthViewing = today.getFullYear() === year && today.getMonth() === month;

        const firstDay = new Date(year, month, 1);
        const lastDay = new Date(year, month + 1, 0);
        const daysInMonth = lastDay.getDate();

        // 0 = Monday, 6 = Sunday
        const startDayIndex = (firstDay.getDay() + 6) % 7;
        const prevMonthLastDay = new Date(year, month, 0).getDate();

        // Map events by date YYYY-MM-DD
        const filteredEvents = this.getFilteredEvents();
        const eventMap = {};
        filteredEvents.forEach(e => {
            if (!e.startTime) return;
            const dateKey = e.startTime.split('T')[0];
            if (!eventMap[dateKey]) eventMap[dateKey] = [];
            eventMap[dateKey].push(e);
        });

        // Sort events chronologically inside each day
        Object.keys(eventMap).forEach(key => {
            eventMap[key].sort((a, b) => new Date(a.startTime) - new Date(b.startTime));
        });

        let cellsHtml = '';

        // Previous month filler days
        for (let i = startDayIndex - 1; i >= 0; i--) {
            const dayNum = prevMonthLastDay - i;
            const prevMonthDate = new Date(year, month - 1, dayNum);
            const dateStr = this.formatDateISO(prevMonthDate).split('T')[0];
            cellsHtml += `
                <div class="hyrr-cal-cell other-month" data-date="${dateStr}">
                    <div class="hyrr-cal-cell-header">
                        <span class="hyrr-cal-day-num">${dayNum}</span>
                    </div>
                </div>
            `;
        }

        const selectedStr = this.formatDateISO(this.selectedDate).split('T')[0];

        // Current month days
        for (let day = 1; day <= daysInMonth; day++) {
            const isToday = isCurrentMonthViewing && today.getDate() === day;
            const dateStr = `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
            const isSelected = dateStr === selectedStr;
            const dayEvents = eventMap[dateStr] || [];

            const maxVisible = 3;
            const visibleEvents = dayEvents.slice(0, maxVisible);
            const remainingCount = dayEvents.length - maxVisible;

            const eventsListHtml = visibleEvents.map(e => {
                const typeClass = this.getTypeClass(e.eventType);
                const timeStr = this.formatShortTime(e.startTime);
                const titleText = e.masked ? 'Busy' : (e.title || 'Event');
                return `
                    <div class="hyrr-cal-event-pill ${typeClass}" data-event-id="${e.id}" role="button" tabindex="0" title="${this.escapeHtml(titleText)} (${timeStr})">
                        <span class="hyrr-cal-event-time">${timeStr}</span>
                        <span>${this.escapeHtml(titleText)}</span>
                    </div>
                `;
            }).join('');

            const moreLinkHtml = remainingCount > 0 ? `
                <span class="hyrr-cal-more-link" data-more-date="${dateStr}" role="button" tabindex="0">
                    +${remainingCount} more
                </span>
            ` : '';

            cellsHtml += `
                <div class="hyrr-cal-cell ${isToday ? 'today' : ''} ${isSelected ? 'selected' : ''}" data-date="${dateStr}">
                    <div class="hyrr-cal-cell-header">
                        <span class="hyrr-cal-day-num">${day}</span>
                    </div>
                    <div class="hyrr-cal-event-list">
                        ${eventsListHtml}
                        ${moreLinkHtml}
                    </div>
                </div>
            `;
        }

        // Next month filler days to complete a 7-day grid row
        const totalRendered = startDayIndex + daysInMonth;
        const remainder = totalRendered % 7;
        const nextMonthDays = remainder > 0 ? 7 - remainder : 0;
        for (let day = 1; day <= nextMonthDays; day++) {
            const nextMonthDate = new Date(year, month + 1, day);
            const dateStr = this.formatDateISO(nextMonthDate).split('T')[0];
            cellsHtml += `
                <div class="hyrr-cal-cell other-month" data-date="${dateStr}">
                    <div class="hyrr-cal-cell-header">
                        <span class="hyrr-cal-day-num">${day}</span>
                    </div>
                </div>
            `;
        }

        bodyEl.innerHTML = `
            <div class="hyrr-cal-weekdays">
                <div class="hyrr-cal-weekday">Mon</div>
                <div class="hyrr-cal-weekday">Tue</div>
                <div class="hyrr-cal-weekday">Wed</div>
                <div class="hyrr-cal-weekday">Thu</div>
                <div class="hyrr-cal-weekday">Fri</div>
                <div class="hyrr-cal-weekday">Sat</div>
                <div class="hyrr-cal-weekday">Sun</div>
            </div>
            <div class="hyrr-cal-grid-month">
                ${cellsHtml}
            </div>
        `;

        // Handle cell selection and switching to Day View on cell click
        bodyEl.querySelectorAll('.hyrr-cal-cell[data-date]').forEach(cell => {
            cell.addEventListener('click', (e) => {
                // If user clicked directly on an event pill or more link, do not jump
                if (e.target.closest('[data-event-id]') || e.target.closest('[data-more-date]')) {
                    return;
                }
                const dateStr = cell.getAttribute('data-date');
                if (dateStr) {
                    this.selectedDate = new Date(dateStr + 'T00:00:00');
                    this.currentDate = new Date(dateStr + 'T00:00:00');
                    this.currentView = 'day';
                    this.loadEvents();
                }
            });
        });

        // Handle "+N more" click
        bodyEl.querySelectorAll('[data-more-date]').forEach(link => {
            link.addEventListener('click', (e) => {
                e.stopPropagation();
                const dStr = link.getAttribute('data-more-date');
                const allForDay = eventMap[dStr] || [];
                this.openDayEventsPopover(dStr, allForDay, link);
            });
        });

        this.bindEventClicks(bodyEl);
    }

    openDayEventsPopover(dateStr, dayEvents, anchorEl) {
        const mount = document.getElementById('hyrr-cal-popover-mount');
        if (!mount) return;

        const dateObj = new Date(dateStr + 'T00:00:00');
        const formattedDate = dateObj.toLocaleDateString(undefined, {
            weekday: 'short', month: 'short', day: 'numeric', year: 'numeric'
        });

        const itemsHtml = dayEvents.map(e => {
            const typeClass = this.getTypeClass(e.eventType);
            const timeStr = this.formatShortTime(e.startTime);
            const titleText = e.masked ? 'Busy' : (e.title || 'Event');
            return `
                <div class="hyrr-cal-event-pill ${typeClass}" data-event-id="${e.id}" role="button" tabindex="0" style="padding: 6px 10px; font-size: 0.8rem;">
                    <span class="hyrr-cal-event-time">${timeStr}</span>
                    <span style="font-weight: 700;">${this.escapeHtml(titleText)}</span>
                </div>
            `;
        }).join('');

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-popover-backdrop" style="background: rgba(15, 23, 42, 0.4);">
                <div class="hyrr-cal-day-popover-card" role="dialog" aria-modal="true" aria-label="Events on ${formattedDate}">
                    <div class="hyrr-cal-day-popover-head">
                        <span>${this.escapeHtml(formattedDate)} (${dayEvents.length} events)</span>
                        <button type="button" class="hyrr-modal-close" id="btn-close-popover" aria-label="Close popover">×</button>
                    </div>
                    <div class="hyrr-cal-day-popover-list">
                        ${itemsHtml}
                    </div>
                </div>
            </div>
        `;

        mount.querySelector('#btn-close-popover')?.addEventListener('click', () => this.closePopover());
        mount.querySelector('#hyrr-popover-backdrop')?.addEventListener('click', (e) => {
            if (e.target.id === 'hyrr-popover-backdrop') this.closePopover();
        });

        this.bindEventClicks(mount);
    }

    closePopover() {
        const mount = document.getElementById('hyrr-cal-popover-mount');
        if (mount) mount.innerHTML = '';
    }

    // =========================================================================
    // WEEK VIEW IMPLEMENTATION (24-Hour Time Grid with Concurrent Overlap)
    // =========================================================================
    renderWeekGrid(bodyEl) {
        const curr = new Date(this.currentDate);
        const dayOfWeek = (curr.getDay() + 6) % 7;
        const monday = new Date(curr);
        monday.setDate(curr.getDate() - dayOfWeek);

        const todayStr = this.formatDateISO(new Date()).split('T')[0];
        const dayNames = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

        const weekDates = [];
        for (let i = 0; i < 7; i++) {
            const d = new Date(monday);
            d.setDate(monday.getDate() + i);
            weekDates.push(d);
        }

        const filteredEvents = this.getFilteredEvents();

        // Separate All-Day events from timed events
        const allDayMap = {};
        const timedMap = {};
        weekDates.forEach(d => {
            const k = this.formatDateISO(d).split('T')[0];
            allDayMap[k] = [];
            timedMap[k] = [];
        });

        filteredEvents.forEach(e => {
            if (!e.startTime) return;
            const dateKey = e.startTime.split('T')[0];
            const isAllDay = e.isAllDay || (e.startTime.endsWith('00:00:00') && e.endTime && e.endTime.endsWith('23:59:59'));
            if (isAllDay && allDayMap[dateKey]) {
                allDayMap[dateKey].push(e);
            } else if (timedMap[dateKey]) {
                timedMap[dateKey].push(e);
            }
        });

        // 1. Sticky Week Header
        let headCellsHtml = '';
        weekDates.forEach((d, i) => {
            const dateStr = this.formatDateISO(d).split('T')[0];
            const isToday = dateStr === todayStr;
            headCellsHtml += `
                <div class="hyrr-cal-week-head-cell ${isToday ? 'today' : ''}" data-date="${dateStr}">
                    <div class="hyrr-cal-week-day-name">${dayNames[i]}</div>
                    <div class="hyrr-cal-week-day-num">${d.getDate()}</div>
                </div>
            `;
        });

        // 2. All-Day Row
        let allDayCellsHtml = '';
        weekDates.forEach(d => {
            const dateStr = this.formatDateISO(d).split('T')[0];
            const dayAllDay = allDayMap[dateStr] || [];
            const pills = dayAllDay.map(e => {
                const typeClass = this.getTypeClass(e.eventType);
                const titleText = e.masked ? 'Busy' : (e.title || 'All-Day Event');
                return `
                    <div class="hyrr-cal-event-pill ${typeClass}" data-event-id="${e.id}" role="button" tabindex="0" title="${this.escapeHtml(titleText)}">
                        <span>${this.escapeHtml(titleText)}</span>
                    </div>
                `;
            }).join('');
            allDayCellsHtml += `<div class="hyrr-cal-allday-day-slot">${pills}</div>`;
        });

        // 3. 24-Hour Time Axis
        let timeAxisHtml = '';
        for (let hour = 0; hour < 24; hour++) {
            const label = this.formatHourLabel(hour);
            timeAxisHtml += `<div class="hyrr-cal-axis-hour">${label}</div>`;
        }

        // 4. Day Columns and Hourly Slots
        let dayColsHtml = '';
        weekDates.forEach(d => {
            const dateStr = this.formatDateISO(d).split('T')[0];
            const isToday = dateStr === todayStr;

            // Hourly background slots (clickable to schedule)
            let slotsHtml = '';
            for (let hour = 0; hour < 24; hour++) {
                slotsHtml += `
                    <div class="hyrr-cal-timegrid-slot" data-date="${dateStr}" data-hour="${hour}" title="Click to schedule at ${this.formatHourLabel(hour)}"></div>
                `;
            }

            // Timed Events in this column with overlap positioning
            const eventsForDay = timedMap[dateStr] || [];
            const layoutEvents = this.calculateEventColumns(eventsForDay);

            let eventsHtml = layoutEvents.map(item => {
                const e = item.event;
                const typeClass = this.getTypeClass(e.eventType);
                const titleText = e.masked ? 'Busy' : (e.title || 'Event');
                const timeStr = `${this.formatShortTime(e.startTime)} - ${this.formatShortTime(e.endTime)}`;

                const top = item.top;
                const height = Math.max(item.height, 22);
                const left = (item.colIndex / item.totalCols) * 100;
                const width = (100 / item.totalCols);

                return `
                    <div class="hyrr-cal-grid-event ${typeClass}" 
                         data-event-id="${e.id}"
                         role="button" 
                         tabindex="0"
                         style="top: ${top}px; height: ${height}px; left: calc(${left}% + 1px); width: calc(${width}% - 2px);"
                         title="${this.escapeHtml(titleText)} (${timeStr})">
                        <div style="font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                            ${this.escapeHtml(titleText)}
                        </div>
                        <div style="font-size: 0.65rem; opacity: 0.85;">
                            ${timeStr}
                        </div>
                    </div>
                `;
            }).join('');

            // Live red line if today
            const nowLineHtml = isToday ? `
                <div class="hyrr-cal-now-line" id="hyrr-cal-week-now-line">
                    <span class="hyrr-cal-now-bullet"></span>
                    <span class="hyrr-cal-now-badge" id="hyrr-cal-week-now-badge"></span>
                </div>
            ` : '';

            dayColsHtml += `
                <div class="hyrr-cal-timegrid-col ${isToday ? 'today' : ''}" data-col-date="${dateStr}">
                    ${slotsHtml}
                    ${eventsHtml}
                    ${nowLineHtml}
                </div>
            `;
        });

        bodyEl.innerHTML = `
            <div class="hyrr-cal-week-sticky-head">
                <div class="hyrr-cal-week-head-corner"></div>
                <div class="hyrr-cal-week-head-cols">${headCellsHtml}</div>
            </div>
            <div class="hyrr-cal-allday-row">
                <div class="hyrr-cal-allday-label">All-Day</div>
                <div class="hyrr-cal-allday-content">${allDayCellsHtml}</div>
            </div>
            <div class="hyrr-cal-timegrid-container" id="hyrr-week-scroll-container">
                <div class="hyrr-cal-timegrid-body">
                    <div class="hyrr-cal-time-axis">${timeAxisHtml}</div>
                    <div class="hyrr-cal-timegrid-cols">${dayColsHtml}</div>
                </div>
            </div>
        `;

        // Bind slot clicks to schedule new event
        bodyEl.querySelectorAll('.hyrr-cal-timegrid-slot').forEach(slot => {
            slot.addEventListener('click', () => {
                const dateStr = slot.getAttribute('data-date');
                const hour = parseInt(slot.getAttribute('data-hour'), 10);
                this.openCreateEventModal(dateStr, hour);
            });
        });

        this.bindEventClicks(bodyEl);
        this.scrollToBusinessHour('hyrr-week-scroll-container');
        this.setupCurrentTimeIndicator('hyrr-cal-week-now-line', 'hyrr-cal-week-now-badge');
    }

    // =========================================================================
    // DAY VIEW IMPLEMENTATION (24-Hour Detailed Time Grid)
    // =========================================================================
    renderDayGrid(bodyEl) {
        const dateStr = this.formatDateISO(this.currentDate).split('T')[0];
        const todayStr = this.formatDateISO(new Date()).split('T')[0];
        const isToday = dateStr === todayStr;

        const filteredEvents = this.getFilteredEvents();
        const dayEvents = filteredEvents.filter(e => e.startTime && e.startTime.startsWith(dateStr));

        // Separate All-Day from timed
        const allDayEvents = [];
        const timedEvents = [];

        dayEvents.forEach(e => {
            const isAllDay = e.isAllDay || (e.startTime.endsWith('00:00:00') && e.endTime && e.endTime.endsWith('23:59:59'));
            if (isAllDay) allDayEvents.push(e);
            else timedEvents.push(e);
        });

        // All-Day Pills
        const allDayPills = allDayEvents.map(e => {
            const typeClass = this.getTypeClass(e.eventType);
            const titleText = e.masked ? 'Busy' : (e.title || 'All-Day Event');
            return `
                <div class="hyrr-cal-event-pill ${typeClass}" data-event-id="${e.id}" role="button" tabindex="0" title="${this.escapeHtml(titleText)}">
                    <span>${this.escapeHtml(titleText)}</span>
                </div>
            `;
        }).join('');

        // 24-Hour Time Axis
        let timeAxisHtml = '';
        for (let hour = 0; hour < 24; hour++) {
            timeAxisHtml += `<div class="hyrr-cal-axis-hour">${this.formatHourLabel(hour)}</div>`;
        }

        // Hourly slots
        let slotsHtml = '';
        for (let hour = 0; hour < 24; hour++) {
            slotsHtml += `
                <div class="hyrr-cal-timegrid-slot" data-date="${dateStr}" data-hour="${hour}" title="Click to schedule at ${this.formatHourLabel(hour)}"></div>
            `;
        }

        // Layout timed events with overlap calculations
        const layoutEvents = this.calculateEventColumns(timedEvents);
        let eventsHtml = layoutEvents.map(item => {
            const e = item.event;
            const typeClass = this.getTypeClass(e.eventType);
            const titleText = e.masked ? 'Busy' : (e.title || 'Event');
            const timeStr = `${this.formatShortTime(e.startTime)} - ${this.formatShortTime(e.endTime)}`;

            const top = item.top;
            const height = Math.max(item.height, 24);
            const left = (item.colIndex / item.totalCols) * 100;
            const width = (100 / item.totalCols);

            return `
                <div class="hyrr-cal-grid-event ${typeClass}" 
                     data-event-id="${e.id}"
                     role="button" 
                     tabindex="0"
                     style="top: ${top}px; height: ${height}px; left: calc(${left}% + 2px); width: calc(${width}% - 4px);"
                     title="${this.escapeHtml(titleText)} (${timeStr})">
                    <div style="font-weight: 700; font-size: 0.8rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                        ${this.escapeHtml(titleText)}
                    </div>
                    <div style="font-size: 0.7rem; opacity: 0.85;">
                        ${timeStr} ${e.location ? `• ${this.escapeHtml(e.location)}` : ''}
                    </div>
                </div>
            `;
        }).join('');

        // Live red line if today
        const nowLineHtml = isToday ? `
            <div class="hyrr-cal-now-line" id="hyrr-cal-day-now-line">
                <span class="hyrr-cal-now-bullet"></span>
                <span class="hyrr-cal-now-badge" id="hyrr-cal-day-now-badge"></span>
            </div>
        ` : '';

        bodyEl.innerHTML = `
            <div class="hyrr-cal-day-header" style="padding: 14px 20px;">
                <div class="hyrr-cal-day-title">${this.getFormattedPeriodLabel()}</div>
                ${this.showCreate ? `
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-day-add">
                        + Schedule on this Day
                    </button>
                ` : ''}
            </div>

            ${allDayEvents.length > 0 ? `
                <div class="hyrr-cal-allday-row">
                    <div class="hyrr-cal-allday-label">All-Day</div>
                    <div class="hyrr-cal-allday-content single-day" style="padding: 6px 12px; display: flex; flex-wrap: wrap; gap: 6px;">
                        ${allDayPills}
                    </div>
                </div>
            ` : ''}

            <div class="hyrr-cal-timegrid-container" id="hyrr-day-scroll-container">
                <div class="hyrr-cal-timegrid-body">
                    <div class="hyrr-cal-time-axis">${timeAxisHtml}</div>
                    <div class="hyrr-cal-timegrid-cols single-day">
                        <div class="hyrr-cal-timegrid-col ${isToday ? 'today' : ''}" style="width: 100%;">
                            ${slotsHtml}
                            ${eventsHtml}
                            ${nowLineHtml}
                        </div>
                    </div>
                </div>
            </div>
        `;

        bodyEl.querySelector('#btn-day-add')?.addEventListener('click', () => {
            this.openCreateEventModal(this.currentDate);
        });

        // Click on hourly slot to schedule
        bodyEl.querySelectorAll('.hyrr-cal-timegrid-slot').forEach(slot => {
            slot.addEventListener('click', () => {
                const dStr = slot.getAttribute('data-date');
                const hour = parseInt(slot.getAttribute('data-hour'), 10);
                this.openCreateEventModal(dStr, hour);
            });
        });

        this.bindEventClicks(bodyEl);
        this.scrollToBusinessHour('hyrr-day-scroll-container');
        this.setupCurrentTimeIndicator('hyrr-cal-day-now-line', 'hyrr-cal-day-now-badge');
    }

    // =========================================================================
    // AGENDA / LIST VIEW IMPLEMENTATION
    // =========================================================================
    renderAgendaView(bodyEl) {
        const filteredEvents = this.getFilteredEvents();

        if (!filteredEvents || filteredEvents.length === 0) {
            bodyEl.innerHTML = `
                <div class="hyrr-cal-state-box">
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                    <div class="hyrr-cal-state-title">No scheduled events</div>
                    <div class="hyrr-cal-state-desc">No calendar appointments or interviews found matching the current period and filters.</div>
                    ${this.showCreate ? `<button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-agenda-create" style="margin-top:10px;">Schedule Event</button>` : ''}
                </div>
            `;
            bodyEl.querySelector('#btn-agenda-create')?.addEventListener('click', () => this.openCreateEventModal());
            return;
        }

        // Group events chronologically by date
        const groups = {};
        filteredEvents.forEach(e => {
            const dateKey = (e.startTime || '').split('T')[0] || 'Unscheduled';
            if (!groups[dateKey]) groups[dateKey] = [];
            groups[dateKey].push(e);
        });

        const sortedDates = Object.keys(groups).sort();
        const todayStr = this.formatDateISO(new Date()).split('T')[0];
        let agendaHtml = '';

        sortedDates.forEach(dateStr => {
            const dateObj = new Date(dateStr + 'T00:00:00');
            const isToday = dateStr === todayStr;
            const dateLabel = isNaN(dateObj) ? dateStr : dateObj.toLocaleDateString(undefined, {
                weekday: 'long', month: 'short', day: 'numeric', year: 'numeric'
            });

            const cards = groups[dateStr]
                .sort((a, b) => new Date(a.startTime) - new Date(b.startTime))
                .map(e => this.renderAgendaCardHtml(e))
                .join('');

            agendaHtml += `
                <div class="hyrr-cal-agenda-group">
                    <div class="hyrr-cal-agenda-date-head">
                        <span>${this.escapeHtml(dateLabel)}</span>
                        ${isToday ? `<span class="hyrr-cal-agenda-today-badge">TODAY</span>` : ''}
                    </div>
                    ${cards}
                </div>
            `;
        });

        bodyEl.innerHTML = `
            <div class="hyrr-cal-agenda">
                ${agendaHtml}
            </div>
        `;

        this.bindEventClicks(bodyEl);
    }

    renderAgendaCardHtml(e) {
        const timeStr = this.formatShortTime(e.startTime);
        const statusClass = (e.status || 'SCHEDULED').toLowerCase();
        const typeBadge = e.eventType || 'EVENT';
        const titleText = e.masked ? 'Busy (Private Event)' : (e.title || 'Untitled Event');

        const now = new Date();
        const isPast = e.endTime ? new Date(e.endTime) < now : false;

        return `
            <div class="hyrr-cal-agenda-card ${isPast ? 'past' : 'upcoming'}" data-event-id="${e.id}" role="button" tabindex="0">
                <div class="hyrr-cal-agenda-left">
                    <div class="hyrr-cal-agenda-time-box">
                        <span>${timeStr}</span>
                    </div>
                    <div class="hyrr-cal-agenda-info">
                        <div class="hyrr-cal-agenda-title">${this.escapeHtml(titleText)}</div>
                        <div class="hyrr-cal-agenda-meta">
                            <span>${this.escapeHtml(typeBadge)}</span>
                            ${e.location ? `<span>• ${this.escapeHtml(e.location)}</span>` : ''}
                            ${e.meetingLink ? `
                                <span>• 
                                    <a href="${this.escapeHtml(e.meetingLink)}" target="_blank" rel="noopener noreferrer" class="hyrr-cal-agenda-join-btn" onclick="event.stopPropagation();">
                                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
                                        Join
                                    </a>
                                </span>
                            ` : ''}
                        </div>
                    </div>
                </div>
                <div class="hyrr-cal-agenda-right">
                    <span class="hyrr-cal-status-badge ${statusClass}">${this.escapeHtml(e.status || 'SCHEDULED')}</span>
                </div>
            </div>
        `;
    }

    // =========================================================================
    // TIMELINE & TEAM WORKLOAD VIEW (MODULE 19)
    // =========================================================================
    async renderTimelineView(bodyEl) {
        const range = this.getRangeForCurrentView();
        const startDay = new Date(range.startDate);
        const days = [];
        for (let i = 0; i < 7; i++) {
            const d = new Date(startDay);
            d.setDate(startDay.getDate() + i);
            days.push(d);
        }

        const isCandidate = this.userRole === 'USER';

        bodyEl.innerHTML = `
            <div class="hyrr-cal-timeline-container" id="hyrr-cal-timeline-wrapper">
                <div class="hyrr-cal-timeline-topbar">
                    <div class="hyrr-cal-timeline-title-area">
                        <h3 class="hyrr-cal-timeline-title">
                            ${isCandidate ? 'Personal Interview Schedule & Milestones' : 'Interviewer Workload & Team Schedule Matrix'}
                        </h3>
                        <p class="hyrr-cal-timeline-subtitle">
                            ${isCandidate 
                                ? 'Track your upcoming interview rounds, preparation windows, and interviewer appointments.' 
                                : 'Monitor interview distribution, prevent scheduling fatigue, and identify overlapping commitments across team members.'}
                        </p>
                    </div>
                    <div class="hyrr-cal-timeline-actions">
                        <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-refresh-timeline" title="Reload timeline data">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 4v6h-6"/><path d="M1 20v-6h6"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/></svg>
                            Refresh
                        </button>
                    </div>
                </div>

                <div id="hyrr-timeline-content-mount">
                    <div class="hyrr-cal-state-box" aria-busy="true" style="padding: 30px;">
                        <div class="hyrr-cal-spinner"></div>
                        <div class="hyrr-cal-state-title">Loading timeline schedule...</div>
                    </div>
                </div>
            </div>
        `;

        bodyEl.querySelector('#btn-refresh-timeline')?.addEventListener('click', () => this.renderTimelineView(bodyEl));

        const contentMount = bodyEl.querySelector('#hyrr-timeline-content-mount');
        if (!contentMount) return;

        // If candidate or no companyId, render personal timeline from filtered events
        if (isCandidate || !this.companyId) {
            this.renderPersonalTimeline(contentMount, days);
            return;
        }

        try {
            const startDateStr = range.startDate.split('T')[0];
            const endDateStr = range.endDate.split('T')[0];
            const workload = await this.calendarClient.getTeamWorkload({
                companyId: this.companyId,
                startDate: startDateStr,
                endDate: endDateStr
            });

            this.renderTeamWorkloadGrid(contentMount, days, workload);
        } catch (err) {
            console.warn('Failed to load team workload; falling back to personal timeline view:', err);
            this.renderPersonalTimeline(contentMount, days);
        }
    }

    renderPersonalTimeline(mount, days) {
        const events = this.getFilteredEvents();
        const eventsByDate = {};
        days.forEach(d => {
            const k = this.formatDateISO(d).split('T')[0];
            eventsByDate[k] = [];
        });

        events.forEach(e => {
            if (!e.startTime) return;
            const k = e.startTime.split('T')[0];
            if (eventsByDate[k]) {
                eventsByDate[k].push(e);
            }
        });

        let columnsHtml = '';
        const todayStr = this.formatDateISO(new Date()).split('T')[0];

        days.forEach(d => {
            const dateStr = this.formatDateISO(d).split('T')[0];
            const isToday = dateStr === todayStr;
            const dayName = d.toLocaleDateString(undefined, { weekday: 'short' });
            const dayNum = d.getDate();
            const dayEvents = eventsByDate[dateStr] || [];

            const eventCardsHtml = dayEvents.length > 0 ? dayEvents.map(e => {
                const timeStr = this.formatShortTime(e.startTime);
                const typeClass = this.getTypeClass(e.eventType);
                const titleText = e.masked ? 'Busy' : (e.title || 'Event');
                return `
                    <div class="hyrr-timeline-event-card ${typeClass}" data-event-id="${e.id}" role="button" tabindex="0">
                        <div class="hyrr-timeline-event-time">${timeStr}</div>
                        <div class="hyrr-timeline-event-title">${this.escapeHtml(titleText)}</div>
                        ${e.interviewRound ? `<div class="hyrr-timeline-event-round">${this.escapeHtml(e.interviewRound)}</div>` : ''}
                    </div>
                `;
            }).join('') : `
                <div class="hyrr-timeline-empty-slot">No events</div>
            `;

            columnsHtml += `
                <div class="hyrr-timeline-day-col ${isToday ? 'today' : ''}">
                    <div class="hyrr-timeline-day-header">
                        <span class="hyrr-timeline-day-name">${dayName}</span>
                        <span class="hyrr-timeline-day-number">${dayNum}</span>
                    </div>
                    <div class="hyrr-timeline-day-body">
                        ${eventCardsHtml}
                    </div>
                </div>
            `;
        });

        mount.innerHTML = `
            <div class="hyrr-timeline-grid-personal">
                ${columnsHtml}
            </div>
        `;

        this.bindEventClicks(mount);
    }

    renderTeamWorkloadGrid(mount, days, workload) {
        if (!workload || !workload.interviewers || workload.interviewers.length === 0) {
            mount.innerHTML = `
                <div class="hyrr-cal-state-box" style="padding: 40px;">
                    <div class="hyrr-cal-state-title">No Interviewers Scheduled</div>
                    <div class="hyrr-cal-state-desc">There are no team members or scheduled interviews found for this period.</div>
                </div>
            `;
            return;
        }

        const todayStr = this.formatDateISO(new Date()).split('T')[0];

        // Summary Stats Bar
        const summaryHtml = `
            <div class="hyrr-workload-summary-bar">
                <div class="hyrr-workload-stat-chip">
                    <span class="hyrr-workload-stat-num">${workload.totalInterviewers || workload.interviewers.length}</span>
                    <span class="hyrr-workload-stat-label">Team Members</span>
                </div>
                <div class="hyrr-workload-stat-chip">
                    <span class="hyrr-workload-stat-num">${workload.totalInterviewsScheduled || 0}</span>
                    <span class="hyrr-workload-stat-label">Interviews Scheduled</span>
                </div>
                <div class="hyrr-workload-stat-chip">
                    <span class="hyrr-workload-stat-num">${Math.round((workload.totalInterviewMinutes || 0) / 60)}h ${(workload.totalInterviewMinutes || 0) % 60}m</span>
                    <span class="hyrr-workload-stat-label">Total Time Commitment</span>
                </div>
                ${workload.conflictCount > 0 ? `
                    <div class="hyrr-workload-stat-chip conflict">
                        <span class="hyrr-workload-stat-num">${workload.conflictCount}</span>
                        <span class="hyrr-workload-stat-label">Scheduling Conflicts</span>
                    </div>
                ` : ''}
            </div>
        `;

        // Day Headers
        let dayHeadersHtml = `
            <div class="hyrr-timeline-member-col-header">Interviewer / Member</div>
        `;
        days.forEach(d => {
            const dateStr = this.formatDateISO(d).split('T')[0];
            const isToday = dateStr === todayStr;
            const dayName = d.toLocaleDateString(undefined, { weekday: 'short' });
            const dayNum = d.getDate();
            dayHeadersHtml += `
                <div class="hyrr-timeline-col-header ${isToday ? 'today' : ''}">
                    <span class="hyrr-timeline-col-day">${dayName}</span>
                    <span class="hyrr-timeline-col-date">${dayNum}</span>
                </div>
            `;
        });

        // Rows for each interviewer
        let rowsHtml = '';
        workload.interviewers.forEach(member => {
            const initials = member.name ? member.name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() : 'IN';
            const hours = Math.floor((member.totalMinutes || 0) / 60);
            const mins = (member.totalMinutes || 0) % 60;
            const workloadTimeStr = hours > 0 ? `${hours}h ${mins}m` : `${mins}m`;

            // Group member's events by date
            const memberEventsByDate = {};
            days.forEach(d => {
                const k = this.formatDateISO(d).split('T')[0];
                memberEventsByDate[k] = [];
            });

            (member.events || []).forEach(ev => {
                if (!ev.startTime) return;
                const k = ev.startTime.split('T')[0];
                if (memberEventsByDate[k]) {
                    memberEventsByDate[k].push(ev);
                }
            });

            let cellsHtml = '';
            days.forEach(d => {
                const dateStr = this.formatDateISO(d).split('T')[0];
                const isToday = dateStr === todayStr;
                const evs = memberEventsByDate[dateStr] || [];

                let cardsHtml = '';
                if (evs.length > 0) {
                    cardsHtml = evs.map(e => {
                        const timeStr = this.formatShortTime(e.startTime);
                        const isConflict = e.hasConflict;
                        return `
                            <div class="hyrr-timeline-lane-card ${isConflict ? 'has-conflict' : ''}" data-event-id="${e.id}" role="button" tabindex="0" title="${this.escapeHtml(e.title || 'Interview')} (${timeStr})">
                                <div class="hyrr-timeline-lane-time">
                                    ${timeStr}
                                    ${isConflict ? '<span class="hyrr-conflict-tag" title="Overlapping interview detected">⚠️ Conflict</span>' : ''}
                                </div>
                                <div class="hyrr-timeline-lane-title">${this.escapeHtml(e.title || 'Interview')}</div>
                                ${e.candidateName ? `<div class="hyrr-timeline-lane-cand">${this.escapeHtml(e.candidateName)}</div>` : ''}
                            </div>
                        `;
                    }).join('');
                } else {
                    cardsHtml = `<div class="hyrr-timeline-cell-empty"></div>`;
                }

                cellsHtml += `
                    <div class="hyrr-timeline-lane-cell ${isToday ? 'today' : ''}">
                        ${cardsHtml}
                    </div>
                `;
            });

            rowsHtml += `
                <div class="hyrr-timeline-row">
                    <div class="hyrr-timeline-member-cell">
                        <div class="hyrr-timeline-avatar">${initials}</div>
                        <div class="hyrr-timeline-member-info">
                            <div class="hyrr-timeline-member-name" title="${this.escapeHtml(member.name || '')}">${this.escapeHtml(member.name || 'Interviewer')}</div>
                            <div class="hyrr-timeline-member-email" title="${this.escapeHtml(member.email || '')}">${this.escapeHtml(member.email || '')}</div>
                            <div class="hyrr-timeline-member-badge">
                                ${member.interviewCount || 0} interviews • ${workloadTimeStr}
                            </div>
                        </div>
                    </div>
                    ${cellsHtml}
                </div>
            `;
        });

        mount.innerHTML = `
            ${summaryHtml}
            <div class="hyrr-timeline-table-wrapper">
                <div class="hyrr-timeline-table">
                    <div class="hyrr-timeline-header-row">
                        ${dayHeadersHtml}
                    </div>
                    <div class="hyrr-timeline-body-rows">
                        ${rowsHtml}
                    </div>
                </div>
            </div>
        `;

        this.bindEventClicks(mount);
    }

    // =========================================================================
    // USER CALENDAR PREFERENCES MODAL (MODULE 19)
    // =========================================================================
    openPreferencesModal() {
        const mount = document.getElementById('hyrr-cal-pref-mount') || document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        const p = this.preferences || {};
        const defaultView = (p.defaultView || 'MONTH').toUpperCase();
        const weekStartDay = (p.weekStartDay || 'MONDAY').toUpperCase();
        const tz = p.timezone || Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
        const workStart = p.workingHoursStart ? p.workingHoursStart.substring(0, 5) : '09:00';
        const workEnd = p.workingHoursEnd ? p.workingHoursEnd.substring(0, 5) : '18:00';
        const showWeekends = p.showWeekends !== false;
        const compactDensity = p.compactDensity === true;
        const highlightConflicts = p.highlightConflicts !== false;
        const showDeclinedEvents = p.showDeclinedEvents === true;

        const timezones = [
            'UTC',
            'America/New_York',
            'America/Chicago',
            'America/Denver',
            'America/Los_Angeles',
            'Europe/London',
            'Europe/Paris',
            'Europe/Berlin',
            'Asia/Kolkata',
            'Asia/Singapore',
            'Asia/Tokyo',
            'Australia/Sydney'
        ];
        if (!timezones.includes(tz)) {
            timezones.push(tz);
        }

        const tzOptions = timezones.map(t => `
            <option value="${this.escapeHtml(t)}" ${t === tz ? 'selected' : ''}>${this.escapeHtml(t)}</option>
        `).join('');

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-pref-backdrop" role="dialog" aria-modal="true" aria-labelledby="pref-modal-title">
                <div class="hyrr-modal-card hyrr-pref-modal-card">
                    <div class="hyrr-modal-header">
                        <div>
                            <h2 class="hyrr-modal-title" id="pref-modal-title">Calendar & View Preferences</h2>
                            <p class="hyrr-pref-modal-subtitle">Customize default display modes, timezones, and schedule density.</p>
                        </div>
                        <button type="button" class="hyrr-modal-close" id="btn-pref-close" aria-label="Close dialog">×</button>
                    </div>

                    <form id="hyrr-cal-pref-form" class="hyrr-pref-form">
                        <div id="hyrr-pref-feedback" class="hyrr-pref-feedback" style="display:none;"></div>

                        <div class="hyrr-pref-grid">
                            <div class="hyrr-pref-field">
                                <label for="pref-default-view">Default Calendar View</label>
                                <select id="pref-default-view" class="hyrr-cal-input">
                                    <option value="MONTH" ${defaultView === 'MONTH' ? 'selected' : ''}>Month View</option>
                                    <option value="WEEK" ${defaultView === 'WEEK' ? 'selected' : ''}>Week View (Time Grid)</option>
                                    <option value="DAY" ${defaultView === 'DAY' ? 'selected' : ''}>Day Schedule</option>
                                    <option value="AGENDA" ${defaultView === 'AGENDA' ? 'selected' : ''}>Agenda List</option>
                                    <option value="TIMELINE" ${defaultView === 'TIMELINE' ? 'selected' : ''}>Team Workload / Timeline</option>
                                </select>
                            </div>

                            <div class="hyrr-pref-field">
                                <label for="pref-week-start">Week Starts On</label>
                                <select id="pref-week-start" class="hyrr-cal-input">
                                    <option value="MONDAY" ${weekStartDay === 'MONDAY' ? 'selected' : ''}>Monday</option>
                                    <option value="SUNDAY" ${weekStartDay === 'SUNDAY' ? 'selected' : ''}>Sunday</option>
                                </select>
                            </div>

                            <div class="hyrr-pref-field" style="grid-column: 1 / -1;">
                                <label for="pref-timezone">Display Time Zone</label>
                                <select id="pref-timezone" class="hyrr-cal-input">
                                    ${tzOptions}
                                </select>
                            </div>

                            <div class="hyrr-pref-field">
                                <label for="pref-work-start">Working Hours Start</label>
                                <input type="time" id="pref-work-start" class="hyrr-cal-input" value="${workStart}">
                            </div>

                            <div class="hyrr-pref-field">
                                <label for="pref-work-end">Working Hours End</label>
                                <input type="time" id="pref-work-end" class="hyrr-cal-input" value="${workEnd}">
                            </div>
                        </div>

                        <div class="hyrr-pref-switches">
                            <label class="hyrr-pref-checkbox-row">
                                <input type="checkbox" id="pref-compact-density" ${compactDensity ? 'checked' : ''}>
                                <span><strong>Compact Event Density:</strong> Reduce row height and spacing for high-volume calendars</span>
                            </label>

                            <label class="hyrr-pref-checkbox-row">
                                <input type="checkbox" id="pref-show-weekends" ${showWeekends ? 'checked' : ''}>
                                <span><strong>Show Weekends:</strong> Include Saturday and Sunday in week and month grids</span>
                            </label>

                            <label class="hyrr-pref-checkbox-row">
                                <input type="checkbox" id="pref-highlight-conflicts" ${highlightConflicts ? 'checked' : ''}>
                                <span><strong>Highlight Schedule Conflicts:</strong> Show visual warning banners on overlapping interviews</span>
                            </label>

                            <label class="hyrr-pref-checkbox-row">
                                <input type="checkbox" id="pref-show-declined" ${showDeclinedEvents ? 'checked' : ''}>
                                <span><strong>Show Declined Events:</strong> Display cancelled or rejected candidate invites with strike-through</span>
                            </label>
                        </div>

                        <div class="hyrr-modal-footer">
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-pref-reset">Reset to Defaults</button>
                            <div style="display:flex; gap:8px;">
                                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-pref-cancel">Cancel</button>
                                <button type="submit" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-pref-save">Save Preferences</button>
                            </div>
                        </div>
                    </form>
                </div>
            </div>
        `;

        mount.querySelector('#btn-pref-close')?.addEventListener('click', () => this.closePreferencesModal());
        mount.querySelector('#btn-pref-cancel')?.addEventListener('click', () => this.closePreferencesModal());
        mount.querySelector('#hyrr-pref-backdrop')?.addEventListener('click', (e) => {
            if (e.target.id === 'hyrr-pref-backdrop') this.closePreferencesModal();
        });

        // Reset
        mount.querySelector('#btn-pref-reset')?.addEventListener('click', async () => {
            const feedbackEl = mount.querySelector('#hyrr-pref-feedback');
            try {
                const res = await this.calendarClient.resetCalendarPreferences();
                this.preferences = res.preferences || {};
                this.compactDensity = false;
                this.weekStartDay = 'MONDAY';
                this.applyPreferences();
                this.closePreferencesModal();
                await this.loadEvents();
            } catch (err) {
                if (feedbackEl) {
                    feedbackEl.style.display = 'block';
                    feedbackEl.className = 'hyrr-pref-feedback error';
                    feedbackEl.textContent = 'Failed to reset preferences: ' + (err.message || 'Server error');
                }
            }
        });

        // Save
        const form = mount.querySelector('#hyrr-cal-pref-form');
        form?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const feedbackEl = mount.querySelector('#hyrr-pref-feedback');
            const submitBtn = mount.querySelector('#btn-pref-save');

            const startVal = form.querySelector('#pref-work-start').value;
            const endVal = form.querySelector('#pref-work-end').value;

            if (startVal && endVal && startVal >= endVal) {
                if (feedbackEl) {
                    feedbackEl.style.display = 'block';
                    feedbackEl.className = 'hyrr-pref-feedback error';
                    feedbackEl.textContent = 'Working hours start time must be earlier than end time.';
                }
                return;
            }

            const payload = {
                defaultView: form.querySelector('#pref-default-view').value,
                weekStartDay: form.querySelector('#pref-week-start').value,
                timezone: form.querySelector('#pref-timezone').value,
                workingHoursStart: startVal ? `${startVal}:00` : '09:00:00',
                workingHoursEnd: endVal ? `${endVal}:00` : '18:00:00',
                compactDensity: form.querySelector('#pref-compact-density').checked,
                showWeekends: form.querySelector('#pref-show-weekends').checked,
                highlightConflicts: form.querySelector('#pref-highlight-conflicts').checked,
                showDeclinedEvents: form.querySelector('#pref-show-declined').checked
            };

            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';
            }

            try {
                const res = await this.calendarClient.updateCalendarPreferences(payload);
                this.preferences = res.preferences || payload;
                this.compactDensity = this.preferences.compactDensity === true;
                this.weekStartDay = this.preferences.weekStartDay || 'MONDAY';
                this.applyPreferences();
                this.closePreferencesModal();
                await this.loadEvents();
            } catch (err) {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Save Preferences';
                }
                if (feedbackEl) {
                    feedbackEl.style.display = 'block';
                    feedbackEl.className = 'hyrr-pref-feedback error';
                    feedbackEl.textContent = 'Failed to save preferences: ' + (err.message || 'Server error');
                }
            }
        });
    }

    closePreferencesModal() {
        const mount = document.getElementById('hyrr-cal-pref-mount') || document.getElementById('hyrr-cal-modal-mount');
        if (mount) mount.innerHTML = '';
    }

    // =========================================================================
    // TIME & OVERLAP ALGORITHMS
    // =========================================================================
    calculateEventColumns(events) {
        if (!events || events.length === 0) return [];

        const pixelsPerHour = 52;
        const minutesPerPixel = 60 / pixelsPerHour;

        const parsed = events.map(e => {
            const startD = new Date(e.startTime);
            const endD = e.endTime ? new Date(e.endTime) : new Date(startD.getTime() + 3600000);

            const startMinutes = startD.getHours() * 60 + startD.getMinutes();
            let endMinutes = endD.getHours() * 60 + endD.getMinutes();
            if (endMinutes <= startMinutes) endMinutes = startMinutes + 60;

            const top = (startMinutes / 60) * pixelsPerHour;
            const height = ((endMinutes - startMinutes) / 60) * pixelsPerHour;

            return {
                event: e,
                startMinutes,
                endMinutes,
                top,
                height,
                colIndex: 0,
                totalCols: 1
            };
        });

        // Sort by start time, then duration
        parsed.sort((a, b) => a.startMinutes - b.startMinutes || (b.endMinutes - b.startMinutes) - (a.endMinutes - a.startMinutes));

        // Group into overlapping clusters
        const clusters = [];
        let currentCluster = [];
        let clusterEnd = -1;

        parsed.forEach(item => {
            if (currentCluster.length === 0) {
                currentCluster.push(item);
                clusterEnd = item.endMinutes;
            } else if (item.startMinutes < clusterEnd) {
                currentCluster.push(item);
                clusterEnd = Math.max(clusterEnd, item.endMinutes);
            } else {
                clusters.push(currentCluster);
                currentCluster = [item];
                clusterEnd = item.endMinutes;
            }
        });
        if (currentCluster.length > 0) {
            clusters.push(currentCluster);
        }

        // For each cluster, assign columns without collisions
        clusters.forEach(cluster => {
            const columns = []; // array of column endMinutes

            cluster.forEach(item => {
                let placed = false;
                for (let c = 0; c < columns.length; c++) {
                    if (columns[c] <= item.startMinutes) {
                        item.colIndex = c;
                        columns[c] = item.endMinutes;
                        placed = true;
                        break;
                    }
                }
                if (!placed) {
                    item.colIndex = columns.length;
                    columns.push(item.endMinutes);
                }
            });

            const total = columns.length;
            cluster.forEach(item => {
                item.totalCols = total;
            });
        });

        return parsed;
    }

    scrollToBusinessHour(containerId) {
        requestAnimationFrame(() => {
            const el = document.getElementById(containerId);
            if (el) {
                const hour = 8;
                el.scrollTop = hour * 52;
            }
        });
    }

    setupCurrentTimeIndicator(lineId, badgeId) {
        this.clearCurrentTimeInterval();

        const updateLine = () => {
            const line = document.getElementById(lineId);
            const badge = document.getElementById(badgeId);
            if (!line) return;

            const now = new Date();
            const minutes = now.getHours() * 60 + now.getMinutes();
            const topPx = (minutes / 60) * 52;

            line.style.top = `${topPx}px`;
            if (badge) {
                badge.textContent = now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
            }
        };

        updateLine();
        this.currentTimeInterval = setInterval(updateLine, 60000);
    }

    clearCurrentTimeInterval() {
        if (this.currentTimeInterval) {
            clearInterval(this.currentTimeInterval);
            this.currentTimeInterval = null;
        }
    }

    formatHourLabel(hour) {
        if (hour === 0) return '12 AM';
        if (hour === 12) return '12 PM';
        return hour < 12 ? `${hour} AM` : `${hour - 12} PM`;
    }

    bindEventClicks(container) {
        container.querySelectorAll('[data-event-id]').forEach(el => {
            const openHandler = (ev) => {
                ev.stopPropagation();
                const eventId = el.getAttribute('data-event-id');
                const found = (this.events || []).find(x => String(x.id) === String(eventId));
                if (found) this.openEventDetails(found);
            };
            el.addEventListener('click', openHandler);
            el.addEventListener('keydown', (e) => {
                if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    openHandler(e);
                }
            });
        });
    }

    // =========================================================================
    // MODALS: EVENT DETAILS, CREATE EVENT, SHARING PERMISSIONS
    // =========================================================================
    openEventDetails(e) {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        const isMasked = e.masked;
        const isAllDay = e.isAllDay || e.allDay;
        const timeStr = isAllDay
            ? `${this.formatDate(e.startTime)} (All day)`
            : `${this.formatDateTime(e.startTime)} – ${this.formatDateTime(e.endTime)}`;
        const statusClass = (e.status || 'SCHEDULED').toLowerCase();
        const isRecurring = e.isRecurring || e.parentEventId || (e.recurrencePattern && e.recurrencePattern !== 'NONE');

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="modal-event-title">
                <div class="hyrr-modal-card">
                    <div class="hyrr-modal-header">
                        <h2 class="hyrr-modal-title" id="modal-event-title">${this.escapeHtml(isMasked ? 'Busy' : (e.title || 'Event Details'))}</h2>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close" aria-label="Close dialog">×</button>
                    </div>
                    <div class="hyrr-modal-body">
                        ${isMasked ? `
                            <p style="color:#64748B;">This event is marked as Free/Busy only. Detailed descriptions and attendee lists are hidden according to organization privacy policy.</p>
                        ` : `
                            <div class="hyrr-detail-row">
                                <svg class="hyrr-detail-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                                <div class="hyrr-detail-content">
                                    <span class="hyrr-detail-label">Schedule & Time</span>
                                    <span class="hyrr-detail-value">${timeStr}</span>
                                </div>
                            </div>

                            <div class="hyrr-detail-row">
                                <svg class="hyrr-detail-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                                <div class="hyrr-detail-content">
                                    <span class="hyrr-detail-label">Type & Status</span>
                                    <span class="hyrr-detail-value">
                                        <strong>${this.escapeHtml(e.eventType || 'EVENT')}</strong> • 
                                        <span class="hyrr-cal-status-badge ${statusClass}">${this.escapeHtml(e.status || 'SCHEDULED')}</span>
                                    </span>
                                </div>
                            </div>

                            ${(e.candidateName || e.jobTitle || e.applicationId) ? `
                                <div class="hyrr-detail-row" style="background:#F0FDF4; border:1px solid #BBF7D0; border-radius:6px; padding:10px 12px; margin-bottom:8px;">
                                    <svg class="hyrr-detail-icon" style="color:#16A34A;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="23" y1="11" x2="17" y2="11"/></svg>
                                    <div class="hyrr-detail-content">
                                        <span class="hyrr-detail-label" style="color:#15803D; font-weight:700;">Recruitment & Application Info</span>
                                        <span class="hyrr-detail-value" style="color:#166534; font-size:0.875rem; line-height:1.4;">
                                            ${e.candidateName ? `<div><strong>Candidate:</strong> ${this.escapeHtml(e.candidateName)} ${e.candidateEmail ? `(${this.escapeHtml(e.candidateEmail)})` : ''}</div>` : ''}
                                            ${e.jobTitle ? `<div><strong>Position:</strong> ${this.escapeHtml(e.jobTitle)} ${e.companyName ? `at ${this.escapeHtml(e.companyName)}` : ''}</div>` : ''}
                                            ${e.interviewRound ? `<div><strong>Round:</strong> ${this.escapeHtml(e.interviewRound)}</div>` : ''}
                                            ${e.applicationId ? `<div style="margin-top:6px;"><a href="/app/recruiter/pipeline" style="color:#15803D; font-weight:600; text-decoration:underline; display:inline-flex; align-items:center; gap:4px;">View Application & Pipeline &rarr;</a></div>` : ''}
                                        </span>
                                    </div>
                                </div>
                            ` : ''}

                            ${isRecurring ? `
                                <div class="hyrr-detail-row">
                                    <svg class="hyrr-detail-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="17 1 21 5 17 9"/><path d="M3 11V9a4 4 0 0 1 4-4h14"/><polyline points="7 23 3 19 7 15"/><path d="M21 13v2a4 4 0 0 1-4 4H3"/></svg>
                                    <div class="hyrr-detail-content">
                                        <span class="hyrr-detail-label">Recurrence</span>
                                        <span class="hyrr-detail-value">
                                            Repeats ${this.escapeHtml((e.recurrencePattern || 'RECURRING').toLowerCase())} 
                                            ${e.recurrenceInterval && e.recurrenceInterval > 1 ? `(every ${e.recurrenceInterval})` : ''}
                                            ${e.parentEventId ? '<span style="font-size:0.75rem; color:#64748B; margin-left:6px;">(Occurrence)</span>' : '<span style="font-size:0.75rem; color:#2563EB; margin-left:6px;">(Series Master)</span>'}
                                        </span>
                                    </div>
                                </div>
                            ` : ''}

                            ${e.cancellationReason ? `
                                <div class="hyrr-detail-row">
                                    <svg class="hyrr-detail-icon" style="color:#DC2626;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                                    <div class="hyrr-detail-content">
                                        <span class="hyrr-detail-label" style="color:#DC2626;">Cancellation Reason</span>
                                        <span class="hyrr-detail-value" style="color:#B91C1C;">${this.escapeHtml(e.cancellationReason)}</span>
                                    </div>
                                </div>
                            ` : ''}

                            <!-- Module 13: Video Meetings, Locations & Meeting Links -->
                            ${(e.meetingMode || e.meetingLink || e.location || e.dialInNumber) ? `
                                <div class="hyrr-meeting-card ${(e.meetingStatus || 'CONFIRMED').toLowerCase()}">
                                    <div class="hyrr-meeting-header">
                                        <div class="hyrr-meeting-provider-label">
                                            <svg style="width:18px; height:18px;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
                                            <span>${this.escapeHtml(e.meetingProvider || 'MEETING')}</span>
                                        </div>
                                        <div style="display:flex; align-items:center; gap:6px;">
                                            <span class="hyrr-meeting-badge ${(e.meetingMode || 'VIDEO').toLowerCase()}">${this.escapeHtml(e.meetingMode || 'VIDEO')}</span>
                                            ${e.meetingStatus ? `<span class="hyrr-cal-status-badge ${e.meetingStatus.toLowerCase()}">${this.escapeHtml(e.meetingStatus)}</span>` : ''}
                                        </div>
                                    </div>

                                    ${(e.meetingMode === 'VIDEO' || (!e.meetingMode && e.meetingLink)) && e.meetingLink ? `
                                        <div style="margin-top: 4px;">
                                            <a href="${this.escapeHtml(e.meetingLink)}" target="_blank" rel="noopener noreferrer" class="hyrr-meeting-join-btn">
                                                <svg style="width:16px; height:16px;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
                                                Join Video Meeting
                                            </a>
                                        </div>
                                    ` : ''}

                                    <div class="hyrr-meeting-details-grid">
                                        ${e.location ? `
                                            <div class="hyrr-meeting-detail-item">
                                                <strong>Location</strong>
                                                <span>${this.escapeHtml(e.location)}</span>
                                            </div>
                                        ` : ''}
                                        ${e.conferenceId ? `
                                            <div class="hyrr-meeting-detail-item">
                                                <strong>Conference ID</strong>
                                                <span>${this.escapeHtml(e.conferenceId)}</span>
                                            </div>
                                        ` : ''}
                                        ${e.dialInNumber ? `
                                            <div class="hyrr-meeting-detail-item">
                                                <strong>Dial-in Phone</strong>
                                                <span>${this.escapeHtml(e.dialInNumber)} ${e.dialInPin ? `(PIN: ${this.escapeHtml(e.dialInPin)})` : ''}</span>
                                            </div>
                                        ` : ''}
                                        ${e.meetingInstructions ? `
                                            <div class="hyrr-meeting-detail-item" style="grid-column: 1 / -1;">
                                                <strong>Access Instructions</strong>
                                                <span>${this.escapeHtml(e.meetingInstructions)}</span>
                                            </div>
                                        ` : ''}
                                    </div>

                                    ${e.providerError ? `
                                        <div class="hyrr-meeting-error-banner">
                                            <strong>Provider Notice:</strong> ${this.escapeHtml(e.providerError)}
                                        </div>
                                    ` : ''}
                                </div>
                            ` : ''}

                            ${e.description ? `
                                <div class="hyrr-detail-row">
                                    <svg class="hyrr-detail-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                                    <div class="hyrr-detail-content">
                                        <span class="hyrr-detail-label">Description / Agenda</span>
                                        <span class="hyrr-detail-value" style="white-space: pre-wrap;">${this.escapeHtml(e.description)}</span>
                                    </div>
                                </div>
                            ` : ''}

                            ${(e.rescheduledCount && e.rescheduledCount > 0) ? `
                                <div class="hyrr-detail-row" style="background:#F0F9FF; border:1px solid #BAE6FD; border-radius:6px; padding:8px 12px; margin-bottom:8px;">
                                    <svg class="hyrr-detail-icon" style="color:#0284C7;" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M1 4v6h6"/><path d="M3.51 15a9 9 0 1 0 2.13-9.36L1 10"/></svg>
                                    <div class="hyrr-detail-content" style="display:flex; justify-content:space-between; align-items:center; width:100%;">
                                        <div>
                                            <span class="hyrr-detail-label" style="color:#0369A1; font-weight:700;">Schedule Revision</span>
                                            <span class="hyrr-detail-value" style="color:#0C4A6E; font-size:0.85rem;">Rescheduled ${e.rescheduledCount} time${e.rescheduledCount > 1 ? 's' : ''}</span>
                                        </div>
                                        <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-view-reschedule-hist" style="padding:3px 8px; font-size:0.75rem; color:#0284C7; border-color:#BAE6FD; background:#FFFFFF;">View Log</button>
                                    </div>
                                </div>
                            ` : ''}

                            <!-- Participants & Attendance Roster Section -->
                            <div class="hyrr-detail-row" style="flex-direction:column; align-items:flex-start; margin-top:8px;">
                                <div style="display:flex; justify-content:space-between; align-items:center; width:100%; margin-bottom:8px;">
                                    <span class="hyrr-detail-label" style="font-weight:700; color:#1E293B;">Participants & Attendance (${(e.participants || []).length})</span>
                                </div>
                                <div id="hyrr-event-participants-list" style="width:100%; display:flex; flex-direction:column; gap:6px;">
                                    ${(e.participants && e.participants.length > 0) ? e.participants.map(p => {
                                        let statusBadgeColor = '#64748B';
                                        let statusBg = '#F1F5F9';
                                        if (p.status === 'ACCEPTED') { statusBadgeColor = '#16A34A'; statusBg = '#DCFCE7'; }
                                        else if (p.status === 'DECLINED') { statusBadgeColor = '#DC2626'; statusBg = '#FEE2E2'; }
                                        else if (p.status === 'TENTATIVE') { statusBadgeColor = '#D97706'; statusBg = '#FEF3C7'; }

                                        let attStatus = p.attendanceStatus || 'PENDING';
                                        let attClass = attStatus.toLowerCase();
                                        const canRemove = this.canManageEvent(e) && p.role !== 'ORGANIZER';
                                        const canAttendance = this.canManageEvent(e) && e.status !== 'CANCELLED';

                                        return `
                                            <div style="display:flex; flex-direction:column; gap:4px; padding:8px 10px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:6px; font-size:0.85rem;">
                                                <div style="display:flex; align-items:center; justify-content:space-between;">
                                                    <div>
                                                        <span style="font-weight:600; color:#0F172A;">${this.escapeHtml(p.name || p.email)}</span>
                                                        <span style="color:#64748B; font-size:0.75rem; margin-left:6px;">(${this.escapeHtml(p.role || 'ATTENDEE')})</span>
                                                        <div style="color:#64748B; font-size:0.75rem;">${this.escapeHtml(p.email)}</div>
                                                    </div>
                                                    <div style="display:flex; align-items:center; gap:8px;">
                                                        <span style="display:inline-block; padding:2px 8px; border-radius:12px; font-size:0.72rem; font-weight:600; color:${statusBadgeColor}; background:${statusBg};" title="RSVP Status">
                                                            RSVP: ${this.escapeHtml(p.status || 'NEEDS_ACTION')}
                                                        </span>
                                                        ${canRemove ? `
                                                            <button type="button" class="btn-remove-part" data-part-id="${p.id}" title="Remove participant" style="background:none; border:none; color:#EF4444; font-size:1.1rem; cursor:pointer; padding:0 4px;">&times;</button>
                                                        ` : ''}
                                                    </div>
                                                </div>
                                                <div style="display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:4px; margin-top:2px; padding-top:4px; border-top:1px dashed #E2E8F0;">
                                                    <div style="display:flex; align-items:center; gap:6px;">
                                                        <span style="font-size:0.72rem; color:#64748B; font-weight:600;">Attendance:</span>
                                                        <span class="hyrr-att-badge ${attClass}">${attStatus}</span>
                                                    </div>
                                                    ${canAttendance ? `
                                                        <div class="hyrr-attendance-actions">
                                                            <button type="button" class="hyrr-att-btn present btn-mark-att" data-part-id="${p.id}" data-current="${attStatus}" data-status="PRESENT" title="Mark Present">✓ Present</button>
                                                            <button type="button" class="hyrr-att-btn absent btn-mark-att" data-part-id="${p.id}" data-current="${attStatus}" data-status="ABSENT" title="Mark Absent">✗ Absent</button>
                                                            <button type="button" class="hyrr-att-btn late btn-mark-att" data-part-id="${p.id}" data-current="${attStatus}" data-status="LATE" title="Mark Late">Late</button>
                                                            <button type="button" class="hyrr-att-btn excused btn-mark-att" data-part-id="${p.id}" data-current="${attStatus}" data-status="EXCUSED" title="Mark Excused">Excused</button>
                                                            <button type="button" class="hyrr-att-btn no-show btn-mark-att" data-part-id="${p.id}" data-current="${attStatus}" data-status="NO_SHOW" title="Mark No-Show">No-Show</button>
                                                        </div>
                                                    ` : ''}
                                                </div>
                                            </div>
                                        `;
                                    }).join('') : '<div style="color:#94A3B8; font-size:0.85rem;">No participants invited yet.</div>'}
                                </div>

                                ${(this.canManageEvent(e) && e.status !== 'CANCELLED') ? `
                                    <form id="hyrr-form-add-part" style="width:100%; display:flex; gap:6px; margin-top:10px;">
                                        <input type="email" id="new-part-email" class="hyrr-form-input" placeholder="Participant email" required style="flex:2; font-size:0.85rem; padding:6px 10px;">
                                        <input type="text" id="new-part-name" class="hyrr-form-input" placeholder="Name (optional)" style="flex:2; font-size:0.85rem; padding:6px 10px;">
                                        <select id="new-part-role" class="hyrr-form-select" style="flex:1.5; font-size:0.85rem; padding:6px 8px;">
                                            <option value="ATTENDEE">ATTENDEE</option>
                                            <option value="INTERVIEWER">INTERVIEWER</option>
                                            <option value="OPTIONAL">OPTIONAL</option>
                                        </select>
                                        <button type="submit" class="hyrr-cal-btn hyrr-cal-btn-outline" style="font-size:0.85rem; padding:6px 12px; white-space:nowrap;">Invite</button>
                                    </form>
                                ` : ''}
                            </div>
                        `}
                    </div>
                    <div class="hyrr-modal-footer">
                        <div style="display:flex; gap:8px; margin-right:auto;">
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-rsvp-accept" title="Accept invitation" style="color:#16A34A; border-color:#BBF7D0;">Accept</button>
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-rsvp-tentative" title="Tentative invitation" style="color:#D97706; border-color:#FDE68A;">Tentative</button>
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-rsvp-decline" title="Decline invitation" style="color:#DC2626; border-color:#FECACA;">Decline</button>
                        </div>
                        ${this.canManageEvent(e) ? `
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-edit-event" style="color:#2563EB; border-color:#BFDBFE;">Edit</button>
                            ${(e.status !== 'CANCELLED' && e.status !== 'COMPLETED') ? `
                                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-reschedule-event" style="color:#0284C7; border-color:#BAE6FD;">Reschedule</button>
                            ` : ''}
                            ${e.status !== 'CANCELLED' ? `
                                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-secondary" id="btn-cancel-event" style="color:#D97706; border-color:#FDE68A;">Cancel</button>
                            ` : ''}
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-secondary" id="btn-delete-event" style="color:#DC2626; border-color:#FECACA;">Delete</button>
                        ` : ''}
                        <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-modal-dismiss">Done</button>
                    </div>
                </div>
            </div>
        `;

        this.trapModalFocus(mount);

        mount.querySelector('#btn-modal-close')?.addEventListener('click', () => this.closeModal());
        mount.querySelector('#btn-modal-dismiss')?.addEventListener('click', () => this.closeModal());
        mount.querySelector('#hyrr-modal-backdrop')?.addEventListener('click', (ev) => {
            if (ev.target.id === 'hyrr-modal-backdrop') this.closeModal();
        });

        mount.querySelector('#btn-view-reschedule-hist')?.addEventListener('click', () => {
            this.openRescheduleHistoryModal(e);
        });

        mount.querySelector('#btn-rsvp-accept')?.addEventListener('click', async () => {
            await this.handleRsvp(e.id, 'ACCEPTED');
        });
        mount.querySelector('#btn-rsvp-tentative')?.addEventListener('click', async () => {
            await this.handleRsvp(e.id, 'TENTATIVE');
        });
        mount.querySelector('#btn-rsvp-decline')?.addEventListener('click', async () => {
            await this.handleRsvp(e.id, 'DECLINED');
        });

        mount.querySelector('#hyrr-form-add-part')?.addEventListener('submit', async (ev) => {
            ev.preventDefault();
            const email = mount.querySelector('#new-part-email')?.value?.trim();
            const name = mount.querySelector('#new-part-name')?.value?.trim();
            const role = mount.querySelector('#new-part-role')?.value || 'ATTENDEE';
            try {
                await calendarClient.addParticipant(e.id, { email, name, role });
                const updatedEvent = await calendarClient.getEvent(e.id);
                this.openEventDetails(updatedEvent);
                await this.loadEvents();
            } catch (err) {
                alert('Failed to add participant: ' + (err.message || 'Server error'));
            }
        });

        mount.querySelectorAll('.btn-remove-part').forEach(btn => {
            btn.addEventListener('click', async (ev) => {
                ev.stopPropagation();
                const partId = btn.getAttribute('data-part-id');
                if (!confirm('Remove this participant from the event?')) return;
                try {
                    await calendarClient.removeParticipant(e.id, partId);
                    const updatedEvent = await calendarClient.getEvent(e.id);
                    this.openEventDetails(updatedEvent);
                    await this.loadEvents();
                } catch (err) {
                    alert('Failed to remove participant: ' + (err.message || 'Server error'));
                }
            });
        });

        mount.querySelectorAll('.btn-mark-att').forEach(btn => {
            btn.addEventListener('click', async (ev) => {
                ev.stopPropagation();
                const partId = btn.getAttribute('data-part-id');
                const newStatus = btn.getAttribute('data-status');
                const currStatus = btn.getAttribute('data-current');

                let correctionReason = null;
                if (currStatus && currStatus !== 'PENDING' && currStatus !== newStatus) {
                    correctionReason = prompt(`Attendance was previously marked as ${currStatus}. Please specify a correction reason:`, 'Administrative correction');
                    if (correctionReason === null) return;
                }

                try {
                    await calendarClient.recordAttendance(e.id, partId, {
                        status: newStatus,
                        correctionReason: correctionReason
                    });
                    const updatedEvent = await calendarClient.getEvent(e.id);
                    this.openEventDetails(updatedEvent);
                    await this.loadEvents();
                } catch (err) {
                    alert('Failed to record attendance: ' + (err.message || 'Server error'));
                }
            });
        });

        mount.querySelector('#btn-edit-event')?.addEventListener('click', () => {
            this.openEditEventModal(e);
        });
        mount.querySelector('#btn-reschedule-event')?.addEventListener('click', () => {
            this.openRescheduleModal(e);
        });
        mount.querySelector('#btn-cancel-event')?.addEventListener('click', () => {
            this.promptCancelEvent(e);
        });
        mount.querySelector('#btn-delete-event')?.addEventListener('click', () => {
            this.promptDeleteEvent(e);
        });
    }

    canManageEvent(e) {
        if (['SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN'].includes(this.role)) return true;
        if (e.createdByUserId && this.user.id && String(e.createdByUserId) === String(this.user.id)) return true;
        return false;
    }

    async handleRsvp(eventId, status) {
        try {
            await calendarClient.rsvpEvent(eventId, status);
            this.closeModal();
            await this.loadEvents();
        } catch (err) {
            alert('Unable to record RSVP response: ' + (err.message || 'Server error'));
        }
    }

    promptCancelEvent(e) {
        const isRecurring = e.isRecurring || e.parentEventId || (e.recurrencePattern && e.recurrencePattern !== 'NONE');
        const reason = prompt('Please enter a cancellation reason (will be notified to attendees):', 'Schedule conflict / Cancelled by organizer');
        if (reason === null) return; // user cancelled prompt

        let scope = 'THIS_EVENT';
        if (isRecurring) {
            const scopeChoice = prompt('This event is part of a recurring series.\nSelect cancellation scope:\n1 = This event only\n2 = This and following events\n3 = All events in series', '1');
            if (scopeChoice === null) return;
            if (scopeChoice === '3') {
                scope = 'ALL_EVENTS';
            } else if (scopeChoice === '2') {
                scope = 'THIS_AND_FOLLOWING';
            } else {
                scope = 'THIS_EVENT';
            }
        }

        calendarClient.cancelEvent(e.id, { reason, scope })
            .then(() => {
                this.closeModal();
                return this.loadEvents();
            })
            .catch(err => {
                alert('Failed to cancel event: ' + (err.message || 'Server error'));
            });
    }

    openRescheduleModal(e) {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        const currentStart = new Date(e.startTime);
        const currentEnd = new Date(e.endTime);
        const startIso = this.formatDateForInput(currentStart);
        const endIso = this.formatDateForInput(currentEnd);

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="modal-reschedule-title">
                <div class="hyrr-modal-card" style="max-width: 540px;">
                    <div class="hyrr-modal-header">
                        <h2 class="hyrr-modal-title" id="modal-reschedule-title">Reschedule Event</h2>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close" aria-label="Close dialog">×</button>
                    </div>
                    <form id="hyrr-form-reschedule-event">
                        <div class="hyrr-modal-body">
                            <div id="reschedule-conflict-banner" style="display:none;"></div>

                            <div style="padding:10px 14px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:6px; margin-bottom:14px; font-size:0.85rem;">
                                <div style="font-weight:700; color:#0F172A; margin-bottom:2px;">${this.escapeHtml(e.title)}</div>
                                <div style="color:#64748B;">Current Time: ${this.formatDateTime(e.startTime)} – ${this.formatDateTime(e.endTime)} (${e.timezone || 'UTC'})</div>
                            </div>

                            <div class="hyrr-form-row">
                                <div class="hyrr-form-group">
                                    <label for="reschedule-start" class="hyrr-form-label">New Start Time *</label>
                                    <input type="datetime-local" class="hyrr-form-input" id="reschedule-start" value="${startIso}" required>
                                </div>
                                <div class="hyrr-form-group">
                                    <label for="reschedule-end" class="hyrr-form-label">New End Time *</label>
                                    <input type="datetime-local" class="hyrr-form-input" id="reschedule-end" value="${endIso}" required>
                                </div>
                            </div>

                            <div class="hyrr-form-group">
                                <label for="reschedule-tz" class="hyrr-form-label">Timezone</label>
                                <select class="hyrr-form-select" id="reschedule-tz">
                                    <option value="UTC" ${e.timezone === 'UTC' ? 'selected' : ''}>UTC (Coordinated Universal Time)</option>
                                    <option value="America/New_York" ${e.timezone === 'America/New_York' ? 'selected' : ''}>America/New_York (Eastern)</option>
                                    <option value="America/Chicago" ${e.timezone === 'America/Chicago' ? 'selected' : ''}>America/Chicago (Central)</option>
                                    <option value="America/Los_Angeles" ${e.timezone === 'America/Los_Angeles' ? 'selected' : ''}>America/Los_Angeles (Pacific)</option>
                                    <option value="Europe/London" ${e.timezone === 'Europe/London' ? 'selected' : ''}>Europe/London (GMT/BST)</option>
                                    <option value="Asia/Kolkata" ${e.timezone === 'Asia/Kolkata' ? 'selected' : ''}>Asia/Kolkata (IST)</option>
                                </select>
                            </div>

                            <div class="hyrr-form-group">
                                <label for="reschedule-reason" class="hyrr-form-label">Rescheduling Reason *</label>
                                <input type="text" class="hyrr-form-input" id="reschedule-reason" placeholder="e.g. Candidate requested different time slot" required>
                            </div>
                        </div>
                        <div class="hyrr-modal-footer">
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-check-reschedule-conflict">Check Availability</button>
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-secondary" id="btn-reschedule-cancel">Cancel</button>
                            <button type="submit" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-reschedule-submit">Save & Reschedule</button>
                        </div>
                    </form>
                </div>
            </div>
        `;

        this.trapModalFocus(mount);

        mount.querySelector('#btn-modal-close')?.addEventListener('click', () => this.openEventDetails(e));
        mount.querySelector('#btn-reschedule-cancel')?.addEventListener('click', () => this.openEventDetails(e));
        mount.querySelector('#hyrr-modal-backdrop')?.addEventListener('click', (ev) => {
            if (ev.target.id === 'hyrr-modal-backdrop') this.openEventDetails(e);
        });

        const startInput = mount.querySelector('#reschedule-start');
        const endInput = mount.querySelector('#reschedule-end');
        const tzSelect = mount.querySelector('#reschedule-tz');
        const banner = mount.querySelector('#reschedule-conflict-banner');

        const doConflictCheck = async () => {
            if (!startInput.value || !endInput.value) return;
            const sIso = startInput.value + ':00';
            const eIso = endInput.value + ':00';
            const tz = tzSelect.value || 'UTC';

            const userIds = [this.user.id];
            const emails = [];
            if (e.participants) {
                e.participants.forEach(p => {
                    if (p.userId) userIds.push(p.userId);
                    if (p.email) emails.push(p.email);
                });
            }

            try {
                const res = await calendarClient.checkConflicts({
                    startTime: sIso,
                    endTime: eIso,
                    timezone: tz,
                    participantUserIds: userIds,
                    participantEmails: emails,
                    excludeEventId: e.id,
                    suggestAlternatives: true
                });
                if (res && res.hasConflict) {
                    banner.style.display = 'block';
                    banner.innerHTML = `
                        <div style="padding:10px 12px; background:#FEF2F2; border:1px solid #FECACA; border-radius:6px; margin-bottom:12px; font-size:0.85rem; color:#991B1B;">
                            <strong>Conflict Detected:</strong> ${this.escapeHtml(res.summary || 'Selected interval overlaps with existing bookings')}
                        </div>
                    `;
                } else {
                    banner.style.display = 'block';
                    banner.innerHTML = `
                        <div style="padding:8px 12px; background:#F0FDF4; border:1px solid #BBF7D0; border-radius:6px; margin-bottom:12px; font-size:0.85rem; color:#166534;">
                            ✓ All participants are available at this time.
                        </div>
                    `;
                }
            } catch (err) {
                console.warn('Conflict check check failed:', err);
            }
        };

        mount.querySelector('#btn-check-reschedule-conflict')?.addEventListener('click', doConflictCheck);
        startInput.addEventListener('change', doConflictCheck);
        endInput.addEventListener('change', doConflictCheck);

        mount.querySelector('#hyrr-form-reschedule-event')?.addEventListener('submit', async (ev) => {
            ev.preventDefault();
            const newStartTime = startInput.value ? startInput.value + ':00' : null;
            const newEndTime = endInput.value ? endInput.value + ':00' : null;
            const timezone = tzSelect.value || 'UTC';
            const reason = mount.querySelector('#reschedule-reason')?.value?.trim();

            if (!newStartTime || !newEndTime) {
                alert('Both start and end time are required');
                return;
            }
            if (new Date(newStartTime) >= new Date(newEndTime)) {
                alert('End time must be after start time');
                return;
            }

            const btnSubmit = mount.querySelector('#btn-reschedule-submit');
            btnSubmit.disabled = true;
            btnSubmit.textContent = 'Saving...';

            try {
                const updated = await calendarClient.rescheduleEvent(e.id, {
                    newStartTime,
                    newEndTime,
                    timezone,
                    reason,
                    version: e.version
                });
                this.closeModal();
                await this.loadEvents();
                if (updated) {
                    this.openEventDetails(updated);
                }
            } catch (err) {
                btnSubmit.disabled = false;
                btnSubmit.textContent = 'Save & Reschedule';
                if (err.status === 409) {
                    alert('Concurreny Conflict: This event was modified by another user. Reloading event...');
                    const refreshed = await calendarClient.getEvent(e.id);
                    this.openEventDetails(refreshed);
                } else {
                    alert('Failed to reschedule event: ' + (err.message || 'Server error'));
                }
            }
        });
    }

    async openRescheduleHistoryModal(e) {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        let historyList = [];
        try {
            historyList = await calendarClient.getRescheduleHistory(e.id);
        } catch (err) {
            console.error('Failed to fetch reschedule history:', err);
        }

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="modal-history-title">
                <div class="hyrr-modal-card" style="max-width: 680px;">
                    <div class="hyrr-modal-header">
                        <h2 class="hyrr-modal-title" id="modal-history-title">Reschedule History: ${this.escapeHtml(e.title)}</h2>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close" aria-label="Close dialog">×</button>
                    </div>
                    <div class="hyrr-modal-body" style="max-height:60vh; overflow-y:auto;">
                        ${(historyList && historyList.length > 0) ? `
                            <table class="hyrr-history-table">
                                <thead>
                                    <tr>
                                        <th>Date Changed</th>
                                        <th>Previous Schedule</th>
                                        <th>New Schedule</th>
                                        <th>Reason</th>
                                        <th>Changed By</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    ${historyList.map(h => `
                                        <tr>
                                            <td>${this.formatDateTime(h.createdAt)}</td>
                                            <td style="color:#DC2626; text-decoration:line-through; font-size:0.75rem;">
                                                ${this.formatDateTime(h.previousStartTime)} – ${this.formatDateTime(h.previousEndTime)}
                                            </td>
                                            <td style="color:#16A34A; font-weight:600; font-size:0.75rem;">
                                                ${this.formatDateTime(h.newStartTime)} – ${this.formatDateTime(h.newEndTime)}
                                            </td>
                                            <td style="font-style:italic;">${this.escapeHtml(h.reason || 'None provided')}</td>
                                            <td>${this.escapeHtml(h.rescheduledByName || h.rescheduledByEmail || 'System')}</td>
                                        </tr>
                                    `).join('')}
                                </tbody>
                            </table>
                        ` : `
                            <div style="text-align:center; padding:24px; color:#64748B;">
                                No reschedule history records found for this event.
                            </div>
                        `}
                    </div>
                    <div class="hyrr-modal-footer">
                        <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-hist-back">Back to Details</button>
                    </div>
                </div>
            </div>
        `;

        this.trapModalFocus(mount);

        mount.querySelector('#btn-modal-close')?.addEventListener('click', () => this.openEventDetails(e));
        mount.querySelector('#btn-hist-back')?.addEventListener('click', () => this.openEventDetails(e));
        mount.querySelector('#hyrr-modal-backdrop')?.addEventListener('click', (ev) => {
            if (ev.target.id === 'hyrr-modal-backdrop') this.openEventDetails(e);
        });
    }

    promptDeleteEvent(e) {
        const isRecurring = e.isRecurring || e.parentEventId || (e.recurrencePattern && e.recurrencePattern !== 'NONE');
        let scope = 'THIS_EVENT';
        if (isRecurring) {
            const scopeChoice = prompt('This event is part of a recurring series.\nSelect deletion scope:\n1 = This event only\n2 = This and following events\n3 = All events in series', '1');
            if (scopeChoice === null) return;
            if (scopeChoice === '3') {
                scope = 'ALL_EVENTS';
            } else if (scopeChoice === '2') {
                scope = 'THIS_AND_FOLLOWING';
            } else {
                scope = 'THIS_EVENT';
            }
        } else {
            if (!confirm('Are you sure you want to permanently delete or cancel this event?')) {
                return;
            }
        }

        calendarClient.deleteEvent(e.id, scope)
            .then(() => {
                this.closeModal();
                return this.loadEvents();
            })
            .catch(err => {
                alert('Failed to delete event: ' + (err.message || 'Server error'));
            });
    }


    openCreateEventModal(preferredDate, preferredHour) {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        let activeCalId = this.selectedCalendarId;
        if (!activeCalId || activeCalId === 'all') {
            const primary = this.calendars.find(c => c.primary) || this.calendars[0];
            activeCalId = primary ? primary.id : '';
        }

        const now = preferredDate ? new Date(preferredDate) : new Date();
        now.setMinutes(0, 0, 0);

        if (preferredHour !== undefined && preferredHour !== null) {
            now.setHours(preferredHour);
        } else {
            now.setHours(now.getHours() + 1);
        }

        const startIso = this.formatDateForInput(now);
        const endD = new Date(now);
        endD.setHours(endD.getHours() + 1);
        const endIso = this.formatDateForInput(endD);

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="modal-create-title">
                <div class="hyrr-modal-card" style="max-width: 580px;">
                    <div class="hyrr-modal-header">
                        <h2 class="hyrr-modal-title" id="modal-create-title">Schedule New Event</h2>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close" aria-label="Close dialog">×</button>
                    </div>
                    <form id="hyrr-form-create-event">
                        <div class="hyrr-modal-body" style="max-height: 70vh; overflow-y: auto;">
                            <!-- Module 09: Conflict & Availability Feedback Banner -->
                            <div id="create-event-conflict-banner" style="display:none;"></div>

                            <div class="hyrr-form-group">
                                <label for="evt-title" class="hyrr-form-label">Event Title *</label>
                                <input type="text" class="hyrr-form-input" id="evt-title" required placeholder="e.g. Technical Round 1: System Design" autofocus>
                            </div>

                            <div class="hyrr-form-row">
                                <div class="hyrr-form-group">
                                    <label for="evt-calendar" class="hyrr-form-label">Target Calendar *</label>
                                    <select class="hyrr-form-select" id="evt-calendar" required>
                                        ${this.calendars.map(c => `
                                            <option value="${c.id}" ${String(c.id) === String(activeCalId) ? 'selected' : ''}>
                                                ${this.escapeHtml(c.name)} (${c.scope || 'PERSONAL'})
                                            </option>
                                        `).join('')}
                                    </select>
                                </div>
                                <div class="hyrr-form-group">
                                    <label for="evt-type" class="hyrr-form-label">Event Type *</label>
                                    <select class="hyrr-form-select" id="evt-type" required>
                                        <option value="INTERVIEW">INTERVIEW</option>
                                        <option value="SCREENING">SCREENING</option>
                                        <option value="MEETING">MEETING</option>
                                        <option value="DEADLINE">DEADLINE</option>
                                        <option value="REVIEW">REVIEW</option>
                                    </select>
                                </div>
                            </div>

                            <div class="hyrr-form-group" id="recruitment-app-group" style="margin-top: 6px;">
                                <label for="evt-application-id" class="hyrr-form-label">Job Application ID (Recruitment Link)</label>
                                <input type="text" class="hyrr-form-input" id="evt-application-id" placeholder="e.g. app-123 (links this interview to candidate pipeline)">
                                <small style="color:#64748B; font-size:0.75rem;">Optional: associates event with candidate application, company, and recruitment pipeline.</small>
                            </div>

                            <div class="hyrr-form-group" style="margin-top: 4px; margin-bottom: 4px;">
                                <label style="display:flex; align-items:center; gap:8px; font-size:0.875rem; font-weight:500; cursor:pointer;">
                                    <input type="checkbox" id="evt-allday">
                                    All-day event
                                </label>
                            </div>

                            <div class="hyrr-form-row" id="time-inputs-row">
                                <div class="hyrr-form-group">
                                    <label for="evt-start" class="hyrr-form-label" id="lbl-evt-start">Start Time *</label>
                                    <input type="datetime-local" class="hyrr-form-input" id="evt-start" value="${startIso}" required>
                                </div>
                                <div class="hyrr-form-group">
                                    <label for="evt-end" class="hyrr-form-label" id="lbl-evt-end">End Time *</label>
                                    <input type="datetime-local" class="hyrr-form-input" id="evt-end" value="${endIso}" required>
                                </div>
                            </div>

                            <!-- Recurrence Section -->
                            <div class="hyrr-form-row" style="margin-top: 4px;">
                                <div class="hyrr-form-group">
                                    <label for="evt-recurrence-pattern" class="hyrr-form-label">Repeat</label>
                                    <select class="hyrr-form-select" id="evt-recurrence-pattern">
                                        <option value="NONE">Does not repeat</option>
                                        <option value="DAILY">Daily</option>
                                        <option value="WEEKLY">Weekly</option>
                                        <option value="MONTHLY">Monthly</option>
                                        <option value="YEARLY">Yearly</option>
                                    </select>
                                </div>
                                <div class="hyrr-form-group" id="recurrence-interval-group" style="display:none;">
                                    <label for="evt-recurrence-interval" class="hyrr-form-label">Repeat Every</label>
                                    <input type="number" class="hyrr-form-input" id="evt-recurrence-interval" min="1" max="52" value="1">
                                </div>
                            </div>

                            <div id="recurrence-options" style="display:none; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:6px; padding:10px 12px; margin-top:4px;">
                                <!-- Weekdays selector for weekly recurrence -->
                                <div id="recurrence-weekdays-group" style="display:none; margin-bottom:10px;">
                                    <label class="hyrr-form-label" style="margin-bottom:4px;">Repeat On Days</label>
                                    <div style="display:flex; gap:6px; flex-wrap:wrap;">
                                        <label style="display:inline-flex; align-items:center; gap:3px; font-size:0.8rem; background:#FFF; border:1px solid #CBD5E1; padding:3px 8px; border-radius:4px; cursor:pointer;"><input type="checkbox" name="rec-dow" value="MONDAY"> Mon</label>
                                        <label style="display:inline-flex; align-items:center; gap:3px; font-size:0.8rem; background:#FFF; border:1px solid #CBD5E1; padding:3px 8px; border-radius:4px; cursor:pointer;"><input type="checkbox" name="rec-dow" value="TUESDAY"> Tue</label>
                                        <label style="display:inline-flex; align-items:center; gap:3px; font-size:0.8rem; background:#FFF; border:1px solid #CBD5E1; padding:3px 8px; border-radius:4px; cursor:pointer;"><input type="checkbox" name="rec-dow" value="WEDNESDAY"> Wed</label>
                                        <label style="display:inline-flex; align-items:center; gap:3px; font-size:0.8rem; background:#FFF; border:1px solid #CBD5E1; padding:3px 8px; border-radius:4px; cursor:pointer;"><input type="checkbox" name="rec-dow" value="THURSDAY"> Thu</label>
                                        <label style="display:inline-flex; align-items:center; gap:3px; font-size:0.8rem; background:#FFF; border:1px solid #CBD5E1; padding:3px 8px; border-radius:4px; cursor:pointer;"><input type="checkbox" name="rec-dow" value="FRIDAY"> Fri</label>
                                        <label style="display:inline-flex; align-items:center; gap:3px; font-size:0.8rem; background:#FFF; border:1px solid #CBD5E1; padding:3px 8px; border-radius:4px; cursor:pointer;"><input type="checkbox" name="rec-dow" value="SATURDAY"> Sat</label>
                                        <label style="display:inline-flex; align-items:center; gap:3px; font-size:0.8rem; background:#FFF; border:1px solid #CBD5E1; padding:3px 8px; border-radius:4px; cursor:pointer;"><input type="checkbox" name="rec-dow" value="SUNDAY"> Sun</label>
                                    </div>
                                </div>

                                <!-- Monthly Pattern Selector -->
                                <div id="recurrence-monthly-group" style="display:none; margin-bottom:10px;">
                                    <label for="evt-monthly-pattern" class="hyrr-form-label" style="margin-bottom:4px;">Monthly Recurrence Rule</label>
                                    <select class="hyrr-form-select" id="evt-monthly-pattern">
                                        <option value="DAY_OF_MONTH">Same day of the month (e.g. 15th)</option>
                                        <option value="ORDINAL_WEEKDAY">Specific weekday (e.g. 1st Monday, Last Friday)</option>
                                        <option value="LAST_DAY">Last day of every month</option>
                                    </select>
                                </div>

                                <!-- Holiday Policy Selector -->
                                <div style="margin-bottom:10px;">
                                    <label for="evt-holiday-policy" class="hyrr-form-label" style="margin-bottom:4px;">Company Holiday Policy</label>
                                    <select class="hyrr-form-select" id="evt-holiday-policy">
                                        <option value="SKIP_OCCURRENCE">Skip occurrences falling on company holidays</option>
                                        <option value="NEXT_WORKING_DAY">Shift to next working business day</option>
                                        <option value="ALLOW">Allow scheduling on company holidays</option>
                                        <option value="REJECT">Reject if falls on company holiday</option>
                                    </select>
                                </div>

                                <label class="hyrr-form-label" style="margin-bottom:6px;">Ends</label>
                                <div style="display:flex; flex-direction:column; gap:8px; font-size:0.85rem;">
                                    <label style="display:flex; align-items:center; gap:8px;">
                                        <input type="radio" name="rec-end-type" value="count" checked>
                                        After <input type="number" id="evt-recurrence-count" min="1" max="52" value="10" style="width:60px; padding:2px 6px; margin:0 4px; border:1px solid #CBD5E1; border-radius:4px;"> occurrences
                                    </label>
                                    <label style="display:flex; align-items:center; gap:8px;">
                                        <input type="radio" name="rec-end-type" value="date">
                                        On date <input type="date" id="evt-recurrence-end-date" style="padding:2px 6px; margin-left:4px; border:1px solid #CBD5E1; border-radius:4px;">
                                    </label>
                                </div>

                                <!-- Preview Recurrence Button & Container -->
                                <div style="margin-top:10px; border-top:1px dashed #CBD5E1; padding-top:8px;">
                                    <button type="button" id="btn-preview-recurrence" class="hyrr-cal-btn hyrr-cal-btn-outline" style="font-size:0.75rem; padding:3px 10px; color:#1D4ED8; border-color:#93C5FD; background:#EFF6FF;">
                                        Preview Series Occurrences
                                    </button>
                                    <div id="recurrence-preview-box" style="display:none; margin-top:8px; max-height:120px; overflow-y:auto; font-size:0.75rem; background:#FFF; border:1px solid #E2E8F0; border-radius:4px; padding:6px 8px;">
                                    </div>
                                </div>
                            </div>

                            <!-- Module 13: Meeting Mode & Provider Selection -->
                            <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:12px; margin-top:8px; margin-bottom:8px;">
                                <div class="hyrr-form-row">
                                    <div class="hyrr-form-group">
                                        <label for="evt-meeting-mode" class="hyrr-form-label">Meeting Mode *</label>
                                        <select class="hyrr-form-select" id="evt-meeting-mode">
                                            <option value="VIDEO" selected>Video Meeting (Google Meet / Teams / URL)</option>
                                            <option value="IN_PERSON">In-Person (Office / Room)</option>
                                            <option value="PHONE">Phone Call (Dial-in + PIN)</option>
                                            <option value="OTHER">Other Location / Custom</option>
                                        </select>
                                    </div>
                                    <div class="hyrr-form-group" id="grp-meeting-provider">
                                        <label for="evt-meeting-provider" class="hyrr-form-label">Video Provider</label>
                                        <select class="hyrr-form-select" id="evt-meeting-provider">
                                            <option value="GOOGLE_MEET">Google Meet</option>
                                            <option value="MICROSOFT_TEAMS">Microsoft Teams</option>
                                            <option value="ZOOM">Zoom</option>
                                            <option value="MANUAL" selected>Manual Link</option>
                                        </select>
                                    </div>
                                </div>

                                <div class="hyrr-form-group" id="grp-meeting-link">
                                    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:4px;">
                                        <label for="evt-link" class="hyrr-form-label" style="margin-bottom:0;">Meeting URL</label>
                                        <button type="button" id="btn-generate-meet-link" class="hyrr-cal-btn hyrr-cal-btn-outline" style="padding:2px 8px; font-size:0.75rem; color:#2563EB; border-color:#BFDBFE; background:#EFF6FF;">
                                            Auto-Generate Link
                                        </button>
                                    </div>
                                    <input type="url" class="hyrr-form-input" id="evt-link" placeholder="https://meet.google.com/xyz-abc or video meeting URL">
                                    <div id="evt-link-val-msg" style="display:none; font-size:0.75rem; margin-top:4px;"></div>
                                </div>

                                <div class="hyrr-form-group" id="grp-location" style="margin-top:6px;">
                                    <label for="evt-location" class="hyrr-form-label">Physical Location / Room</label>
                                    <input type="text" class="hyrr-form-input" id="evt-location" placeholder="e.g. Conference Room A, 4th Floor or Office Address">
                                </div>

                                <div class="hyrr-form-row" id="grp-phone" style="display:none; margin-top:6px;">
                                    <div class="hyrr-form-group">
                                        <label for="evt-dial-in" class="hyrr-form-label">Dial-in Phone Number</label>
                                        <input type="text" class="hyrr-form-input" id="evt-dial-in" placeholder="+1-555-0199 or +91-80-4000">
                                    </div>
                                    <div class="hyrr-form-group">
                                        <label for="evt-pin" class="hyrr-form-label">Access PIN / Code</label>
                                        <input type="text" class="hyrr-form-input" id="evt-pin" placeholder="1234#">
                                    </div>
                                </div>

                                <div class="hyrr-form-group" style="margin-top:6px;">
                                    <label for="evt-meeting-instructions" class="hyrr-form-label">Meeting Instructions / Notes</label>
                                    <input type="text" class="hyrr-form-input" id="evt-meeting-instructions" placeholder="e.g. Join 5 mins prior; have ID ready">
                                </div>
                            </div>

                            <div class="hyrr-form-group">
                                <label for="evt-desc" class="hyrr-form-label">Description / Preparation Notes</label>
                                <textarea class="hyrr-form-textarea" id="evt-desc" rows="3" placeholder="Candidate preparation materials, agenda topics, and focus areas..."></textarea>
                            </div>
                        </div>
                        <div class="hyrr-modal-footer">
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-cancel-create">Cancel</button>
                            <button type="submit" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-submit-create">Schedule Event</button>
                        </div>
                    </form>
                </div>
            </div>
        `;

        this.trapModalFocus(mount);

        mount.querySelector('#btn-modal-close')?.addEventListener('click', () => this.closeModal());
        mount.querySelector('#btn-cancel-create')?.addEventListener('click', () => this.closeModal());

        const alldayCb = mount.querySelector('#evt-allday');
        const startInput = mount.querySelector('#evt-start');
        const endInput = mount.querySelector('#evt-end');
        const lblStart = mount.querySelector('#lbl-evt-start');
        const lblEnd = mount.querySelector('#lbl-evt-end');

        alldayCb?.addEventListener('change', () => {
            if (alldayCb.checked) {
                lblStart.textContent = 'Start Date *';
                lblEnd.textContent = 'End Date *';
                startInput.type = 'date';
                endInput.type = 'date';
                startInput.value = startIso.split('T')[0];
                endInput.value = endIso.split('T')[0];
            } else {
                lblStart.textContent = 'Start Time *';
                lblEnd.textContent = 'End Time *';
                startInput.type = 'datetime-local';
                endInput.type = 'datetime-local';
                startInput.value = startIso;
                endInput.value = endIso;
            }
        });

        const modeSelect = mount.querySelector('#evt-meeting-mode');
        const grpProvider = mount.querySelector('#grp-meeting-provider');
        const grpLink = mount.querySelector('#grp-meeting-link');
        const grpLoc = mount.querySelector('#grp-location');
        const grpPhone = mount.querySelector('#grp-phone');
        const btnGenLink = mount.querySelector('#btn-generate-meet-link');
        const linkInput = mount.querySelector('#evt-link');

        modeSelect?.addEventListener('change', () => {
            const m = modeSelect.value;
            if (m === 'VIDEO') {
                if (grpProvider) grpProvider.style.display = 'block';
                if (grpLink) grpLink.style.display = 'block';
                if (grpPhone) grpPhone.style.display = 'none';
            } else if (m === 'IN_PERSON') {
                if (grpProvider) grpProvider.style.display = 'none';
                if (grpLink) grpLink.style.display = 'none';
                if (grpPhone) grpPhone.style.display = 'none';
            } else if (m === 'PHONE') {
                if (grpProvider) grpProvider.style.display = 'none';
                if (grpLink) grpLink.style.display = 'none';
                if (grpPhone) grpPhone.style.display = 'flex';
            } else {
                if (grpProvider) grpProvider.style.display = 'none';
                if (grpLink) grpLink.style.display = 'none';
                if (grpPhone) grpPhone.style.display = 'none';
            }
        });

        btnGenLink?.addEventListener('click', async () => {
            const prov = mount.querySelector('#evt-meeting-provider')?.value || 'GOOGLE_MEET';
            const ttl = mount.querySelector('#evt-title')?.value || 'Meeting';
            const sTime = mount.querySelector('#evt-start')?.value;
            const eTime = mount.querySelector('#evt-end')?.value;
            btnGenLink.disabled = true;
            btnGenLink.textContent = 'Generating...';
            try {
                const res = await calendarClient.generateMeeting({
                    provider: prov,
                    title: ttl,
                    startTime: sTime,
                    endTime: eTime
                });
                if (res && res.meetingUrl) {
                    linkInput.value = res.meetingUrl;
                    const valMsg = mount.querySelector('#evt-link-val-msg');
                    if (valMsg) {
                        valMsg.style.display = 'block';
                        valMsg.style.color = '#16A34A';
                        valMsg.textContent = `Generated: ${res.meetingUrl}`;
                    }
                }
            } catch (err) {
                alert('Meeting generation: ' + (err.message || 'Check provider connection'));
            } finally {
                btnGenLink.disabled = false;
                btnGenLink.textContent = 'Auto-Generate Link';
            }
        });

        const recPatternSelect = mount.querySelector('#evt-recurrence-pattern');
        const recIntervalGroup = mount.querySelector('#recurrence-interval-group');
        const recOptionsDiv = mount.querySelector('#recurrence-options');

        const recWeekdaysGrp = mount.querySelector('#recurrence-weekdays-group');
        const recMonthlyGrp = mount.querySelector('#recurrence-monthly-group');
        const btnPreviewRec = mount.querySelector('#btn-preview-recurrence');
        const previewBox = mount.querySelector('#recurrence-preview-box');

        recPatternSelect?.addEventListener('change', () => {
            const pattern = recPatternSelect.value;
            const hasRec = pattern !== 'NONE';
            recIntervalGroup.style.display = hasRec ? 'flex' : 'none';
            recOptionsDiv.style.display = hasRec ? 'block' : 'none';

            if (recWeekdaysGrp) recWeekdaysGrp.style.display = pattern === 'WEEKLY' ? 'block' : 'none';
            if (recMonthlyGrp) recMonthlyGrp.style.display = pattern === 'MONTHLY' ? 'block' : 'none';
            if (previewBox) previewBox.style.display = 'none';
        });

        btnPreviewRec?.addEventListener('click', async () => {
            const startVal = mount.querySelector('#evt-start')?.value;
            const endVal = mount.querySelector('#evt-end')?.value;
            const pattern = recPatternSelect?.value || 'NONE';
            if (!startVal || !endVal || pattern === 'NONE') {
                alert('Please select start/end times and a recurrence pattern first.');
                return;
            }
            const interval = parseInt(mount.querySelector('#evt-recurrence-interval')?.value || '1', 10);
            const endType = mount.querySelector('input[name="rec-end-type"]:checked')?.value;
            const count = endType === 'count' ? parseInt(mount.querySelector('#evt-recurrence-count')?.value || '10', 10) : null;
            const endDate = endType === 'date' ? mount.querySelector('#evt-recurrence-end-date')?.value : null;

            const selectedDows = Array.from(mount.querySelectorAll('input[name="rec-dow"]:checked')).map(cb => cb.value).join(',');
            const monthlyPattern = mount.querySelector('#evt-monthly-pattern')?.value || 'DAY_OF_MONTH';
            const holidayPolicy = mount.querySelector('#evt-holiday-policy')?.value || 'SKIP_OCCURRENCE';

            btnPreviewRec.disabled = true;
            btnPreviewRec.textContent = 'Calculating...';
            try {
                const preview = await calendarClient.previewRecurrence({
                    startTime: startVal.length === 16 ? startVal + ':00' : startVal,
                    endTime: endVal.length === 16 ? endVal + ':00' : endVal,
                    recurrencePattern: pattern,
                    recurrenceInterval: interval,
                    recurrenceCount: count,
                    recurrenceEndDate: endDate ? endDate + 'T23:59:59' : null,
                    recurrenceDaysOfWeek: selectedDows || null,
                    monthlyPatternType: monthlyPattern,
                    holidayPolicy: holidayPolicy
                });
                if (previewBox && preview && preview.occurrences) {
                    previewBox.style.display = 'block';
                    previewBox.innerHTML = `
                        <div style="font-weight:600; color:#1E3A8A; margin-bottom:4px;">
                            ${this.escapeHtml(preview.description || '')} (${preview.totalOccurrences} total)
                        </div>
                        <ul style="padding-left:16px; margin:0; line-height:1.5;">
                            ${preview.occurrences.map(o => `
                                <li>
                                    ${this.formatDateTime(new Date(o.startTime))}
                                    ${o.isHolidayAdjusted ? `<span style="color:#D97706; font-weight:600; margin-left:4px;">[${this.escapeHtml(o.holidayName || 'Holiday Adjusted')}]</span>` : ''}
                                </li>
                            `).join('')}
                        </ul>
                    `;
                }
            } catch (err) {
                alert('Recurrence preview: ' + (err.message || 'Unable to preview'));
            } finally {
                btnPreviewRec.disabled = false;
                btnPreviewRec.textContent = 'Preview Series Occurrences';
            }
        });

        const typeSelect = mount.querySelector('#evt-type');
        const appGroup = mount.querySelector('#recruitment-app-group');
        typeSelect?.addEventListener('change', () => {
            const isRecruitment = typeSelect.value === 'INTERVIEW' || typeSelect.value === 'SCREENING';
            if (appGroup) appGroup.style.display = isRecruitment ? 'block' : 'none';
        });

        const form = mount.querySelector('#hyrr-form-create-event');
        if (form) {
            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                await this.submitCreateEvent(form);
            });
        }
    }

    async submitCreateEvent(form) {
        const title = form.querySelector('#evt-title').value.trim();
        const calId = form.querySelector('#evt-calendar').value;
        const type = form.querySelector('#evt-type').value;
        const isAllDay = form.querySelector('#evt-allday')?.checked || false;
        let start = form.querySelector('#evt-start').value;
        let end = form.querySelector('#evt-end').value;
        const location = form.querySelector('#evt-location').value.trim();
        const link = form.querySelector('#evt-link').value.trim();
        const desc = form.querySelector('#evt-desc').value.trim();
        const recPattern = form.querySelector('#evt-recurrence-pattern')?.value || 'NONE';
        const recInterval = parseInt(form.querySelector('#evt-recurrence-interval')?.value || '1', 10);
        const recEndType = form.querySelector('input[name="rec-end-type"]:checked')?.value;
        const recCount = recEndType === 'count' ? parseInt(form.querySelector('#evt-recurrence-count')?.value || '10', 10) : null;
        const recEndDate = recEndType === 'date' ? form.querySelector('#evt-recurrence-end-date')?.value : null;

        const meetingMode = form.querySelector('#evt-meeting-mode')?.value || 'VIDEO';
        const meetingProvider = form.querySelector('#evt-meeting-provider')?.value || 'MANUAL';
        const dialInNumber = form.querySelector('#evt-dial-in')?.value?.trim();
        const dialInPin = form.querySelector('#evt-pin')?.value?.trim();
        const meetingInstructions = form.querySelector('#evt-meeting-instructions')?.value?.trim();

        if (!title || !start || !end || !calId) {
            alert('Please fill in all mandatory fields.');
            return;
        }

        let formattedStart, formattedEnd;
        if (isAllDay) {
            formattedStart = start + 'T00:00:00';
            formattedEnd = end + 'T23:59:59';
        } else {
            formattedStart = start.length === 16 ? start + ':00' : start;
            formattedEnd = end.length === 16 ? end + ':00' : end;
        }

        if (new Date(formattedEnd) < new Date(formattedStart)) {
            alert('End time cannot be before start time.');
            return;
        }

        const payload = {
            title,
            eventType: type,
            startTime: formattedStart,
            endTime: formattedEnd,
            isAllDay,
            location: location || null,
            meetingLink: link || null,
            description: desc || null,
            meetingMode,
            meetingProvider,
            dialInNumber: dialInNumber || null,
            dialInPin: dialInPin || null,
            meetingInstructions: meetingInstructions || null
        };

        const appId = form.querySelector('#evt-application-id')?.value?.trim();
        if (appId) {
            payload.applicationId = appId;
        }

        if (recPattern !== 'NONE') {
            payload.recurrencePattern = recPattern;
            payload.recurrenceInterval = recInterval || 1;
            if (recCount) payload.recurrenceCount = recCount;
            if (recEndDate) payload.recurrenceEndDate = recEndDate + 'T23:59:59';

            if (recPattern === 'WEEKLY') {
                const activeDays = Array.from(form.querySelectorAll('.dow-pill.active')).map(p => p.getAttribute('data-day'));
                if (activeDays.length > 0) {
                    payload.recurrenceDaysOfWeek = activeDays.join(',');
                }
            } else if (recPattern === 'MONTHLY') {
                const mpt = form.querySelector('#evt-monthly-pattern-type')?.value;
                if (mpt) payload.monthlyPatternType = mpt;
            }

            const holidayPolicy = form.querySelector('#evt-holiday-policy')?.value;
            if (holidayPolicy) {
                payload.holidayPolicy = holidayPolicy;
            }
        }

        const submitBtn = form.querySelector('#btn-submit-create');
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Scheduling...';
        }

        const banner = form.querySelector('#create-event-conflict-banner');
        if (banner) banner.style.display = 'none';

        try {
            await calendarClient.createEvent(calId, payload);
            this.closeModal();
            await this.loadEvents();
        } catch (err) {
            const isConflict = err.status === 409 || err.code === 'CONFLICT' || (err.message && err.message.toLowerCase().includes('conflict'));
            if (isConflict && banner) {
                banner.style.display = 'block';
                const cat = err.fieldErrors?.conflictCategory || 'SCHEDULING CONFLICT';
                const detail = err.fieldErrors?.conflictDetail || err.message || 'The selected time conflicts with existing commitments or working hours.';

                banner.innerHTML = `
                    <div class="hyrr-conflict-alert">
                        <span class="hyrr-conflict-badge">${this.escapeHtml(cat)}</span>
                        <div style="font-weight:600; margin-top:2px;">${this.escapeHtml(detail)}</div>
                        <div style="font-size:0.78rem; color:#7F1D1D; margin-top:4px;">
                            Please choose another time, or adjust participant working hours / buffers.
                        </div>
                    </div>
                `;
            } else {
                alert('Failed to schedule event: ' + (err.message || 'Server error'));
            }

            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Schedule Event';
            }
        }
    }

    openEditEventModal(e) {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        const isAllDay = Boolean(e.isAllDay || e.allDay);
        const isRecurring = Boolean(e.isRecurring || e.parentEventId || (e.recurrencePattern && e.recurrencePattern !== 'NONE'));

        const startDate = new Date(e.startTime);
        const endDate = new Date(e.endTime);
        const startIso = this.formatDateForInput(startDate);
        const endIso = this.formatDateForInput(endDate);

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="modal-edit-title">
                <div class="hyrr-modal-card" style="max-width: 580px;">
                    <div class="hyrr-modal-header">
                        <h2 class="hyrr-modal-title" id="modal-edit-title">Edit Event</h2>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close" aria-label="Close dialog">×</button>
                    </div>
                    <form id="hyrr-form-edit-event">
                        <div class="hyrr-modal-body" style="max-height: 70vh; overflow-y: auto;">
                            ${isRecurring ? `
                                <div style="background:#EFF6FF; border:1px solid #BFDBFE; border-radius:6px; padding:10px 12px; margin-bottom:12px;">
                                    <span style="font-size:0.8rem; font-weight:700; color:#1E40AF; text-transform:uppercase;">Recurring Event Scope</span>
                                    <div style="display:flex; gap:16px; margin-top:6px; font-size:0.85rem; color:#1E3A8A; flex-wrap:wrap;">
                                        <label style="display:flex; align-items:center; gap:6px; cursor:pointer;">
                                            <input type="radio" name="edit-scope" value="THIS_EVENT" checked>
                                            This event only
                                        </label>
                                        <label style="display:flex; align-items:center; gap:6px; cursor:pointer;">
                                            <input type="radio" name="edit-scope" value="THIS_AND_FOLLOWING">
                                            This and following events
                                        </label>
                                        <label style="display:flex; align-items:center; gap:6px; cursor:pointer;">
                                            <input type="radio" name="edit-scope" value="ALL_EVENTS">
                                            All events in recurring series
                                        </label>
                                    </div>
                                </div>
                            ` : ''}

                            <div class="hyrr-form-group">
                                <label for="edit-title" class="hyrr-form-label">Event Title *</label>
                                <input type="text" class="hyrr-form-input" id="edit-title" required value="${this.escapeHtml(e.title || '')}">
                            </div>

                            <div class="hyrr-form-row">
                                <div class="hyrr-form-group">
                                    <label for="edit-type" class="hyrr-form-label">Event Type *</label>
                                    <select class="hyrr-form-select" id="edit-type" required>
                                        <option value="INTERVIEW" ${e.eventType === 'INTERVIEW' ? 'selected' : ''}>INTERVIEW</option>
                                        <option value="SCREENING" ${e.eventType === 'SCREENING' ? 'selected' : ''}>SCREENING</option>
                                        <option value="MEETING" ${e.eventType === 'MEETING' ? 'selected' : ''}>MEETING</option>
                                        <option value="DEADLINE" ${e.eventType === 'DEADLINE' ? 'selected' : ''}>DEADLINE</option>
                                        <option value="REVIEW" ${e.eventType === 'REVIEW' ? 'selected' : ''}>REVIEW</option>
                                    </select>
                                </div>
                                <div class="hyrr-form-group">
                                    <label for="edit-status" class="hyrr-form-label">Status</label>
                                    <select class="hyrr-form-select" id="edit-status">
                                        <option value="SCHEDULED" ${e.status === 'SCHEDULED' ? 'selected' : ''}>SCHEDULED</option>
                                        <option value="COMPLETED" ${e.status === 'COMPLETED' ? 'selected' : ''}>COMPLETED</option>
                                        <option value="CANCELLED" ${e.status === 'CANCELLED' ? 'selected' : ''}>CANCELLED</option>
                                    </select>
                                </div>
                            </div>

                            <div class="hyrr-form-group" style="margin-top: 4px; margin-bottom: 4px;">
                                <label style="display:flex; align-items:center; gap:8px; font-size:0.875rem; font-weight:500; cursor:pointer;">
                                    <input type="checkbox" id="edit-allday" ${isAllDay ? 'checked' : ''}>
                                    All-day event
                                </label>
                            </div>

                            <div class="hyrr-form-row" id="edit-time-row">
                                <div class="hyrr-form-group">
                                    <label for="edit-start" class="hyrr-form-label" id="lbl-edit-start">${isAllDay ? 'Start Date *' : 'Start Time *'}</label>
                                    <input type="${isAllDay ? 'date' : 'datetime-local'}" class="hyrr-form-input" id="edit-start" value="${isAllDay ? startIso.split('T')[0] : startIso}" required>
                                </div>
                                <div class="hyrr-form-group">
                                    <label for="edit-end" class="hyrr-form-label" id="lbl-edit-end">${isAllDay ? 'End Date *' : 'End Time *'}</label>
                                    <input type="${isAllDay ? 'date' : 'datetime-local'}" class="hyrr-form-input" id="edit-end" value="${isAllDay ? endIso.split('T')[0] : endIso}" required>
                                </div>
                            </div>

                            <!-- Module 13: Meeting Mode & Provider Selection -->
                            <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:12px; margin-top:8px; margin-bottom:8px;">
                                <div class="hyrr-form-row">
                                    <div class="hyrr-form-group">
                                        <label for="edit-meeting-mode" class="hyrr-form-label">Meeting Mode</label>
                                        <select class="hyrr-form-select" id="edit-meeting-mode">
                                            <option value="VIDEO" ${(e.meetingMode === 'VIDEO' || (!e.meetingMode && e.meetingLink)) ? 'selected' : ''}>Video Meeting</option>
                                            <option value="IN_PERSON" ${e.meetingMode === 'IN_PERSON' ? 'selected' : ''}>In-Person</option>
                                            <option value="PHONE" ${e.meetingMode === 'PHONE' ? 'selected' : ''}>Phone Call</option>
                                            <option value="OTHER" ${e.meetingMode === 'OTHER' ? 'selected' : ''}>Other</option>
                                        </select>
                                    </div>
                                    <div class="hyrr-form-group" id="grp-edit-meeting-provider">
                                        <label for="edit-meeting-provider" class="hyrr-form-label">Video Provider</label>
                                        <select class="hyrr-form-select" id="edit-meeting-provider">
                                            <option value="GOOGLE_MEET" ${e.meetingProvider === 'GOOGLE_MEET' ? 'selected' : ''}>Google Meet</option>
                                            <option value="MICROSOFT_TEAMS" ${e.meetingProvider === 'MICROSOFT_TEAMS' ? 'selected' : ''}>Microsoft Teams</option>
                                            <option value="ZOOM" ${e.meetingProvider === 'ZOOM' ? 'selected' : ''}>Zoom</option>
                                            <option value="MANUAL" ${(e.meetingProvider === 'MANUAL' || !e.meetingProvider) ? 'selected' : ''}>Manual Link</option>
                                        </select>
                                    </div>
                                </div>

                                <div class="hyrr-form-group" id="grp-edit-meeting-link">
                                    <label for="edit-link" class="hyrr-form-label">Meeting URL</label>
                                    <input type="url" class="hyrr-form-input" id="edit-link" value="${this.escapeHtml(e.meetingLink || '')}" placeholder="https://meet.google.com/xyz-abc or video URL">
                                </div>

                                <div class="hyrr-form-group" id="grp-edit-location" style="margin-top:6px;">
                                    <label for="edit-location" class="hyrr-form-label">Location / Room</label>
                                    <input type="text" class="hyrr-form-input" id="edit-location" value="${this.escapeHtml(e.location || '')}">
                                </div>

                                <div class="hyrr-form-row" id="grp-edit-phone" style="display:${e.meetingMode === 'PHONE' ? 'flex' : 'none'}; margin-top:6px;">
                                    <div class="hyrr-form-group">
                                        <label for="edit-dial-in" class="hyrr-form-label">Dial-in Phone Number</label>
                                        <input type="text" class="hyrr-form-input" id="edit-dial-in" value="${this.escapeHtml(e.dialInNumber || '')}">
                                    </div>
                                    <div class="hyrr-form-group">
                                        <label for="edit-pin" class="hyrr-form-label">Access PIN / Code</label>
                                        <input type="text" class="hyrr-form-input" id="edit-pin" value="${this.escapeHtml(e.dialInPin || '')}">
                                    </div>
                                </div>

                                <div class="hyrr-form-group" style="margin-top:6px;">
                                    <label for="edit-meeting-instructions" class="hyrr-form-label">Meeting Instructions</label>
                                    <input type="text" class="hyrr-form-input" id="edit-meeting-instructions" value="${this.escapeHtml(e.meetingInstructions || '')}">
                                </div>
                            </div>

                            <div class="hyrr-form-group">
                                <label for="edit-desc" class="hyrr-form-label">Description / Preparation Notes</label>
                                <textarea class="hyrr-form-textarea" id="edit-desc" rows="3">${this.escapeHtml(e.description || '')}</textarea>
                            </div>
                        </div>
                        <div class="hyrr-modal-footer">
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-cancel-edit">Cancel</button>
                            <button type="submit" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-submit-edit">Save Changes</button>
                        </div>
                    </form>
                </div>
            </div>
        `;

        this.trapModalFocus(mount);

        mount.querySelector('#btn-modal-close')?.addEventListener('click', () => this.closeModal());
        mount.querySelector('#btn-cancel-edit')?.addEventListener('click', () => this.closeModal());

        const alldayCb = mount.querySelector('#edit-allday');
        const startInput = mount.querySelector('#edit-start');
        const endInput = mount.querySelector('#edit-end');
        const lblStart = mount.querySelector('#lbl-edit-start');
        const lblEnd = mount.querySelector('#lbl-edit-end');

        alldayCb?.addEventListener('change', () => {
            if (alldayCb.checked) {
                lblStart.textContent = 'Start Date *';
                lblEnd.textContent = 'End Date *';
                startInput.type = 'date';
                endInput.type = 'date';
                startInput.value = startIso.split('T')[0];
                endInput.value = endIso.split('T')[0];
            } else {
                lblStart.textContent = 'Start Time *';
                lblEnd.textContent = 'End Time *';
                startInput.type = 'datetime-local';
                endInput.type = 'datetime-local';
                startInput.value = startIso;
                endInput.value = endIso;
            }
        });

        const editModeSelect = mount.querySelector('#edit-meeting-mode');
        const editPhoneGrp = mount.querySelector('#grp-edit-phone');
        editModeSelect?.addEventListener('change', () => {
            if (editPhoneGrp) {
                editPhoneGrp.style.display = editModeSelect.value === 'PHONE' ? 'flex' : 'none';
            }
        });

        const form = mount.querySelector('#hyrr-form-edit-event');
        if (form) {
            form.addEventListener('submit', async (ev) => {
                ev.preventDefault();
                await this.submitEditEvent(form, e);
            });
        }
    }

    async submitEditEvent(form, eventObj) {
        const title = form.querySelector('#edit-title').value.trim();
        const type = form.querySelector('#edit-type').value;
        const status = form.querySelector('#edit-status').value;
        const isAllDay = form.querySelector('#edit-allday')?.checked || false;
        let start = form.querySelector('#edit-start').value;
        let end = form.querySelector('#edit-end').value;
        const location = form.querySelector('#edit-location').value.trim();
        const link = form.querySelector('#edit-link').value.trim();
        const desc = form.querySelector('#edit-desc').value.trim();
        const editScope = form.querySelector('input[name="edit-scope"]:checked')?.value || 'THIS_EVENT';

        const meetingMode = form.querySelector('#edit-meeting-mode')?.value || 'VIDEO';
        const meetingProvider = form.querySelector('#edit-meeting-provider')?.value || 'MANUAL';
        const dialInNumber = form.querySelector('#edit-dial-in')?.value?.trim();
        const dialInPin = form.querySelector('#edit-pin')?.value?.trim();
        const meetingInstructions = form.querySelector('#edit-meeting-instructions')?.value?.trim();

        if (!title || !start || !end) {
            alert('Please fill in all mandatory fields.');
            return;
        }

        let formattedStart, formattedEnd;
        if (isAllDay) {
            formattedStart = start + 'T00:00:00';
            formattedEnd = end + 'T23:59:59';
        } else {
            formattedStart = start.length === 16 ? start + ':00' : start;
            formattedEnd = end.length === 16 ? end + ':00' : end;
        }

        if (new Date(formattedEnd) < new Date(formattedStart)) {
            alert('End time cannot be before start time.');
            return;
        }

        const payload = {
            title,
            eventType: type,
            status,
            startTime: formattedStart,
            endTime: formattedEnd,
            isAllDay,
            location: location || null,
            meetingLink: link || null,
            description: desc || null,
            version: eventObj.version !== undefined ? eventObj.version : null,
            editScope,
            meetingMode,
            meetingProvider,
            dialInNumber: dialInNumber || null,
            dialInPin: dialInPin || null,
            meetingInstructions: meetingInstructions || null
        };

        const submitBtn = form.querySelector('#btn-submit-edit');
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Saving...';
        }

        try {
            await calendarClient.updateEvent(eventObj.id, payload);
            this.closeModal();
            await this.loadEvents();
        } catch (err) {
            if (err.status === 409 || (err.message && err.message.toLowerCase().includes('conflict'))) {
                alert('Conflict: The event was modified concurrently by another user or session. Please reload the calendar to view the latest updates.');
            } else {
                alert('Failed to save changes: ' + (err.message || 'Server error'));
            }
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Save Changes';
            }
        }
    }


    async openSharingModal() {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        const calId = this.selectedCalendarId;
        if (!calId || calId === 'all') {
            alert('Please select a specific calendar to manage permissions.');
            return;
        }

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="modal-share-title">
                <div class="hyrr-modal-card">
                    <div class="hyrr-modal-header">
                        <h2 class="hyrr-modal-title" id="modal-share-title">Calendar Sharing & Permissions</h2>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close" aria-label="Close dialog">×</button>
                    </div>
                    <div class="hyrr-modal-body">
                        <div id="hyrr-perm-list-loading" style="text-align:center; padding:16px; color:#64748B;">
                            Loading existing permissions...
                        </div>
                        <div id="hyrr-perm-list-content"></div>

                        <hr style="border:none; border-top:1px solid #E2E8F0; margin:14px 0;">

                        <h3 style="font-size:0.95rem; font-weight:700; margin:0 0 10px 0;">Grant Access to User</h3>
                        <form id="hyrr-form-grant-perm">
                            <div class="hyrr-form-group">
                                <label for="perm-user-id" class="hyrr-form-label">User ID *</label>
                                <input type="number" class="hyrr-form-input" id="perm-user-id" required placeholder="User ID to grant access">
                            </div>
                            <div class="hyrr-form-group" style="margin-top:8px;">
                                <label for="perm-access-level" class="hyrr-form-label">Access Level *</label>
                                <select class="hyrr-form-select" id="perm-access-level" required>
                                    <option value="READ_ONLY">READ_ONLY (View all details)</option>
                                    <option value="READ_WRITE">READ_WRITE (Create and edit events)</option>
                                    <option value="FREE_BUSY_ONLY">FREE_BUSY_ONLY (Privacy-protected availability)</option>
                                </select>
                            </div>
                            <button type="submit" class="hyrr-cal-btn hyrr-cal-btn-primary" style="margin-top:12px; width:100%;">
                                Grant Permission
                            </button>
                        </form>
                    </div>
                    <div class="hyrr-modal-footer">
                        <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-perm-done">Done</button>
                    </div>
                </div>
            </div>
        `;

        this.trapModalFocus(mount);

        mount.querySelector('#btn-modal-close')?.addEventListener('click', () => this.closeModal());
        mount.querySelector('#btn-perm-done')?.addEventListener('click', () => this.closeModal());

        await this.loadPermissionsList(calId);

        const form = mount.querySelector('#hyrr-form-grant-perm');
        if (form) {
            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                const userId = form.querySelector('#perm-user-id').value;
                const accessLevel = form.querySelector('#perm-access-level').value;

                try {
                    await calendarClient.grantPermission(calId, {
                        granteeUserId: Number(userId),
                        permissionLevel: accessLevel,
                        accessLevel: accessLevel
                    });
                    form.reset();
                    await this.loadPermissionsList(calId);
                } catch (err) {
                    alert('Failed to grant permission: ' + (err.message || 'Server error'));
                }
            });
        }
    }

    async loadPermissionsList(calId) {
        const loadingEl = document.getElementById('hyrr-perm-list-loading');
        const contentEl = document.getElementById('hyrr-perm-list-content');
        if (!contentEl) return;

        try {
            const list = await calendarClient.getPermissions(calId);
            if (loadingEl) loadingEl.style.display = 'none';

            if (!list || list.length === 0) {
                contentEl.innerHTML = `<div style="font-size:0.85rem; color:#64748B; padding:8px 0;">No shared permissions granted yet. Only owners and administrators have direct access.</div>`;
                return;
            }

            contentEl.innerHTML = `
                <div style="display:flex; flex-direction:column; gap:8px;">
                    ${list.map(p => `
                        <div style="display:flex; justify-content:space-between; align-items:center; padding:8px 12px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:6px;">
                            <div>
                                <div style="font-weight:600; font-size:0.85rem; color:#0F172A;">User #${p.granteeUserId || p.userId || 'User'}</div>
                                <div style="font-size:0.75rem; color:#64748B;">Level: <strong>${p.permissionLevel || p.accessLevel || 'READ_ONLY'}</strong></div>
                            </div>
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-secondary" data-revoke-id="${p.id}" style="padding:4px 8px; font-size:0.75rem; color:#DC2626;">
                                Revoke
                            </button>
                        </div>
                    `).join('')}
                </div>
            `;

            contentEl.querySelectorAll('[data-revoke-id]').forEach(btn => {
                btn.addEventListener('click', async (e) => {
                    const permId = e.currentTarget.getAttribute('data-revoke-id');
                    if (confirm('Revoke this permission?')) {
                        try {
                            await calendarClient.revokePermission(calId, permId);
                            await this.loadPermissionsList(calId);
                        } catch (err) {
                            alert('Failed to revoke permission: ' + (err.message || 'Server error'));
                        }
                    }
                });
            });
        } catch (err) {
            if (loadingEl) {
                loadingEl.style.color = '#DC2626';
                loadingEl.textContent = 'Unable to load permissions: ' + (err.message || 'Forbidden');
            }
        }
    }

    async openAvailabilityModal() {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="modal-avail-title">
                <div class="hyrr-modal-card" style="max-width: 640px;">
                    <div class="hyrr-modal-header">
                        <h2 class="hyrr-modal-title" id="modal-avail-title">Working Hours & Availability</h2>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close" aria-label="Close dialog">×</button>
                    </div>
                    <div class="hyrr-modal-body" style="max-height: 75vh; overflow-y: auto;">
                        <div class="hyrr-avail-tabs">
                            <button type="button" class="hyrr-avail-tab active" id="tab-working-hours">Weekly Schedule</button>
                            <button type="button" class="hyrr-avail-tab" id="tab-exceptions">Date Exceptions & Leave</button>
                        </div>

                        <!-- TAB 1: WORKING HOURS -->
                        <div id="avail-panel-working-hours">
                            <div id="avail-wh-status" style="display:none; padding:8px 12px; border-radius:6px; margin-bottom:10px; font-size:0.85rem;"></div>

                            <div class="hyrr-form-row" style="margin-bottom:12px;">
                                <div class="hyrr-form-group">
                                    <label class="hyrr-form-label" for="wh-timezone">Time Zone</label>
                                    <select class="hyrr-form-select" id="wh-timezone">
                                        <option value="UTC">UTC (Coordinated Universal Time)</option>
                                        <option value="Asia/Kolkata">Asia/Kolkata (IST +05:30)</option>
                                        <option value="America/New_York">America/New_York (EST/EDT)</option>
                                        <option value="America/Los_Angeles">America/Los_Angeles (PST/PDT)</option>
                                        <option value="Europe/London">Europe/London (GMT/BST)</option>
                                        <option value="Europe/Paris">Europe/Paris (CET/CEST)</option>
                                        <option value="Asia/Singapore">Asia/Singapore (SGT +08:00)</option>
                                        <option value="Asia/Tokyo">Asia/Tokyo (JST +09:00)</option>
                                    </select>
                                </div>
                                <div class="hyrr-form-group">
                                    <label class="hyrr-form-label">Transition Buffers</label>
                                    <div style="display:flex; gap:8px;">
                                        <input type="number" class="hyrr-form-input" id="wh-buf-before" min="0" max="60" placeholder="Before (m)" title="Buffer before meeting (minutes)" style="width:50%;">
                                        <input type="number" class="hyrr-form-input" id="wh-buf-after" min="0" max="60" placeholder="After (m)" title="Buffer after meeting (minutes)" style="width:50%;">
                                    </div>
                                </div>
                            </div>

                            <label class="hyrr-form-label" style="margin-bottom:6px;">Weekly Hours</label>
                            <div id="wh-days-list" style="display:flex; flex-direction:column; gap:6px;">
                                <div style="font-size:0.85rem; color:#64748B;">Loading schedule...</div>
                            </div>

                            <div style="margin-top:14px; display:flex; justify-content:flex-end;">
                                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-save-working-hours">Save Working Hours</button>
                            </div>
                        </div>

                        <!-- TAB 2: EXCEPTIONS -->
                        <div id="avail-panel-exceptions" style="display:none;">
                            <div id="avail-ex-status" style="display:none; padding:8px 12px; border-radius:6px; margin-bottom:10px; font-size:0.85rem;"></div>

                            <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:12px; margin-bottom:14px;">
                                <h3 style="font-size:0.88rem; font-weight:600; color:#0F172A; margin:0 0 8px 0;">Add Date-Specific Exception</h3>
                                <div class="hyrr-form-row">
                                    <div class="hyrr-form-group">
                                        <label class="hyrr-form-label" for="ex-date">Date *</label>
                                        <input type="date" class="hyrr-form-input" id="ex-date" required>
                                    </div>
                                    <div class="hyrr-form-group">
                                        <label class="hyrr-form-label" for="ex-type">Availability Status</label>
                                        <select class="hyrr-form-select" id="ex-type">
                                            <option value="false">Unavailable / Out of Office</option>
                                            <option value="true">Available (Extra Hours / Overtime)</option>
                                        </select>
                                    </div>
                                </div>
                                <div style="margin: 6px 0;">
                                    <label style="display:flex; align-items:center; gap:6px; font-size:0.82rem; cursor:pointer;">
                                        <input type="checkbox" id="ex-allday" checked>
                                        All day exception
                                    </label>
                                </div>
                                <div class="hyrr-form-row" id="ex-times-row" style="display:none; margin-top:6px;">
                                    <div class="hyrr-form-group">
                                        <label class="hyrr-form-label" for="ex-start">Start Time</label>
                                        <input type="time" class="hyrr-form-input" id="ex-start" value="09:00">
                                    </div>
                                    <div class="hyrr-form-group">
                                        <label class="hyrr-form-label" for="ex-end">End Time</label>
                                        <input type="time" class="hyrr-form-input" id="ex-end" value="17:00">
                                    </div>
                                </div>
                                <div class="hyrr-form-group" style="margin-top:6px;">
                                    <label class="hyrr-form-label" for="ex-reason">Reason / Description</label>
                                    <input type="text" class="hyrr-form-input" id="ex-reason" placeholder="e.g. Doctor appointment, Public holiday, Sick leave">
                                </div>
                                <div style="display:flex; justify-content:flex-end; margin-top:8px;">
                                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-add-exception">Add Exception</button>
                                </div>
                            </div>

                            <label class="hyrr-form-label" style="margin-bottom:6px;">Active Exceptions</label>
                            <div id="avail-exceptions-list" style="display:flex; flex-direction:column; gap:6px;">
                                <div style="font-size:0.85rem; color:#64748B;">Loading exceptions...</div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        `;

        this.trapModalFocus(mount);
        mount.querySelector('#btn-modal-close')?.addEventListener('click', () => this.closeModal());

        // Tab Switching
        const tabWh = mount.querySelector('#tab-working-hours');
        const tabEx = mount.querySelector('#tab-exceptions');
        const panelWh = mount.querySelector('#avail-panel-working-hours');
        const panelEx = mount.querySelector('#avail-panel-exceptions');

        tabWh?.addEventListener('click', () => {
            tabWh.classList.add('active');
            tabEx.classList.remove('active');
            panelWh.style.display = 'block';
            panelEx.style.display = 'none';
        });

        tabEx?.addEventListener('click', () => {
            tabEx.classList.add('active');
            tabWh.classList.remove('active');
            panelEx.style.display = 'block';
            panelWh.style.display = 'none';
        });

        // All-day checkbox in exceptions
        const exAlldayCb = mount.querySelector('#ex-allday');
        const exTimesRow = mount.querySelector('#ex-times-row');
        exAlldayCb?.addEventListener('change', () => {
            if (exTimesRow) exTimesRow.style.display = exAlldayCb.checked ? 'none' : 'grid';
        });

        await this.loadWorkingHoursUI(mount);
        await this.loadExceptionsUI(mount);

        // Bind Save Working Hours
        mount.querySelector('#btn-save-working-hours')?.addEventListener('click', async () => {
            await this.saveWorkingHoursUI(mount);
        });

        // Bind Add Exception
        mount.querySelector('#btn-add-exception')?.addEventListener('click', async () => {
            await this.saveExceptionUI(mount);
        });
    }

    async loadWorkingHoursUI(mount) {
        const daysList = mount.querySelector('#wh-days-list');
        const days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

        try {
            const data = await calendarClient.getWorkingHours();
            const tz = data.timezone || 'UTC';
            const tzSelect = mount.querySelector('#wh-timezone');
            if (tzSelect) tzSelect.value = tz;

            const bufBefore = mount.querySelector('#wh-buf-before');
            const bufAfter = mount.querySelector('#wh-buf-after');
            if (bufBefore) bufBefore.value = data.defaultBufferBeforeMinutes || 0;
            if (bufAfter) bufAfter.value = data.defaultBufferAfterMinutes || 0;

            const periods = data.periods || [];

            daysList.innerHTML = days.map(day => {
                const dayPeriods = periods.filter(p => p.dayOfWeek === day);
                const isActive = dayPeriods.length > 0 ? dayPeriods[0].isActive : (day !== 'SATURDAY' && day !== 'SUNDAY');
                const start = dayPeriods.length > 0 && dayPeriods[0].startTime ? dayPeriods[0].startTime.substring(0, 5) : '09:00';
                const end = dayPeriods.length > 0 && dayPeriods[0].endTime ? dayPeriods[0].endTime.substring(0, 5) : '17:00';

                return `
                    <div class="hyrr-avail-day-row" data-day="${day}">
                        <div class="hyrr-avail-day-name">${day.substring(0, 3)}</div>
                        <input type="time" class="hyrr-form-input wh-start-time" value="${start}" ${!isActive ? 'disabled style="opacity:0.5;"' : ''}>
                        <input type="time" class="hyrr-form-input wh-end-time" value="${end}" ${!isActive ? 'disabled style="opacity:0.5;"' : ''}>
                        <label style="display:flex; justify-content:center; align-items:center; cursor:pointer;" title="Enable working day">
                            <input type="checkbox" class="wh-active-cb" ${isActive ? 'checked' : ''}>
                        </label>
                    </div>
                `;
            }).join('');

            daysList.querySelectorAll('.wh-active-cb').forEach(cb => {
                cb.addEventListener('change', (e) => {
                    const row = e.target.closest('.hyrr-avail-day-row');
                    const startInput = row.querySelector('.wh-start-time');
                    const endInput = row.querySelector('.wh-end-time');
                    startInput.disabled = !e.target.checked;
                    endInput.disabled = !e.target.checked;
                    startInput.style.opacity = e.target.checked ? '1' : '0.5';
                    endInput.style.opacity = e.target.checked ? '1' : '0.5';
                });
            });
        } catch (err) {
            daysList.innerHTML = `<div style="color:#DC2626; font-size:0.85rem;">Failed to load schedule: ${this.escapeHtml(err.message || 'Server error')}</div>`;
        }
    }

    async saveWorkingHoursUI(mount) {
        const statusEl = mount.querySelector('#avail-wh-status');
        const tz = mount.querySelector('#wh-timezone')?.value || 'UTC';
        const bufBefore = parseInt(mount.querySelector('#wh-buf-before')?.value || '0', 10);
        const bufAfter = parseInt(mount.querySelector('#wh-buf-after')?.value || '0', 10);
        const rows = mount.querySelectorAll('.hyrr-avail-day-row');

        const periods = [];
        rows.forEach(row => {
            const day = row.getAttribute('data-day');
            const active = row.querySelector('.wh-active-cb')?.checked || false;
            const start = row.querySelector('.wh-start-time')?.value || '09:00';
            const end = row.querySelector('.wh-end-time')?.value || '17:00';

            if (active) {
                periods.push({
                    dayOfWeek: day,
                    startTime: start.length === 5 ? start : start.substring(0, 5),
                    endTime: end.length === 5 ? end : end.substring(0, 5),
                    isActive: true,
                    bufferBeforeMinutes: bufBefore,
                    bufferAfterMinutes: bufAfter
                });
            }
        });

        try {
            await calendarClient.updateWorkingHours({
                timezone: tz,
                defaultBufferBeforeMinutes: bufBefore,
                defaultBufferAfterMinutes: bufAfter,
                periods
            });

            if (statusEl) {
                statusEl.style.display = 'block';
                statusEl.style.background = '#ECFDF5';
                statusEl.style.color = '#065F46';
                statusEl.textContent = 'Working hours successfully saved!';
                setTimeout(() => { statusEl.style.display = 'none'; }, 3000);
            }
        } catch (err) {
            if (statusEl) {
                statusEl.style.display = 'block';
                statusEl.style.background = '#FEF2F2';
                statusEl.style.color = '#991B1B';
                statusEl.textContent = 'Failed to save: ' + (err.message || 'Server error');
            }
        }
    }

    async loadExceptionsUI(mount) {
        const listEl = mount.querySelector('#avail-exceptions-list');
        try {
            const list = await calendarClient.getExceptions();
            if (!list || list.length === 0) {
                listEl.innerHTML = `<div style="font-size:0.85rem; color:#64748B; padding:6px 0;">No exceptions or time-off registered.</div>`;
                return;
            }

            listEl.innerHTML = list.map(ex => {
                const isAvail = ex.isAvailable;
                const badge = isAvail
                    ? `<span style="background:#ECFDF5; color:#065F46; padding:2px 6px; border-radius:4px; font-size:0.75rem; font-weight:600;">Available</span>`
                    : `<span style="background:#FEF2F2; color:#991B1B; padding:2px 6px; border-radius:4px; font-size:0.75rem; font-weight:600;">Out of Office</span>`;
                const timeStr = ex.isAllDay ? 'All Day' : `${ex.startTime || ''} - ${ex.endTime || ''}`;

                return `
                    <div style="display:flex; justify-content:space-between; align-items:center; padding:8px 12px; background:#FFFFFF; border:1px solid #E2E8F0; border-radius:6px;">
                        <div>
                            <div style="font-weight:600; font-size:0.85rem; color:#0F172A; display:flex; gap:8px; align-items:center;">
                                ${ex.exceptionDate} ${badge}
                            </div>
                            <div style="font-size:0.78rem; color:#64748B; margin-top:2px;">
                                ${timeStr} ${ex.reason ? `• ${this.escapeHtml(ex.reason)}` : ''}
                            </div>
                        </div>
                        <button type="button" class="hyrr-cal-btn hyrr-cal-btn-secondary" data-del-ex-id="${ex.id}" style="padding:4px 8px; font-size:0.75rem; color:#DC2626;">
                            Delete
                        </button>
                    </div>
                `;
            }).join('');

            listEl.querySelectorAll('[data-del-ex-id]').forEach(btn => {
                btn.addEventListener('click', async (e) => {
                    const exId = e.currentTarget.getAttribute('data-del-ex-id');
                    if (confirm('Delete this availability exception?')) {
                        try {
                            await calendarClient.deleteException(exId);
                            await this.loadExceptionsUI(mount);
                        } catch (err) {
                            alert('Failed to delete exception: ' + (err.message || 'Server error'));
                        }
                    }
                });
            });
        } catch (err) {
            listEl.innerHTML = `<div style="color:#DC2626; font-size:0.85rem;">Failed to load exceptions: ${this.escapeHtml(err.message || 'Server error')}</div>`;
        }
    }

    async saveExceptionUI(mount) {
        const statusEl = mount.querySelector('#avail-ex-status');
        const date = mount.querySelector('#ex-date')?.value;
        const isAvail = mount.querySelector('#ex-type')?.value === 'true';
        const isAllDay = mount.querySelector('#ex-allday')?.checked || false;
        const start = mount.querySelector('#ex-start')?.value;
        const end = mount.querySelector('#ex-end')?.value;
        const reason = mount.querySelector('#ex-reason')?.value?.trim();

        if (!date) {
            alert('Please select a date for the exception.');
            return;
        }

        const payload = {
            exceptionDate: date,
            isAvailable: isAvail,
            isAllDay,
            reason: reason || null
        };
        if (!isAllDay) {
            payload.startTime = start;
            payload.endTime = end;
        }

        try {
            await calendarClient.createException(payload);
            mount.querySelector('#ex-reason').value = '';
            await this.loadExceptionsUI(mount);

            if (statusEl) {
                statusEl.style.display = 'block';
                statusEl.style.background = '#ECFDF5';
                statusEl.style.color = '#065F46';
                statusEl.textContent = 'Availability exception added!';
                setTimeout(() => { statusEl.style.display = 'none'; }, 3000);
            }
        } catch (err) {
            if (statusEl) {
                statusEl.style.display = 'block';
                statusEl.style.background = '#FEF2F2';
                statusEl.style.color = '#991B1B';
                statusEl.textContent = 'Failed to add exception: ' + (err.message || 'Server error');
            }
        }
    }

    closeModal() {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (mount) mount.innerHTML = '';
    }

    trapModalFocus(mount) {
        const focusable = mount.querySelectorAll('button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])');
        if (focusable.length > 0) focusable[0].focus();
    }

    // =========================================================================
    // UTILITY HELPERS
    // =========================================================================
    getTypeClass(eventType) {
        if (!eventType) return 'interview';
        const t = eventType.toUpperCase();
        if (t.includes('INTERVIEW')) return 'interview';
        if (t.includes('SCREENING')) return 'screening';
        if (t.includes('MEETING')) return 'meeting';
        if (t.includes('DEADLINE')) return 'deadline';
        if (t.includes('REVIEW')) return 'review';
        return 'interview';
    }

    formatShortTime(iso) {
        if (!iso) return '';
        try {
            const d = new Date(iso);
            return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
        } catch (e) {
            return '';
        }
    }

    formatDateTime(iso) {
        if (!iso) return '';
        try {
            const d = new Date(iso);
            return d.toLocaleString([], {
                month: 'short', day: 'numeric',
                hour: '2-digit', minute: '2-digit'
            });
        } catch (e) {
            return iso;
        }
    }

    formatDateForInput(date) {
        const y = date.getFullYear();
        const m = String(date.getMonth() + 1).padStart(2, '0');
        const d = String(date.getDate()).padStart(2, '0');
        const h = String(date.getHours()).padStart(2, '0');
        const min = String(date.getMinutes()).padStart(2, '0');
        return `${y}-${m}-${d}T${h}:${min}`;
    }

    async openTimezoneModal() {
        const mount = this.container.querySelector('#hyrr-cal-modal-mount');
        if (!mount) return;

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true">
                <div class="hyrr-modal-card" style="max-width: 650px;">
                    <div class="hyrr-modal-header">
                        <h2 class="hyrr-modal-title">Time Zone Preferences & Conversion</h2>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close">×</button>
                    </div>
                    <div class="hyrr-modal-body" style="max-height: 75vh; overflow-y: auto;">
                        <div style="text-align: center; padding: 24px; color: #64748B;">Loading timezone information...</div>
                    </div>
                </div>
            </div>
        `;

        mount.querySelector('#btn-modal-close').addEventListener('click', () => this.closeModal());
        mount.querySelector('#hyrr-modal-backdrop').addEventListener('click', (ev) => {
            if (ev.target.id === 'hyrr-modal-backdrop') this.closeModal();
        });

        try {
            const [currentTz, supported] = await Promise.all([
                calendarClient.getUserTimezone(),
                calendarClient.getSupportedTimezones()
            ]);

            const currentZoneId = currentTz?.timezone || 'UTC';
            const offset = currentTz?.currentOffset || '+00:00';
            const isDst = !!currentTz?.inDaylightSavings;
            const localTimeStr = currentTz?.currentLocalTime ? this.formatDateTime(currentTz.currentLocalTime) : new Date().toLocaleString();

            const supportedList = Array.isArray(supported) ? supported : [];
            const optionsHtml = supportedList.map(t => {
                const isSel = t.id === currentZoneId;
                return `<option value="${this.escapeHtml(t.id)}" ${isSel ? 'selected' : ''}>${this.escapeHtml(t.displayName || t.id)}</option>`;
            }).join('');

            const modalBody = mount.querySelector('.hyrr-modal-body');
            modalBody.innerHTML = `
                <div class="hyrr-tz-banner">
                    <div>
                        <div style="font-size: 0.8rem; font-weight: 700; color: #64748B; text-transform: uppercase;">Current Effective Timezone</div>
                        <div style="font-size: 1.1rem; font-weight: 700; color: #0F172A; margin-top: 2px;">
                            ${this.escapeHtml(currentTz?.displayName || currentZoneId)}
                        </div>
                    </div>
                    <div style="text-align: right;">
                        <div class="hyrr-tz-time-now">${this.escapeHtml(localTimeStr)}</div>
                        <div style="margin-top: 4px;">
                            ${isDst ? '<span class="hyrr-tz-dst-badge">☀️ Daylight Saving Active</span>' : '<span style="font-size:0.75rem; color:#64748B;">Standard Time</span>'}
                        </div>
                    </div>
                </div>

                <div style="background: #F1F5F9; border-radius: 6px; padding: 12px 14px; margin-bottom: 16px; font-size: 0.82rem; color: #475569; line-height: 1.45;">
                    💡 <strong>Consistent Absolute Time:</strong> Changing your preferred display time zone adjusts how calendar dates and times appear for you. The underlying meeting instants (UTC) remain fixed and absolute across all participants worldwide.
                </div>

                <form id="hyrr-form-update-tz" style="margin-bottom: 24px;">
                    <div class="hyrr-form-group">
                        <label for="select-tz-pref" class="hyrr-form-label">Select Preferred Display Time Zone</label>
                        <select class="hyrr-form-select" id="select-tz-pref" required>
                            ${optionsHtml}
                        </select>
                    </div>
                    <button type="submit" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-save-tz">
                        Save Timezone Preference
                    </button>
                    <span id="tz-save-status" style="margin-left: 12px; font-size: 0.85rem; font-weight: 600;"></span>
                </form>

                <div class="hyrr-tz-converter-box">
                    <div class="hyrr-tz-converter-title">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 17l6-6-6-6"/><path d="M12 19h8"/></svg>
                        Time Zone & DST Converter Tool
                    </div>
                    <p style="font-size: 0.8rem; color: #64748B; margin-bottom: 12px;">Convert any meeting date & time across international zones with daylight-saving transition gap/overlap detection.</p>
                    <div class="hyrr-form-row">
                        <div class="hyrr-form-group">
                            <label class="hyrr-form-label">Source Zone</label>
                            <select class="hyrr-form-select" id="conv-src-tz">
                                ${optionsHtml}
                            </select>
                        </div>
                        <div class="hyrr-form-group">
                            <label class="hyrr-form-label">Target Zone</label>
                            <select class="hyrr-form-select" id="conv-tgt-tz">
                                ${supportedList.map(t => `<option value="${this.escapeHtml(t.id)}" ${t.id === 'America/New_York' ? 'selected' : ''}>${this.escapeHtml(t.displayName || t.id)}</option>`).join('')}
                            </select>
                        </div>
                    </div>
                    <div class="hyrr-form-group">
                        <label class="hyrr-form-label">Local Date & Time</label>
                        <input type="datetime-local" class="hyrr-form-input" id="conv-datetime" value="${this.formatDateForInput(new Date())}">
                    </div>
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-run-conversion">
                        Calculate Converted Time
                    </button>
                    <div id="conv-result-mount" style="display: none; margin-top: 12px;"></div>
                </div>
            `;

            const form = modalBody.querySelector('#hyrr-form-update-tz');
            const saveStatus = modalBody.querySelector('#tz-save-status');
            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                const newTz = modalBody.querySelector('#select-tz-pref').value;
                const saveBtn = modalBody.querySelector('#btn-save-tz');
                saveBtn.disabled = true;
                saveStatus.textContent = 'Saving...';
                saveStatus.style.color = '#2563EB';

                try {
                    await calendarClient.updateUserTimezone(newTz);
                    saveStatus.textContent = '✓ Saved successfully!';
                    saveStatus.style.color = '#166534';
                    await this.loadEvents();
                } catch (err) {
                    saveStatus.textContent = '✗ Error: ' + (err.message || 'Failed to update');
                    saveStatus.style.color = '#DC2626';
                } finally {
                    saveBtn.disabled = false;
                }
            });

            const convBtn = modalBody.querySelector('#btn-run-conversion');
            const convResult = modalBody.querySelector('#conv-result-mount');
            convBtn.addEventListener('click', async () => {
                const srcTz = modalBody.querySelector('#conv-src-tz').value;
                const tgtTz = modalBody.querySelector('#conv-tgt-tz').value;
                const dt = modalBody.querySelector('#conv-datetime').value;

                if (!dt) {
                    alert('Please select date and time.');
                    return;
                }

                convBtn.disabled = true;
                convBtn.textContent = 'Calculating...';

                try {
                    const res = await calendarClient.convertTimezone({
                        sourceTimezone: srcTz,
                        targetTimezone: tgtTz,
                        dateTime: dt.length === 16 ? dt + ':00' : dt
                    });

                    convResult.style.display = 'block';
                    convResult.innerHTML = `
                        <div class="hyrr-tz-result-pill">
                            <div style="display:flex; justify-content:space-between; margin-bottom: 6px;">
                                <span><strong>Source:</strong> ${this.escapeHtml(res.sourceDateTime)} (${this.escapeHtml(res.sourceTimezone)})</span>
                                <span>➡️</span>
                                <span><strong>Target:</strong> <span style="color:#2563EB; font-weight:700;">${this.escapeHtml(res.targetDateTime)}</span> (${this.escapeHtml(res.targetTimezone)})</span>
                            </div>
                            <div style="font-size: 0.78rem; color: #64748B;">
                                <strong>Absolute Instant (UTC):</strong> ${this.escapeHtml(res.instant || '')}
                            </div>
                            ${res.dstTransitionDetected ? `
                                <div style="margin-top: 6px; padding: 6px 10px; background: #FEF3C7; color: #B45309; border-radius: 4px; font-size: 0.78rem; font-weight: 600;">
                                    ⚠️ Daylight-Saving Transition Detected: ${this.escapeHtml(res.transitionNote || '')}
                                </div>
                            ` : ''}
                        </div>
                    `;
                } catch (err) {
                    convResult.style.display = 'block';
                    convResult.innerHTML = `<div style="color:#DC2626; font-size:0.85rem; font-weight:600;">Conversion error: ${this.escapeHtml(err.message || 'Failed to convert')}</div>`;
                } finally {
                    convBtn.disabled = false;
                    convBtn.textContent = 'Calculate Converted Time';
                }
            });

        } catch (err) {
            const modalBody = mount.querySelector('.hyrr-modal-body');
            modalBody.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load timezone information: ${this.escapeHtml(err.message || 'Network error')}</div>`;
        }
    }

    async checkSyncConflictsBadge() {
        try {
            const badge = this.container.querySelector('#hyrr-cal-conflict-badge');
            if (!badge) return;
            const summary = await calendarClient.getConflictSummary();
            if (summary && summary.unresolvedCount > 0) {
                badge.textContent = summary.unresolvedCount;
                badge.style.display = 'inline-block';
                badge.title = `${summary.unresolvedCount} external synchronization conflict(s) require review`;
            } else {
                badge.style.display = 'none';
            }
        } catch (e) {
            // Ignore badge fetch error silently
        }
    }

    async openSyncProvidersModal() {
        const mount = this.container.querySelector('#hyrr-cal-modal-mount');
        if (!mount) return;

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="hyrr-modal-backdrop" role="dialog" aria-modal="true">
                <div class="hyrr-modal-card" style="max-width: 840px;">
                    <div class="hyrr-modal-header">
                        <div style="display:flex; align-items:center; gap:10px;">
                            <h2 class="hyrr-modal-title" style="margin:0;">External Calendar Sync & Conflict Reconciliation</h2>
                            <span id="modal-conflict-pill" style="display:none; background:#DC2626; color:white; font-size:0.75rem; font-weight:700; border-radius:12px; padding:2px 8px;"></span>
                        </div>
                        <button type="button" class="hyrr-modal-close" id="btn-modal-close">×</button>
                    </div>
                    <div class="hyrr-modal-body" style="max-height: 80vh; overflow-y: auto;">
                        <div style="text-align: center; padding: 24px; color: #64748B;">Loading integrations and conflict status...</div>
                    </div>
                </div>
            </div>
        `;

        mount.querySelector('#btn-modal-close').addEventListener('click', () => this.closeModal());
        mount.querySelector('#hyrr-modal-backdrop').addEventListener('click', (ev) => {
            if (ev.target.id === 'hyrr-modal-backdrop') this.closeModal();
        });

        try {
            const [connections, history, conflictSummary, conflictsData] = await Promise.all([
                calendarClient.getConnections(),
                calendarClient.getUserSyncHistory(),
                calendarClient.getConflictSummary().catch(() => ({ totalConflicts: 0, unresolvedCount: 0 })),
                calendarClient.getConflicts('PENDING', 0, 20).catch(() => ({ content: [] }))
            ]);

            const connList = Array.isArray(connections) ? connections : [];
            const googleConn = connList.find(c => c.provider === 'GOOGLE');
            const msConn = connList.find(c => c.provider === 'MICROSOFT');
            const conflictsList = (conflictsData && Array.isArray(conflictsData.content)) ? conflictsData.content : [];

            const modalBody = mount.querySelector('.hyrr-modal-body');
            const conflictPill = mount.querySelector('#modal-conflict-pill');
            if (conflictPill && conflictSummary && conflictSummary.unresolvedCount > 0) {
                conflictPill.textContent = `${conflictSummary.unresolvedCount} Conflict${conflictSummary.unresolvedCount > 1 ? 's' : ''}`;
                conflictPill.style.display = 'inline-block';
            }

            const renderCard = (provider, conn, icon, title, desc) => {
                const isConn = conn && conn.status === 'CONNECTED';
                const statusClass = isConn ? 'connected' : (conn ? conn.status.toLowerCase() : 'disconnected');
                const statusText = isConn ? 'Connected' : (conn ? conn.status : 'Not Connected');

                return `
                    <div class="hyrr-provider-card" id="card-${provider.toLowerCase()}">
                        <div>
                            <div class="hyrr-provider-card-header">
                                <div class="hyrr-provider-title-wrap">
                                    <div class="hyrr-provider-icon">${icon}</div>
                                    <div>
                                        <div class="hyrr-provider-title">${title}</div>
                                        <div style="font-size: 0.75rem; color: #64748B;">${desc}</div>
                                    </div>
                                </div>
                                <span class="hyrr-provider-status ${statusClass}">${statusText}</span>
                            </div>

                            <div class="hyrr-provider-body">
                                ${isConn ? `
                                    <div class="hyrr-provider-meta-row">
                                        <span class="hyrr-provider-meta-label">Account:</span>
                                        <span class="hyrr-provider-meta-val">${this.escapeHtml(conn.providerAccountId || 'Active Account')}</span>
                                    </div>
                                    <div class="hyrr-provider-meta-row">
                                        <span class="hyrr-provider-meta-label">Selected Calendar:</span>
                                        <span class="hyrr-provider-meta-val">${this.escapeHtml(conn.selectedCalendarName || conn.selectedCalendarId || 'Primary')}</span>
                                    </div>
                                    <div class="hyrr-provider-meta-row">
                                        <span class="hyrr-provider-meta-label">Last Synced:</span>
                                        <span class="hyrr-provider-meta-val">${conn.lastSyncedAt ? this.formatDateTime(conn.lastSyncedAt) : 'Never'}</span>
                                    </div>
                                    ${conn.lastSyncError ? `
                                        <div style="color:#DC2626; font-size:0.75rem; margin-top:4px;">Error: ${this.escapeHtml(conn.lastSyncError)}</div>
                                    ` : ''}
                                ` : `
                                    <p style="font-size:0.8rem; color:#64748B; margin: 8px 0;">Connect your ${title} account to automatically synchronize recruitment interviews and scheduled meetings.</p>
                                `}
                            </div>
                        </div>

                        <div class="hyrr-provider-actions">
                            ${isConn ? `
                                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary btn-sync-now" data-conn-id="${conn.id}" style="font-size:0.8rem; padding: 6px 12px;">
                                    Sync Now
                                </button>
                                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline btn-disconnect" data-conn-id="${conn.id}" style="font-size:0.8rem; padding: 6px 12px; color:#DC2626; border-color:#FECACA;">
                                    Disconnect
                                </button>
                            ` : `
                                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary btn-connect" data-provider="${provider}" style="font-size:0.8rem; padding: 6px 14px;">
                                    Connect with ${title}
                                </button>
                            `}
                        </div>
                    </div>
                `;
            };

            const historyList = Array.isArray(history) ? history : [];
            const historyRows = historyList.length === 0
                ? '<tr><td colspan="6" style="text-align:center; color:#64748B; padding:16px;">No synchronization events recorded yet.</td></tr>'
                : historyList.map(h => {
                    const statusColor = h.status === 'SUCCESS' ? '#166534' : (h.status === 'PARTIAL' ? '#854D0E' : '#DC2626');
                    const statusBg = h.status === 'SUCCESS' ? '#DCFCE7' : (h.status === 'PARTIAL' ? '#FEF9C3' : '#FEE2E2');
                    return `
                        <tr>
                            <td>${h.startedAt ? this.formatDateTime(h.startedAt) : '—'}</td>
                            <td><strong>${this.escapeHtml(h.provider || 'CALENDAR')}</strong></td>
                            <td>${this.escapeHtml(h.direction || 'OUTBOUND')}</td>
                            <td><span style="background:${statusBg}; color:${statusColor}; font-weight:700; padding:2px 6px; border-radius:4px; font-size:0.7rem;">${this.escapeHtml(h.status)}</span></td>
                            <td>${h.eventsSynced} synced</td>
                            <td style="color:${h.eventsFailed > 0 ? '#DC2626' : '#64748B'};">${h.eventsFailed > 0 ? h.eventsFailed + ' failed' : '0'}</td>
                        </tr>
                    `;
                }).join('');

            const renderConflictsSection = () => {
                if (conflictsList.length === 0) {
                    return `
                        <div style="background:#F0FDF4; border:1px solid #BBF7D0; border-radius:8px; padding:12px 16px; margin-bottom:20px; display:flex; align-items:center; gap:10px;">
                            <span style="font-size:1.2rem;">✓</span>
                            <div style="font-size:0.82rem; color:#166534;">
                                <strong>All Calendars Synchronized:</strong> No external sync conflicts detected. HirrApp recruitment records and external provider events are in sync.
                            </div>
                        </div>
                    `;
                }

                const items = conflictsList.map(c => `
                    <div style="background:#FFFBEB; border:1px solid #FCD34D; border-radius:8px; padding:14px; margin-bottom:12px;">
                        <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:8px;">
                            <div>
                                <span style="background:#F59E0B; color:#FFFFFF; font-size:0.7rem; font-weight:700; padding:2px 8px; border-radius:10px; text-transform:uppercase;">
                                    ${this.escapeHtml(c.conflictType || 'CONFLICT')}
                                </span>
                                <strong style="font-size:0.9rem; color:#0F172A; margin-left:8px;">${this.escapeHtml(c.eventTitle || 'Event #' + c.internalEventId)}</strong>
                                <span style="font-size:0.75rem; color:#64748B; margin-left:6px;">(${this.escapeHtml(c.provider || 'PROVIDER')})</span>
                            </div>
                            <span style="font-size:0.75rem; color:#78350F;">Detected: ${this.formatDateTime(c.detectedAt)}</span>
                        </div>

                        <div style="font-size:0.8rem; color:#92400E; margin-bottom:10px;">
                            ${c.conflictingFields ? `<div><strong>Conflicting fields:</strong> ${this.escapeHtml(c.conflictingFields)}</div>` : ''}
                            ${c.localSnapshot ? `<div style="font-family:monospace; font-size:0.75rem; color:#475569; margin-top:4px;">HirrApp: ${this.escapeHtml(c.localSnapshot)}</div>` : ''}
                            ${c.externalSnapshot ? `<div style="font-family:monospace; font-size:0.75rem; color:#475569;">External: ${this.escapeHtml(c.externalSnapshot)}</div>` : ''}
                        </div>

                        <div style="display:flex; gap:8px; flex-wrap:wrap;">
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary btn-resolve-conflict" data-conflict-id="${c.id}" data-strategy="KEEP_HIRRAPP" style="font-size:0.75rem; padding:5px 10px;">
                                Keep HirrApp (Authoritative)
                            </button>
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline btn-resolve-conflict" data-conflict-id="${c.id}" data-strategy="APPLY_EXTERNAL" style="font-size:0.75rem; padding:5px 10px; color:#1E40AF; border-color:#93C5FD;">
                                Apply External Change
                            </button>
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline btn-resolve-conflict" data-conflict-id="${c.id}" data-strategy="DISCARD_EXTERNAL" style="font-size:0.75rem; padding:5px 10px; color:#B45309; border-color:#FDE68A;">
                                Discard External
                            </button>
                        </div>
                    </div>
                `).join('');

                return `
                    <div style="margin-bottom:20px;">
                        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                            <h3 style="font-size:0.95rem; font-weight:700; color:#B45309; margin:0;">
                                ⚠️ Unresolved Synchronization Conflicts (${conflictsList.length})
                            </h3>
                            <span style="font-size:0.75rem; color:#64748B;">Recruitment rules require explicit resolution to prevent accidental overwrites</span>
                        </div>
                        ${items}
                    </div>
                `;
            };

            modalBody.innerHTML = `
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:16px;">
                    <div style="font-size:0.85rem; color:#475569;">
                        Keep internal recruitment interviews synchronized with external Google & Microsoft 365 calendars.
                    </div>
                    <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline" id="btn-retry-failed-sync" style="font-size:0.8rem; padding:6px 12px;">
                        ↻ Retry Eligible Failed Syncs
                    </button>
                </div>

                ${renderConflictsSection()}

                <div class="hyrr-provider-grid">
                    ${renderCard('GOOGLE', googleConn, '📅', 'Google Calendar', 'Google Workspace & Gmail Calendar')}
                    ${renderCard('MICROSOFT', msConn, '💼', 'Microsoft Outlook', 'Outlook & Microsoft 365 Graph Calendar')}
                </div>

                <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:14px; margin-bottom:20px;">
                    <div style="font-size:0.88rem; font-weight:700; color:#0F172A; margin-bottom:6px;">
                        Synchronization & Privacy Guard
                    </div>
                    <ul style="font-size:0.8rem; color:#475569; margin:0; padding-left:18px; line-height:1.45;">
                        <li><strong>Safe Event Mapping:</strong> HirrApp recruitment events and interviews are synchronized to your external calendar without leaking private candidate evaluation notes.</li>
                        <li><strong>Conflict Protection:</strong> External modifications that conflict with recruitment interviews are isolated for review instead of silently corrupting hiring schedules.</li>
                        <li><strong>Exponential Backoff:</strong> Transient provider failures automatically retry with exponential backoff and jitter.</li>
                        <li><strong>Token Protection:</strong> OAuth credentials and refresh tokens are encrypted at rest and never exposed to client browsers.</li>
                    </ul>
                </div>

                <div>
                    <h3 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin-bottom:8px;">Recent Synchronization History</h3>
                    <div style="overflow-x:auto;">
                        <table class="hyrr-history-table">
                            <thead>
                                <tr>
                                    <th>Executed At</th>
                                    <th>Provider</th>
                                    <th>Direction</th>
                                    <th>Status</th>
                                    <th>Synced</th>
                                    <th>Failed</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${historyRows}
                            </tbody>
                        </table>
                    </div>
                </div>
            `;

            modalBody.querySelectorAll('.btn-connect').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const provider = btn.dataset.provider;
                    btn.disabled = true;
                    btn.textContent = 'Redirecting...';
                    try {
                        const res = await calendarClient.initiateOAuthConnect(provider);
                        if (res && res.authorizationUrl) {
                            window.location.href = res.authorizationUrl;
                        } else {
                            alert('Unable to generate authorization URL. Ensure provider credentials are configured.');
                            btn.disabled = false;
                            btn.textContent = 'Connect';
                        }
                    } catch (e) {
                        alert('Connection error: ' + (e.message || 'Failed'));
                        btn.disabled = false;
                        btn.textContent = 'Connect';
                    }
                });
            });

            modalBody.querySelectorAll('.btn-disconnect').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const connId = btn.dataset.connId;
                    if (!confirm('Are you sure you want to disconnect this calendar provider?')) return;
                    btn.disabled = true;
                    btn.textContent = 'Disconnecting...';
                    try {
                        await calendarClient.disconnect(connId);
                        this.openSyncProvidersModal();
                        this.checkSyncConflictsBadge();
                    } catch (e) {
                        alert('Failed to disconnect: ' + (e.message || 'Error'));
                        btn.disabled = false;
                    }
                });
            });

            modalBody.querySelectorAll('.btn-sync-now').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const connId = btn.dataset.connId;
                    btn.disabled = true;
                    btn.textContent = 'Syncing...';
                    try {
                        const res = await calendarClient.triggerSync(connId);
                        alert(`Sync completed! Synced: ${res.eventsSynced || 0}, Failed: ${res.eventsFailed || 0}`);
                        this.openSyncProvidersModal();
                        this.checkSyncConflictsBadge();
                        this.loadEvents();
                    } catch (e) {
                        alert('Sync failed: ' + (e.message || 'Error'));
                        btn.disabled = false;
                        btn.textContent = 'Sync Now';
                    }
                });
            });

            const retryFailedBtn = modalBody.querySelector('#btn-retry-failed-sync');
            if (retryFailedBtn) {
                retryFailedBtn.addEventListener('click', async () => {
                    retryFailedBtn.disabled = true;
                    retryFailedBtn.textContent = 'Retrying...';
                    try {
                        const res = await calendarClient.retryFailedSyncs();
                        alert(`Retry Batch Finished!\nEligible for retry: ${res.retriedCount}\nSuccessfully reconciled: ${res.succeededCount}\nStill failing: ${res.failedCount}`);
                        this.openSyncProvidersModal();
                        this.checkSyncConflictsBadge();
                    } catch (e) {
                        alert('Retry failed: ' + (e.message || 'Error'));
                        retryFailedBtn.disabled = false;
                        retryFailedBtn.textContent = '↻ Retry Eligible Failed Syncs';
                    }
                });
            }

            modalBody.querySelectorAll('.btn-resolve-conflict').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const conflictId = btn.dataset.conflictId;
                    const strategy = btn.dataset.strategy;
                    const strategyNames = {
                        'KEEP_HIRRAPP': 'Keep HirrApp (Authoritative internal data will overwrite external provider)',
                        'APPLY_EXTERNAL': 'Apply External (External provider changes will update HirrApp event)',
                        'DISCARD_EXTERNAL': 'Discard External (External modification will be dismissed)'
                    };
                    if (!confirm(`Are you sure you want to resolve this conflict with:\n"${strategyNames[strategy] || strategy}"?`)) {
                        return;
                    }
                    btn.disabled = true;
                    btn.textContent = 'Resolving...';
                    try {
                        await calendarClient.resolveConflict(conflictId, strategy);
                        alert('Conflict resolved successfully!');
                        this.openSyncProvidersModal();
                        this.checkSyncConflictsBadge();
                        this.loadEvents();
                    } catch (e) {
                        alert('Failed to resolve conflict: ' + (e.message || 'Error'));
                        btn.disabled = false;
                    }
                });
            });

            this.checkSyncConflictsBadge();

        } catch (err) {
            const modalBody = mount.querySelector('.hyrr-modal-body');
            modalBody.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load calendar integrations: ${this.escapeHtml(err.message || 'Network error')}</div>`;
        }
    }

    async openNotificationsRemindersModal() {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="notif-modal-backdrop">
                <div class="hyrr-modal-content hyrr-modal-lg" role="dialog" aria-modal="true" aria-labelledby="notif-modal-title">
                    <div class="hyrr-modal-header">
                        <div class="hyrr-modal-title-wrap">
                            <h2 class="hyrr-modal-title" id="notif-modal-title">Calendar Notifications & Reminders</h2>
                            <p class="hyrr-modal-subtitle">Configure email and in-app reminder schedules, event alerts, and inspect pending deliveries.</p>
                        </div>
                        <button type="button" class="hyrr-modal-close" id="btn-close-notif-modal" aria-label="Close modal">&times;</button>
                    </div>
                    <div class="hyrr-modal-body">
                        <div style="text-align:center; padding: 30px; color: #64748B;">Loading preferences and reminder queue...</div>
                    </div>
                </div>
            </div>
        `;

        mount.querySelector('#btn-close-notif-modal').addEventListener('click', () => this.closeModal());
        mount.querySelector('#notif-modal-backdrop').addEventListener('click', (e) => {
            if (e.target.id === 'notif-modal-backdrop') this.closeModal();
        });

        try {
            const [prefs, remindersRes] = await Promise.all([
                calendarClient.getNotificationPreferences(),
                calendarClient.getReminders(0, 15)
            ]);

            const modalBody = mount.querySelector('.hyrr-modal-body');
            const reminders = (remindersRes && remindersRes.content) ? remindersRes.content : [];

            modalBody.innerHTML = `
                <div class="hyrr-notif-modal-container">
                    <!-- Preference Section -->
                    <div class="hyrr-settings-card" style="margin-bottom: 24px; padding: 18px; background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px;">
                        <h3 style="font-size: 1rem; font-weight: 700; color: #1E293B; margin-bottom: 14px;">Notification & Alert Preferences</h3>
                        <div style="display: flex; flex-direction: column; gap: 12px;">
                            <label style="display: flex; align-items: center; justify-content: space-between; cursor: pointer;">
                                <div>
                                    <span style="font-weight: 600; color: #1E293B; font-size: 0.9rem;">Calendar Event Updates</span>
                                    <p style="font-size: 0.78rem; color: #64748B; margin: 2px 0 0;">Receive notifications when events or interviews are created, updated, rescheduled, or cancelled.</p>
                                </div>
                                <input type="checkbox" id="pref-events-enabled" ${prefs.calendarEventNotificationsEnabled ? 'checked' : ''} style="width: 18px; height: 18px; accent-color: #2563EB;">
                            </label>
                            <label style="display: flex; align-items: center; justify-content: space-between; cursor: pointer;">
                                <div>
                                    <span style="font-weight: 600; color: #1E293B; font-size: 0.9rem;">Upcoming Event Reminders</span>
                                    <p style="font-size: 0.78rem; color: #64748B; margin: 2px 0 0;">Receive automated background alerts prior to upcoming interviews and meetings.</p>
                                </div>
                                <input type="checkbox" id="pref-reminders-enabled" ${prefs.calendarReminderNotificationsEnabled ? 'checked' : ''} style="width: 18px; height: 18px; accent-color: #2563EB;">
                            </label>
                            <div style="display: flex; align-items: center; justify-content: space-between; margin-top: 6px;">
                                <div>
                                    <span style="font-weight: 600; color: #1E293B; font-size: 0.9rem;">Default Reminder Lead Time</span>
                                    <p style="font-size: 0.78rem; color: #64748B; margin: 2px 0 0;">How far in advance reminders should be delivered.</p>
                                </div>
                                <select id="pref-lead-time" class="hyrr-cal-select" style="width: 180px; font-size: 0.85rem;">
                                    <option value="5" ${prefs.calendarReminderLeadTimeMinutes === 5 ? 'selected' : ''}>5 minutes before</option>
                                    <option value="15" ${prefs.calendarReminderLeadTimeMinutes === 15 ? 'selected' : ''}>15 minutes before</option>
                                    <option value="30" ${prefs.calendarReminderLeadTimeMinutes === 30 ? 'selected' : ''}>30 minutes before</option>
                                    <option value="60" ${prefs.calendarReminderLeadTimeMinutes === 60 ? 'selected' : ''}>1 hour before</option>
                                    <option value="120" ${prefs.calendarReminderLeadTimeMinutes === 120 ? 'selected' : ''}>2 hours before</option>
                                    <option value="1440" ${prefs.calendarReminderLeadTimeMinutes === 1440 ? 'selected' : ''}>24 hours before</option>
                                </select>
                            </div>
                        </div>
                        <div style="margin-top: 16px; display: flex; justify-content: flex-end;">
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-save-notif-prefs">Save Preferences</button>
                        </div>
                        <div id="notif-pref-toast" style="display:none; margin-top: 10px; padding: 8px 12px; border-radius: 6px; font-size: 0.82rem; font-weight: 600;"></div>
                    </div>

                    <!-- Reminder Queue Section -->
                    <div>
                        <h3 style="font-size: 1rem; font-weight: 700; color: #1E293B; margin-bottom: 12px;">Active & Recent Reminders</h3>
                        ${reminders.length === 0 ? `
                            <div style="padding: 24px; text-align: center; color: #64748B; background: #F8FAFC; border-radius: 8px; border: 1px dashed #CBD5E1;">
                                No active reminders found in your schedule.
                            </div>
                        ` : `
                            <div style="overflow-x: auto; border: 1px solid #E2E8F0; border-radius: 8px;">
                                <table style="width: 100%; border-collapse: collapse; font-size: 0.85rem;">
                                    <thead>
                                        <tr style="background: #F8FAFC; text-align: left; border-bottom: 1px solid #E2E8F0;">
                                            <th style="padding: 10px 14px; font-weight: 600; color: #475569;">Event / Topic</th>
                                            <th style="padding: 10px 14px; font-weight: 600; color: #475569;">Remind At</th>
                                            <th style="padding: 10px 14px; font-weight: 600; color: #475569;">Channel</th>
                                            <th style="padding: 10px 14px; font-weight: 600; color: #475569;">Status</th>
                                            <th style="padding: 10px 14px; font-weight: 600; color: #475569; text-align: right;">Action</th>
                                        </tr>
                                    </thead>
                                    <tbody id="reminders-table-body">
                                        ${reminders.map(r => `
                                            <tr style="border-bottom: 1px solid #F1F5F9;">
                                                <td style="padding: 10px 14px; font-weight: 600; color: #1E293B;">${this.escapeHtml(r.eventTitle || 'Interview / Event')}</td>
                                                <td style="padding: 10px 14px; color: #64748B;">${this.escapeHtml(r.remindAt || '')}</td>
                                                <td style="padding: 10px 14px;"><span class="hyrr-reminder-badge">${this.escapeHtml(r.channel || 'BOTH')}</span></td>
                                                <td style="padding: 10px 14px;"><span class="hyrr-reminder-status ${r.status ? r.status.toLowerCase() : ''}">${this.escapeHtml(r.status || '')}</span></td>
                                                <td style="padding: 10px 14px; text-align: right;">
                                                    ${r.status === 'PENDING' ? `
                                                        <button type="button" class="hyrr-cal-btn hyrr-cal-btn-outline btn-cancel-rem" data-id="${r.id}" style="padding: 3px 8px; font-size: 0.75rem; color: #DC2626;">Cancel</button>
                                                    ` : '<span style="color: #94A3B8; font-size: 0.75rem;">—</span>'}
                                                </td>
                                            </tr>
                                        `).join('')}
                                    </tbody>
                                </table>
                            </div>
                        `}
                    </div>
                </div>
            `;

            // Hook save preferences button
            const saveBtn = modalBody.querySelector('#btn-save-notif-prefs');
            const toastEl = modalBody.querySelector('#notif-pref-toast');
            if (saveBtn) {
                saveBtn.addEventListener('click', async () => {
                    saveBtn.disabled = true;
                    saveBtn.textContent = 'Saving...';
                    try {
                        await calendarClient.updateNotificationPreferences({
                            calendarEventNotificationsEnabled: modalBody.querySelector('#pref-events-enabled').checked,
                            calendarReminderNotificationsEnabled: modalBody.querySelector('#pref-reminders-enabled').checked,
                            calendarReminderLeadTimeMinutes: parseInt(modalBody.querySelector('#pref-lead-time').value, 10)
                        });
                        toastEl.style.display = 'block';
                        toastEl.style.background = '#DCFCE7';
                        toastEl.style.color = '#166534';
                        toastEl.textContent = 'Preferences saved successfully!';
                        setTimeout(() => { if (toastEl) toastEl.style.display = 'none'; }, 3000);
                    } catch (err) {
                        toastEl.style.display = 'block';
                        toastEl.style.background = '#FEE2E2';
                        toastEl.style.color = '#991B1B';
                        toastEl.textContent = 'Failed to save preferences: ' + (err.message || 'Server error');
                    } finally {
                        saveBtn.disabled = false;
                        saveBtn.textContent = 'Save Preferences';
                    }
                });
            }

            // Hook cancel reminder buttons
            modalBody.querySelectorAll('.btn-cancel-rem').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const remId = btn.getAttribute('data-id');
                    if (!confirm('Cancel this scheduled reminder?')) return;
                    btn.disabled = true;
                    btn.textContent = '...';
                    try {
                        await calendarClient.cancelReminder(remId);
                        this.openNotificationsRemindersModal();
                    } catch (err) {
                        alert('Failed to cancel reminder: ' + (err.message || 'Error'));
                        btn.disabled = false;
                        btn.textContent = 'Cancel';
                    }
                });
            });

        } catch (err) {
            const modalBody = mount.querySelector('.hyrr-modal-body');
            modalBody.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load notification settings: ${this.escapeHtml(err.message || 'Network error')}</div>`;
        }
    }

    async openAdminAnalyticsModal() {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="admin-modal-backdrop">
                <div class="hyrr-modal-content hyrr-modal-lg" style="max-width: 1040px; width: 95%;" role="dialog" aria-modal="true" aria-labelledby="admin-modal-title">
                    <div class="hyrr-modal-header">
                        <div class="hyrr-modal-title-wrap">
                            <h2 class="hyrr-modal-title" id="admin-modal-title">Calendar Analytics, Reports & Business Intelligence</h2>
                            <p class="hyrr-modal-subtitle">Executive KPIs, interview outcome trends, team workload, bottleneck analytics, and audit logs.</p>
                        </div>
                        <button type="button" class="hyrr-modal-close" id="btn-close-admin-modal" aria-label="Close modal">&times;</button>
                    </div>
                    <div class="hyrr-modal-body" style="padding: 24px;">
                        <div class="hyrr-admin-tabs-bar" role="tablist" style="overflow-x: auto; white-space: nowrap; gap: 4px; padding-bottom: 4px;">
                            <button type="button" class="hyrr-admin-tab-btn active" data-tab="analytics">Overview & KPIs</button>
                            <button type="button" class="hyrr-admin-tab-btn" data-tab="trends">Interview Trends</button>
                            <button type="button" class="hyrr-admin-tab-btn" data-tab="workload">Interviewer Workload</button>
                            <button type="button" class="hyrr-admin-tab-btn" data-tab="efficiency">Efficiency & Bottlenecks</button>
                            <button type="button" class="hyrr-admin-tab-btn" data-tab="reports">Detailed Reports</button>
                            <button type="button" class="hyrr-admin-tab-btn" data-tab="health">Integrations & Health</button>
                            <button type="button" class="hyrr-admin-tab-btn" data-tab="audit">Audit Logs</button>
                            <button type="button" class="hyrr-admin-tab-btn" data-tab="metadata">Metric Dictionary</button>
                        </div>
                        <div id="admin-tab-content">
                            <div style="text-align:center; padding: 40px; color: #64748B;">Loading analytics overview...</div>
                        </div>
                    </div>
                </div>
            </div>
        `;

        mount.querySelector('#btn-close-admin-modal')?.addEventListener('click', () => {
            mount.innerHTML = '';
        });

        let activeTab = 'analytics';
        let currentRange = 'LAST_30_DAYS';
        let reportPage = 0;
        let auditFilter = { page: 0, size: 10, sortBy: 'timestamp', sortDirection: 'DESC' };

        const renderTab = async () => {
            const contentEl = mount.querySelector('#admin-tab-content');
            if (!contentEl) return;

            if (activeTab === 'analytics') {
                contentEl.innerHTML = `<div style="text-align:center; padding: 30px; color: #64748B;">Loading executive BI overview...</div>`;
                try {
                    const data = await calendarClient.getCalendarBiOverview({ timeRange: currentRange });
                    contentEl.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px; flex-wrap: wrap; gap: 12px;">
                            <div style="display: flex; align-items: center; gap: 8px;">
                                <label for="admin-range-select" style="font-weight: 600; font-size: 0.85rem; color: #475569;">Time Range:</label>
                                <select id="admin-range-select" class="hyrr-cal-select" style="padding: 6px 12px; font-size: 0.85rem;">
                                    <option value="TODAY" ${currentRange === 'TODAY' ? 'selected' : ''}>Today</option>
                                    <option value="YESTERDAY" ${currentRange === 'YESTERDAY' ? 'selected' : ''}>Yesterday</option>
                                    <option value="LAST_7_DAYS" ${currentRange === 'LAST_7_DAYS' ? 'selected' : ''}>Last 7 Days</option>
                                    <option value="LAST_30_DAYS" ${currentRange === 'LAST_30_DAYS' ? 'selected' : ''}>Last 30 Days</option>
                                    <option value="THIS_MONTH" ${currentRange === 'THIS_MONTH' ? 'selected' : ''}>This Month</option>
                                    <option value="PREVIOUS_MONTH" ${currentRange === 'PREVIOUS_MONTH' ? 'selected' : ''}>Previous Month</option>
                                    <option value="THIS_QUARTER" ${currentRange === 'THIS_QUARTER' ? 'selected' : ''}>This Quarter</option>
                                    <option value="LAST_90_DAYS" ${currentRange === 'LAST_90_DAYS' ? 'selected' : ''}>Last 90 Days</option>
                                </select>
                            </div>
                            <div style="display: flex; gap: 8px;">
                                <a href="${calendarClient.getCalendarReportExportUrl({ timeRange: currentRange })}" download="calendar-analytics-export.csv" class="hyrr-cal-btn hyrr-cal-btn-outline" style="text-decoration: none; display: inline-flex; align-items: center; gap: 6px; font-size: 0.82rem;">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                    Export CSV Report
                                </a>
                            </div>
                        </div>

                        <!-- KPI Grid -->
                        <div class="hyrr-admin-kpi-grid">
                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Scheduled Interviews</div>
                                <div class="hyrr-admin-kpi-value">${data.totalScheduledInterviews || 0}</div>
                                <div class="hyrr-admin-kpi-sub">
                                    <span style="color: #2563EB;">${data.upcomingInterviews || 0} upcoming</span> &bull;
                                    <span style="color: #16A34A;">${data.completedInterviews || 0} completed</span> &bull;
                                    <span style="color: #DC2626;">${data.cancelledInterviews || 0} cancelled</span>
                                </div>
                            </div>

                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Outcome & Attendance Rates</div>
                                <div class="hyrr-admin-kpi-value">${data.completionRate || 0}% <span style="font-size: 0.8rem; font-weight: normal; color: #64748B;">completed</span></div>
                                <div class="hyrr-admin-kpi-sub">
                                    <span style="color: #DC2626;">No-Show: ${data.noShowRate || 0}%</span> &bull;
                                    <span style="color: #D97706;">Rescheduled: ${data.reschedulingRate || 0}%</span> &bull;
                                    <span style="color: #64748B;">Cancelled: ${data.cancellationRate || 0}%</span>
                                </div>
                            </div>

                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Lead Time & Duration</div>
                                <div class="hyrr-admin-kpi-value">${data.averageLeadTimeHours || 0}h <span style="font-size: 0.8rem; font-weight: normal; color: #64748B;">avg lead</span></div>
                                <div class="hyrr-admin-kpi-sub">
                                    <span>Median: ${data.medianLeadTimeHours || 0}h</span> &bull;
                                    <span>Avg Mins: ${data.averageDurationMinutes || 0}m</span> &bull;
                                    <span>Total: ${data.totalDurationHours || 0}h</span>
                                </div>
                            </div>

                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Conflicts & Bottlenecks</div>
                                <div class="hyrr-admin-kpi-value" style="color: ${data.conflictsPending > 0 ? '#DC2626' : '#16A34A'};">${data.conflictsPending || 0} <span style="font-size: 0.8rem; font-weight: normal; color: #64748B;">pending conflicts</span></div>
                                <div class="hyrr-admin-kpi-sub">
                                    <span>${data.conflictsResolved || 0} resolved</span> &bull;
                                    <span style="color: ${data.overdueFollowupsCount > 0 ? '#DC2626' : '#64748B'};">${data.overdueFollowupsCount || 0} overdue feedback</span>
                                </div>
                            </div>

                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Reminder Delivery Rate</div>
                                <div class="hyrr-admin-kpi-value">${data.reminderDeliverySuccessRate || 100}%</div>
                                <div class="hyrr-admin-kpi-sub">
                                    <span style="color: #16A34A;">${data.remindersSent || 0} sent</span> &bull;
                                    <span style="color: #DC2626;">${data.remindersFailed || 0} failed</span>
                                </div>
                            </div>

                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Sync & Automation Health</div>
                                <div class="hyrr-admin-kpi-value">${data.syncSuccessRate || 100}% <span style="font-size: 0.8rem; font-weight: normal; color: #64748B;">sync</span></div>
                                <div class="hyrr-admin-kpi-sub">
                                    <span>${data.activeConnectionsCount || 0} active syncs</span> &bull;
                                    <span>Automation: ${data.automationSuccessRate || 100}%</span>
                                </div>
                            </div>
                        </div>
                    `;

                    contentEl.querySelector('#admin-range-select')?.addEventListener('change', (e) => {
                        currentRange = e.target.value;
                        renderTab();
                    });
                } catch (err) {
                    contentEl.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load overview: ${this.escapeHtml(err.message || 'Error')}</div>`;
                }
            } else if (activeTab === 'trends') {
                contentEl.innerHTML = `<div style="text-align:center; padding: 30px; color: #64748B;">Loading interview trends...</div>`;
                try {
                    const trends = await calendarClient.getCalendarTrends({ timeRange: currentRange });
                    contentEl.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px;">
                            <h3 style="font-size: 1rem; font-weight: 700; color: #1E293B; margin: 0;">Time-Series Volume & Outcome Trends</h3>
                            <span style="font-size: 0.82rem; color: #64748B;">Showing daily interview and cancellation volume</span>
                        </div>
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 10px; padding: 20px;">
                            ${trends && trends.length > 0 ? `
                                <div class="hyrr-chart-bar-container" style="display: flex; align-items: flex-end; gap: 8px; height: 180px; padding: 10px 0;">
                                    ${trends.map(t => {
                                        const maxVal = Math.max(1, ...trends.map(x => x.interviewsScheduled));
                                        const pct = Math.max(6, Math.round((t.interviewsScheduled / maxVal) * 100));
                                        return `
                                            <div class="hyrr-chart-bar-col" style="flex: 1; display: flex; flex-direction: column; align-items: center; height: 100%; justify-content: flex-end;" title="${t.date}: ${t.interviewsScheduled} scheduled, ${t.completedCount} completed, ${t.cancellations} cancelled, ${t.noShowCount} no-show">
                                                <div class="hyrr-chart-bar" style="width: 100%; background: #3B82F6; border-radius: 4px 4px 0 0; height: ${pct}%;"></div>
                                                <div class="hyrr-chart-bar-label" style="font-size: 0.72rem; color: #64748B; margin-top: 6px; white-space: nowrap;">${t.date ? t.date.substring(5) : ''}</div>
                                            </div>
                                        `;
                                    }).join('')}
                                </div>
                                <div style="display: flex; gap: 16px; font-size: 0.8rem; color: #64748B; justify-content: flex-end; margin-top: 12px;">
                                    <span><span style="display:inline-block;width:10px;height:10px;background:#3B82F6;border-radius:2px;"></span> Interviews Scheduled</span>
                                </div>
                            ` : '<div style="color: #94A3B8; text-align: center; padding: 30px;">No trend records available for this reporting window.</div>'}
                        </div>
                    `;
                } catch (err) {
                    contentEl.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load trends: ${this.escapeHtml(err.message || 'Error')}</div>`;
                }
            } else if (activeTab === 'workload') {
                contentEl.innerHTML = `<div style="text-align:center; padding: 30px; color: #64748B;">Loading interviewer workload...</div>`;
                try {
                    const list = await calendarClient.getInterviewerWorkload({ timeRange: currentRange });
                    contentEl.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px;">
                            <h3 style="font-size: 1rem; font-weight: 700; color: #1E293B; margin: 0;">Interviewer Workload & Utilization</h3>
                            <span style="font-size: 0.82rem; color: #64748B;">Distribution of interviews, total hours, and capacity share</span>
                        </div>
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; overflow-x: auto;">
                            <table class="hyrr-admin-audit-table" style="width: 100%; font-size: 0.85rem;">
                                <thead>
                                    <tr>
                                        <th>Interviewer</th>
                                        <th>Assigned</th>
                                        <th>Completed</th>
                                        <th>Upcoming</th>
                                        <th>Cancelled</th>
                                        <th>Total Hours</th>
                                        <th>Workload Share</th>
                                        <th>Capacity Est.</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    ${list && list.length > 0 ? list.map(w => `
                                        <tr>
                                            <td style="font-weight: 600;">
                                                <div>${this.escapeHtml(w.interviewerName || 'Unassigned')}</div>
                                                <div style="font-size: 0.75rem; color: #94A3B8;">${this.escapeHtml(w.interviewerEmail || '')}</div>
                                            </td>
                                            <td><strong>${w.assignedInterviewsCount || 0}</strong></td>
                                            <td style="color: #16A34A;">${w.completedCount || 0}</td>
                                            <td style="color: #2563EB;">${w.upcomingCount || 0}</td>
                                            <td style="color: #DC2626;">${w.cancelledCount || 0}</td>
                                            <td>${w.totalDurationHours || 0} hrs</td>
                                            <td>
                                                <div style="display: flex; align-items: center; gap: 6px;">
                                                    <div style="width: 60px; height: 6px; background: #E2E8F0; border-radius: 3px; overflow: hidden;">
                                                        <div style="width: ${Math.min(100, w.workloadSharePercentage || 0)}%; height: 100%; background: #3B82F6;"></div>
                                                    </div>
                                                    <span>${w.workloadSharePercentage || 0}%</span>
                                                </div>
                                            </td>
                                            <td><span class="hyrr-badge-allowed">${w.utilizationPercentage || 0}%</span></td>
                                        </tr>
                                    `).join('') : `
                                        <tr><td colspan="8" style="text-align: center; padding: 24px; color: #94A3B8;">No interviewer workload recorded in this window.</td></tr>
                                    `}
                                </tbody>
                            </table>
                        </div>
                    `;
                } catch (err) {
                    contentEl.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load workload: ${this.escapeHtml(err.message || 'Error')}</div>`;
                }
            } else if (activeTab === 'efficiency') {
                contentEl.innerHTML = `<div style="text-align:center; padding: 30px; color: #64748B;">Loading scheduling efficiency & bottlenecks...</div>`;
                try {
                    const eff = await calendarClient.getCalendarEfficiency({ timeRange: currentRange });
                    const dist = eff.leadTimeDistribution || {};
                    contentEl.innerHTML = `
                        <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 16px; margin-bottom: 20px;">
                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Average Lead Time</div>
                                <div class="hyrr-admin-kpi-value">${eff.averageLeadTimeHours || 0}h</div>
                                <div class="hyrr-admin-kpi-sub">Median: <strong>${eff.medianLeadTimeHours || 0}h</strong></div>
                            </div>
                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Average Duration</div>
                                <div class="hyrr-admin-kpi-value">${eff.averageInterviewDurationMinutes || 0}m</div>
                                <div class="hyrr-admin-kpi-sub">Standard interview length</div>
                            </div>
                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Rescheduled Rate</div>
                                <div class="hyrr-admin-kpi-value" style="color: #D97706;">${eff.reschedulingRate || 0}%</div>
                                <div class="hyrr-admin-kpi-sub">${eff.totalRescheduledAppointments || 0} appointments rescheduled</div>
                            </div>
                            <div class="hyrr-admin-kpi-card">
                                <div class="hyrr-admin-kpi-title">Pending Conflict Resolutions</div>
                                <div class="hyrr-admin-kpi-value" style="color: ${eff.conflictsPending > 0 ? '#DC2626' : '#16A34A'};">${eff.conflictsPending || 0}</div>
                                <div class="hyrr-admin-kpi-sub">${eff.conflictsResolved || 0} resolved</div>
                            </div>
                        </div>

                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; padding: 20px;">
                            <h4 style="font-size: 0.9rem; font-weight: 700; color: #1E293B; margin-bottom: 12px;">Scheduling Lead-Time Distribution</h4>
                            <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 12px;">
                                <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 6px; padding: 12px; text-align: center;">
                                    <div style="font-size: 0.78rem; color: #64748B;">Under 24 Hours</div>
                                    <div style="font-size: 1.25rem; font-weight: 700; color: #0F172A; margin: 4px 0;">${dist.LESS_THAN_24_HOURS || 0}</div>
                                    <div style="font-size: 0.72rem; color: #94A3B8;">Rapid scheduling</div>
                                </div>
                                <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 6px; padding: 12px; text-align: center;">
                                    <div style="font-size: 0.78rem; color: #64748B;">1 to 3 Days</div>
                                    <div style="font-size: 1.25rem; font-weight: 700; color: #0F172A; margin: 4px 0;">${dist.ONE_TO_THREE_DAYS || 0}</div>
                                    <div style="font-size: 0.72rem; color: #94A3B8;">Standard window</div>
                                </div>
                                <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 6px; padding: 12px; text-align: center;">
                                    <div style="font-size: 0.78rem; color: #64748B;">3 to 7 Days</div>
                                    <div style="font-size: 1.25rem; font-weight: 700; color: #0F172A; margin: 4px 0;">${dist.THREE_TO_SEVEN_DAYS || 0}</div>
                                    <div style="font-size: 0.72rem; color: #94A3B8;">Medium lead time</div>
                                </div>
                                <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 6px; padding: 12px; text-align: center;">
                                    <div style="font-size: 0.78rem; color: #64748B;">Over 7 Days</div>
                                    <div style="font-size: 1.25rem; font-weight: 700; color: #0F172A; margin: 4px 0;">${dist.MORE_THAN_SEVEN_DAYS || 0}</div>
                                    <div style="font-size: 0.72rem; color: #94A3B8;">Extended lead time</div>
                                </div>
                            </div>
                        </div>
                    `;
                } catch (err) {
                    contentEl.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load efficiency metrics: ${this.escapeHtml(err.message || 'Error')}</div>`;
                }
            } else if (activeTab === 'reports') {
                contentEl.innerHTML = `<div style="text-align:center; padding: 30px; color: #64748B;">Loading detailed report rows...</div>`;
                try {
                    const res = await calendarClient.getCalendarDetailedReports({ timeRange: currentRange, page: reportPage, size: 10 });
                    const rows = res.content || [];
                    contentEl.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; flex-wrap: wrap; gap: 10px;">
                            <div style="font-size: 0.85rem; color: #64748B;">Detailed appointment and interview records</div>
                            <div>
                                <a href="${calendarClient.getCalendarReportExportUrl({ timeRange: currentRange })}" download="calendar-detailed-report.csv" class="hyrr-cal-btn hyrr-cal-btn-outline" style="text-decoration: none; font-size: 0.82rem; display: inline-flex; align-items: center; gap: 6px;">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                    Download CSV Export
                                </a>
                            </div>
                        </div>
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; overflow-x: auto;">
                            <table class="hyrr-admin-audit-table" style="width: 100%; font-size: 0.82rem;">
                                <thead>
                                    <tr>
                                        <th>Interview</th>
                                        <th>Candidate</th>
                                        <th>Interviewer</th>
                                        <th>Round</th>
                                        <th>Mode</th>
                                        <th>Scheduled At</th>
                                        <th>Lead Time</th>
                                        <th>Status</th>
                                        <th>Outcome</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    ${rows.length > 0 ? rows.map(r => `
                                        <tr>
                                            <td style="font-weight: 600;">${this.escapeHtml(r.title || 'Interview')}</td>
                                            <td>
                                                <div>${this.escapeHtml(r.candidateName || '')}</div>
                                                <div style="font-size: 0.72rem; color: #94A3B8;">${this.escapeHtml(r.candidateEmail || '')}</div>
                                            </td>
                                            <td>${this.escapeHtml(r.interviewerName || 'Unassigned')}</td>
                                            <td><span class="hyrr-badge-allowed">${this.escapeHtml(r.round || '')}</span></td>
                                            <td>${this.escapeHtml(r.meetingMode || '')}</td>
                                            <td style="font-family: monospace; white-space: nowrap;">${this.escapeHtml(r.scheduledAt ? r.scheduledAt.replace('T', ' ').substring(0, 16) : '')}</td>
                                            <td>${r.leadTimeHours || 0}h</td>
                                            <td><span class="hyrr-badge-${(r.status || 'scheduled').toLowerCase()}">${this.escapeHtml(r.status || '')}</span></td>
                                            <td><span class="hyrr-badge-${(r.attendanceOutcome || 'scheduled').toLowerCase()}">${this.escapeHtml(r.attendanceOutcome || '')}</span></td>
                                        </tr>
                                    `).join('') : `
                                        <tr><td colspan="9" style="text-align: center; padding: 24px; color: #94A3B8;">No interview records found.</td></tr>
                                    `}
                                </tbody>
                            </table>
                        </div>
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 14px; font-size: 0.82rem; color: #64748B;">
                            <div>Page ${res.page + 1} of ${Math.max(1, res.totalPages || 1)} (${res.totalElements || 0} total)</div>
                            <div style="display: flex; gap: 8px;">
                                <button type="button" id="btn-rep-prev" class="hyrr-cal-btn hyrr-cal-btn-outline" style="padding: 4px 10px; font-size: 0.8rem;" ${res.first ? 'disabled' : ''}>Previous</button>
                                <button type="button" id="btn-rep-next" class="hyrr-cal-btn hyrr-cal-btn-outline" style="padding: 4px 10px; font-size: 0.8rem;" ${res.last ? 'disabled' : ''}>Next</button>
                            </div>
                        </div>
                    `;

                    contentEl.querySelector('#btn-rep-prev')?.addEventListener('click', () => {
                        if (reportPage > 0) { reportPage--; renderTab(); }
                    });
                    contentEl.querySelector('#btn-rep-next')?.addEventListener('click', () => {
                        if (!res.last) { reportPage++; renderTab(); }
                    });
                } catch (err) {
                    contentEl.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load report rows: ${this.escapeHtml(err.message || 'Error')}</div>`;
                }
            } else if (activeTab === 'metadata') {
                contentEl.innerHTML = `<div style="text-align:center; padding: 30px; color: #64748B;">Loading metric definitions...</div>`;
                try {
                    const defs = await calendarClient.getCalendarMetricDefinitions();
                    contentEl.innerHTML = `
                        <div style="margin-bottom: 16px;">
                            <h3 style="font-size: 1rem; font-weight: 700; color: #1E293B; margin: 0 0 4px 0;">Calendar Metric Definitions & Formulas</h3>
                            <p style="font-size: 0.8rem; color: #64748B; margin: 0;">Authoritative business formulas, source entities, and cohort rules behind all reported KPIs.</p>
                        </div>
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; overflow-x: auto;">
                            <table class="hyrr-admin-audit-table" style="width: 100%; font-size: 0.82rem;">
                                <thead>
                                    <tr>
                                        <th>Metric Name</th>
                                        <th>Category</th>
                                        <th>Formula</th>
                                        <th>Source Entity</th>
                                        <th>Cohort & Notes</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    ${defs && defs.length > 0 ? defs.map(d => `
                                        <tr>
                                            <td style="font-weight: 700; color: #0F172A;">
                                                <div>${this.escapeHtml(d.metricName || '')}</div>
                                                <code style="font-size: 0.72rem; color: #64748B;">${this.escapeHtml(d.metricKey || '')}</code>
                                            </td>
                                            <td><span class="hyrr-badge-allowed">${this.escapeHtml(d.category || '')}</span></td>
                                            <td style="font-family: monospace; font-size: 0.75rem; color: #1E293B;">${this.escapeHtml(d.formula || '')}</td>
                                            <td>${this.escapeHtml(d.sourceEntity || '')}</td>
                                            <td style="font-size: 0.78rem; color: #475569;">
                                                <div>${this.escapeHtml(d.description || '')}</div>
                                                <div style="color: #94A3B8; font-size: 0.72rem; margin-top: 2px;">${this.escapeHtml(d.notesAndLimitations || '')}</div>
                                            </td>
                                        </tr>
                                    `).join('') : `
                                        <tr><td colspan="5" style="text-align: center; padding: 24px; color: #94A3B8;">No metric definitions found.</td></tr>
                                    `}
                                </tbody>
                            </table>
                        </div>
                    `;
                } catch (err) {
                    contentEl.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load metric dictionary: ${this.escapeHtml(err.message || 'Error')}</div>`;
                }
            } else if (activeTab === 'audit') {
                contentEl.innerHTML = `<div style="text-align:center; padding: 30px; color: #64748B;">Loading audit logs...</div>`;
                try {
                    const res = await calendarClient.searchCalendarAuditLogs(auditFilter);
                    const logs = res.content || [];

                    contentEl.innerHTML = `
                        <!-- Search & Filter Bar -->
                        <div style="display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 16px; align-items: center; justify-content: space-between;">
                            <div style="display: flex; gap: 8px; flex-wrap: wrap;">
                                <input type="text" id="audit-search-input" placeholder="Search actor, action, message..." value="${this.escapeHtml(auditFilter.search || '')}" class="hyrr-cal-select" style="min-width: 200px; padding: 6px 12px; font-size: 0.82rem;" />
                                <select id="audit-outcome-select" class="hyrr-cal-select" style="padding: 6px 12px; font-size: 0.82rem;">
                                    <option value="" ${!auditFilter.outcome ? 'selected' : ''}>All Outcomes</option>
                                    <option value="ALLOWED" ${auditFilter.outcome === 'ALLOWED' ? 'selected' : ''}>ALLOWED</option>
                                    <option value="DENIED" ${auditFilter.outcome === 'DENIED' ? 'selected' : ''}>DENIED</option>
                                    <option value="VIOLATION" ${auditFilter.outcome === 'VIOLATION' ? 'selected' : ''}>VIOLATION</option>
                                </select>
                                <select id="audit-severity-select" class="hyrr-cal-select" style="padding: 6px 12px; font-size: 0.82rem;">
                                    <option value="" ${!auditFilter.severity ? 'selected' : ''}>All Severities</option>
                                    <option value="LOW" ${auditFilter.severity === 'LOW' ? 'selected' : ''}>LOW</option>
                                    <option value="MEDIUM" ${auditFilter.severity === 'MEDIUM' ? 'selected' : ''}>MEDIUM</option>
                                    <option value="HIGH" ${auditFilter.severity === 'HIGH' ? 'selected' : ''}>HIGH</option>
                                    <option value="CRITICAL" ${auditFilter.severity === 'CRITICAL' ? 'selected' : ''}>CRITICAL</option>
                                </select>
                                <button type="button" id="btn-apply-audit-filter" class="hyrr-cal-btn hyrr-cal-btn-outline" style="padding: 6px 12px; font-size: 0.82rem;">Filter</button>
                            </div>
                            <div>
                                <a href="${calendarClient.getCalendarAuditExportUrl(auditFilter)}" download="calendar-audit-logs.csv" class="hyrr-cal-btn hyrr-cal-btn-outline" style="text-decoration: none; font-size: 0.82rem; display: inline-flex; align-items: center; gap: 6px;">
                                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                                    Export CSV
                                </a>
                            </div>
                        </div>

                        <!-- Audit Logs Table -->
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; overflow-x: auto;">
                            <table class="hyrr-admin-audit-table">
                                <thead>
                                    <tr>
                                        <th>Timestamp</th>
                                        <th>Actor</th>
                                        <th>Action</th>
                                        <th>Resource</th>
                                        <th>Outcome</th>
                                        <th>Severity</th>
                                        <th>Message</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    ${logs.length > 0 ? logs.map(l => `
                                        <tr>
                                            <td style="white-space: nowrap; font-family: monospace; font-size: 0.78rem;">${this.escapeHtml(l.timestamp ? l.timestamp.replace('T', ' ').substring(0, 19) : '')}</td>
                                            <td style="font-weight: 600;">${this.escapeHtml(l.actorEmail || 'System')}</td>
                                            <td><code style="background: #F1F5F9; padding: 2px 6px; border-radius: 4px; font-size: 0.75rem;">${this.escapeHtml(l.action || '')}</code></td>
                                            <td>${this.escapeHtml(l.resourceType || '')}:${this.escapeHtml(l.resourceId || '')}</td>
                                            <td><span class="hyrr-badge-${(l.outcome || 'allowed').toLowerCase()}">${this.escapeHtml(l.outcome || 'ALLOWED')}</span></td>
                                            <td><span style="font-weight: 700; font-size: 0.72rem; color: ${l.severity === 'CRITICAL' || l.severity === 'HIGH' ? '#DC2626' : '#64748B'};">${this.escapeHtml(l.severity || 'LOW')}</span></td>
                                            <td style="max-width: 260px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${this.escapeHtml(l.message || '')}">${this.escapeHtml(l.message || '')}</td>
                                        </tr>
                                    `).join('') : `
                                        <tr>
                                            <td colspan="7" style="text-align: center; padding: 30px; color: #94A3B8;">No audit logs found matching criteria.</td>
                                        </tr>
                                    `}
                                </tbody>
                            </table>
                        </div>

                        <!-- Pagination Bar -->
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 14px; font-size: 0.82rem; color: #64748B;">
                            <div>Page ${res.page + 1} of ${Math.max(1, res.totalPages || 1)} (${res.totalElements || 0} total)</div>
                            <div style="display: flex; gap: 8px;">
                                <button type="button" id="audit-prev-page" class="hyrr-cal-btn hyrr-cal-btn-outline" ${res.first ? 'disabled' : ''} style="padding: 4px 10px; font-size: 0.78rem;">Previous</button>
                                <button type="button" id="audit-next-page" class="hyrr-cal-btn hyrr-cal-btn-outline" ${res.last ? 'disabled' : ''} style="padding: 4px 10px; font-size: 0.78rem;">Next</button>
                            </div>
                        </div>
                    `;

                    contentEl.querySelector('#btn-apply-audit-filter')?.addEventListener('click', () => {
                        auditFilter.search = contentEl.querySelector('#audit-search-input').value;
                        auditFilter.outcome = contentEl.querySelector('#audit-outcome-select').value;
                        auditFilter.severity = contentEl.querySelector('#audit-severity-select').value;
                        auditFilter.page = 0;
                        renderTab();
                    });

                    contentEl.querySelector('#audit-prev-page')?.addEventListener('click', () => {
                        if (auditFilter.page > 0) {
                            auditFilter.page--;
                            renderTab();
                        }
                    });

                    contentEl.querySelector('#audit-next-page')?.addEventListener('click', () => {
                        if (!res.last) {
                            auditFilter.page++;
                            renderTab();
                        }
                    });

                } catch (err) {
                    contentEl.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load audit logs: ${this.escapeHtml(err.message || 'Error')}</div>`;
                }
            } else if (activeTab === 'health') {
                contentEl.innerHTML = `<div style="text-align:center; padding: 30px; color: #64748B;">Checking integration & job health...</div>`;
                try {
                    const health = await calendarClient.getCalendarIntegrationHealth();
                    const providers = health.providers || [];
                    const bg = health.backgroundJobs || {};

                    contentEl.innerHTML = `
                        <!-- Health Overview Banner -->
                        <div style="display: flex; align-items: center; justify-content: space-between; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; padding: 16px 20px; margin-bottom: 20px;">
                            <div>
                                <h3 style="font-size: 0.95rem; font-weight: 700; color: #1E293B; margin-bottom: 4px;">System Health Status</h3>
                                <p style="font-size: 0.8rem; color: #64748B; margin: 0;">Verified video conferencing, calendar sync connections, and scheduled background workers.</p>
                            </div>
                            <div>
                                <span class="hyrr-badge-${(health.overallStatus || 'healthy').toLowerCase()}" style="font-size: 0.85rem; padding: 6px 14px;">
                                    ● ${this.escapeHtml(health.overallStatus || 'HEALTHY')}
                                </span>
                            </div>
                        </div>

                        <!-- Providers Grid -->
                        <h4 style="font-size: 0.85rem; font-weight: 700; color: #475569; text-transform: uppercase; margin-bottom: 12px;">Integration Providers</h4>
                        <div class="hyrr-admin-kpi-grid" style="margin-bottom: 24px;">
                            ${providers.map(p => `
                                <div class="hyrr-admin-kpi-card">
                                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;">
                                        <div class="hyrr-admin-kpi-title" style="margin: 0;">${this.escapeHtml(p.displayName || p.provider)}</div>
                                        <span class="hyrr-badge-${(p.status || 'healthy').toLowerCase()}">${this.escapeHtml(p.status || 'HEALTHY')}</span>
                                    </div>
                                    <div style="font-size: 0.8rem; color: #64748B; display: flex; flex-direction: column; gap: 4px;">
                                        <div>Configured: <strong>${p.configured ? 'Yes' : 'No'}</strong></div>
                                        <div>Active Connections: <strong>${p.activeConnections || 0}</strong></div>
                                        <div>Failed Syncs: <strong style="color: ${p.failedSyncCount > 0 ? '#DC2626' : '#16A34A'};">${p.failedSyncCount || 0}</strong></div>
                                        ${p.lastErrorCategory ? `<div style="color: #DC2626;">Issue: ${this.escapeHtml(p.lastErrorCategory)}</div>` : ''}
                                    </div>
                                </div>
                            `).join('')}
                        </div>

                        <!-- Background Job Monitor -->
                        <h4 style="font-size: 0.85rem; font-weight: 700; color: #475569; text-transform: uppercase; margin-bottom: 12px;">Background Job Workers</h4>
                        <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; padding: 20px;">
                            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
                                <div>
                                    <strong style="color: #0F172A; font-size: 0.95rem;">Calendar Reminder & Notification Scheduler</strong>
                                    <p style="font-size: 0.78rem; color: #64748B; margin: 2px 0 0 0;">Polls and delivers upcoming event & interview reminders every 15 seconds.</p>
                                </div>
                                <span class="hyrr-badge-${(bg.reminderJobStatus || 'healthy').toLowerCase()}">${this.escapeHtml(bg.reminderJobStatus || 'HEALTHY')}</span>
                            </div>
                            <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 12px; font-size: 0.82rem; border-top: 1px solid #F1F5F9; padding-top: 12px;">
                                <div>Pending Due: <strong>${bg.pendingDueReminders || 0}</strong></div>
                                <div>Total Sent: <strong style="color: #16A34A;">${bg.totalSentReminders || 0}</strong></div>
                                <div>Total Failed: <strong style="color: #DC2626;">${bg.totalFailedReminders || 0}</strong></div>
                                <div>Consecutive Failures: <strong>${bg.consecutiveFailures || 0}</strong></div>
                                <div>Last Executed: <strong style="font-family: monospace;">${this.escapeHtml(bg.lastExecutionTime ? bg.lastExecutionTime.replace('T', ' ').substring(0, 19) : 'Just now')}</strong></div>
                            </div>
                        </div>
                    `;
                } catch (err) {
                    contentEl.innerHTML = `<div style="color: #DC2626; padding: 20px;">Failed to load health metrics: ${this.escapeHtml(err.message || 'Error')}</div>`;
                }
            }
        };

        // Tab switcher listeners
        mount.querySelectorAll('.hyrr-admin-tab-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                mount.querySelectorAll('.hyrr-admin-tab-btn').forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                activeTab = btn.getAttribute('data-tab');
                renderTab();
            });
        });

        await renderTab();
    }

    async openAutomationsModal() {
        const mount = document.getElementById('hyrr-cal-modal-mount');
        if (!mount) return;

        mount.innerHTML = `
            <div class="hyrr-modal-backdrop" id="auto-modal-backdrop">
                <div class="hyrr-modal-content hyrr-modal-lg" role="dialog" aria-modal="true" aria-labelledby="auto-modal-title" style="max-width: 950px; width: 95%;">
                    <div class="hyrr-modal-header" style="border-bottom: 1px solid #E2E8F0; padding: 18px 24px;">
                        <div class="hyrr-modal-title-wrap">
                            <div style="display: flex; align-items: center; gap: 8px;">
                                <h2 class="hyrr-modal-title" id="auto-modal-title" style="font-size: 1.25rem; font-weight: 700; color: #0F172A;">Calendar Automation & Workflows</h2>
                                <span style="background: #EEF2FF; color: #4F46E5; font-size: 0.72rem; font-weight: 700; padding: 2px 8px; border-radius: 9999px;">Module 22</span>
                            </div>
                            <p class="hyrr-modal-subtitle" style="color: #64748B; font-size: 0.82rem; margin-top: 4px;">Automate calendar-triggered follow-ups, overdue alerts, participant reminders, and webhooks.</p>
                        </div>
                        <button type="button" class="hyrr-modal-close" id="btn-close-auto-modal" aria-label="Close modal">&times;</button>
                    </div>

                    <!-- Tabs Header -->
                    <div style="display: flex; border-bottom: 1px solid #E2E8F0; background: #F8FAFC; padding: 0 24px;">
                        <button type="button" class="hyrr-admin-tab-btn active" data-tab="rules" style="padding: 12px 18px; font-weight: 600; font-size: 0.88rem; border: none; background: none; border-bottom: 2px solid #4F46E5; color: #4F46E5; cursor: pointer;">
                            Rules & Triggers
                        </button>
                        <button type="button" class="hyrr-admin-tab-btn" data-tab="builder" style="padding: 12px 18px; font-weight: 600; font-size: 0.88rem; border: none; background: none; color: #64748B; cursor: pointer;">
                            + Rule Builder
                        </button>
                        <button type="button" class="hyrr-admin-tab-btn" data-tab="history" style="padding: 12px 18px; font-weight: 600; font-size: 0.88rem; border: none; background: none; color: #64748B; cursor: pointer;">
                            Execution History
                        </button>
                    </div>

                    <!-- Modal Body -->
                    <div class="hyrr-modal-body" id="auto-modal-body" style="padding: 24px; max-height: 70vh; overflow-y: auto;">
                        <div style="text-align: center; padding: 40px; color: #64748B;">Loading calendar automation engine...</div>
                    </div>
                </div>
            </div>
        `;

        mount.querySelector('#btn-close-auto-modal').addEventListener('click', () => this.closeModal());
        mount.querySelector('#auto-modal-backdrop').addEventListener('click', (e) => {
            if (e.target.id === 'auto-modal-backdrop') this.closeModal();
        });

        let activeTab = 'rules';
        let catalog = { triggers: [], actions: [] };
        let editingRuleId = null;

        const bodyEl = mount.querySelector('#auto-modal-body');

        try {
            catalog = await calendarClient.getAutomationCatalog() || { triggers: [], actions: [] };
        } catch (e) {
            console.warn('Could not fetch automation catalog:', e);
        }

        const renderTab = async () => {
            if (activeTab === 'rules') {
                bodyEl.innerHTML = '<div style="text-align: center; padding: 30px; color: #64748B;">Loading active automation rules...</div>';
                try {
                    const [summaryRes, rulesRes] = await Promise.all([
                        calendarClient.getAutomationSummary(),
                        calendarClient.getAutomationRules()
                    ]);
                    const summary = summaryRes?.data || summaryRes || {};
                    const rules = Array.isArray(rulesRes) ? rulesRes : (rulesRes?.data || []);

                    bodyEl.innerHTML = `
                        <!-- Stats Grid -->
                        <div style="display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-bottom: 24px;">
                            <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 8px; padding: 14px;">
                                <div style="font-size: 0.75rem; font-weight: 600; color: #64748B; text-transform: uppercase;">Total Rules</div>
                                <div style="font-size: 1.5rem; font-weight: 800; color: #0F172A; margin-top: 4px;">${summary.totalRules || 0}</div>
                            </div>
                            <div style="background: #ECFDF5; border: 1px solid #A7F3D0; border-radius: 8px; padding: 14px;">
                                <div style="font-size: 0.75rem; font-weight: 600; color: #047857; text-transform: uppercase;">Active Rules</div>
                                <div style="font-size: 1.5rem; font-weight: 800; color: #065F46; margin-top: 4px;">${summary.enabledRules || 0}</div>
                            </div>
                            <div style="background: #EEF2FF; border: 1px solid #C7D2FE; border-radius: 8px; padding: 14px;">
                                <div style="font-size: 0.75rem; font-weight: 600; color: #4338CA; text-transform: uppercase;">Executions</div>
                                <div style="font-size: 1.5rem; font-weight: 800; color: #3730A3; margin-top: 4px;">${summary.totalExecutions || 0}</div>
                            </div>
                            <div style="background: #FFFBEB; border: 1px solid #FDE68A; border-radius: 8px; padding: 14px;">
                                <div style="font-size: 0.75rem; font-weight: 600; color: #B45309; text-transform: uppercase;">Success Rate</div>
                                <div style="font-size: 1.5rem; font-weight: 800; color: #92400E; margin-top: 4px;">${summary.successRate || '100%'}</div>
                            </div>
                        </div>

                        <!-- Rules List Header -->
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px;">
                            <h3 style="font-size: 1rem; font-weight: 700; color: #1E293B; margin: 0;">Configured Calendar Rules</h3>
                            <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-add-rule-quick" style="font-size: 0.82rem; padding: 6px 14px;">
                                + New Rule
                            </button>
                        </div>

                        ${rules.length === 0 ? `
                            <div style="text-align: center; padding: 48px; background: #F8FAFC; border: 1px dashed #CBD5E1; border-radius: 8px;">
                                <div style="font-size: 2rem; margin-bottom: 8px;">⚡</div>
                                <div style="font-weight: 700; color: #1E293B;">No calendar automation rules yet</div>
                                <p style="font-size: 0.85rem; color: #64748B; max-width: 420px; margin: 8px auto 16px;">
                                    Create automation rules to notify interviewers when feedback is overdue, automatically create follow-up events, and dispatch webhooks.
                                </p>
                                <button type="button" class="hyrr-cal-btn hyrr-cal-btn-primary" id="btn-add-rule-empty">Create First Rule</button>
                            </div>
                        ` : `
                            <div style="display: flex; flex-direction: column; gap: 10px;">
                                ${rules.map(r => `
                                    <div style="display: flex; justify-content: space-between; align-items: center; padding: 16px; background: white; border: 1px solid #E2E8F0; border-radius: 8px; box-shadow: 0 1px 2px rgba(0,0,0,0.03);">
                                        <div style="flex: 1;">
                                            <div style="display: flex; align-items: center; gap: 10px;">
                                                <span style="font-weight: 700; color: #0F172A; font-size: 0.95rem;">${this.escapeHtml(r.name)}</span>
                                                <span style="background: ${r.enabled ? '#DCFCE7' : '#F1F5F9'}; color: ${r.enabled ? '#15803D' : '#64748B'}; font-size: 0.7rem; font-weight: 700; padding: 2px 8px; border-radius: 4px;">
                                                    ${r.enabled ? 'ACTIVE' : 'PAUSED'}
                                                </span>
                                                <span style="background: #F1F5F9; color: #475569; font-size: 0.7rem; font-weight: 600; padding: 2px 8px; border-radius: 4px;">
                                                    ${this.escapeHtml(r.scope || 'PERSONAL')}
                                                </span>
                                            </div>
                                            <div style="margin-top: 6px; display: flex; align-items: center; gap: 8px; font-size: 0.78rem; color: #64748B;">
                                                <span style="background: #EFF6FF; color: #2563EB; font-weight: 600; padding: 1px 6px; border-radius: 4px;">Trigger: ${this.escapeHtml(r.eventType)}</span>
                                                <span>→</span>
                                                <span style="background: #FAF5FF; color: #9333EA; font-weight: 600; padding: 1px 6px; border-radius: 4px;">Action: ${this.escapeHtml(r.actionType)}</span>
                                                ${r.executions ? `<span>• ${r.executions} run(s)</span>` : ''}
                                            </div>
                                            ${r.description ? `<p style="font-size: 0.8rem; color: #64748B; margin: 6px 0 0;">${this.escapeHtml(r.description)}</p>` : ''}
                                        </div>
                                        <div style="display: flex; align-items: center; gap: 8px;">
                                            <button type="button" class="btn-toggle-rule hyrr-cal-btn hyrr-cal-btn-outline" data-id="${r.id}" style="font-size: 0.78rem; padding: 5px 10px;">
                                                ${r.enabled ? 'Pause' : 'Activate'}
                                            </button>
                                            <button type="button" class="btn-edit-rule hyrr-cal-btn hyrr-cal-btn-outline" data-id="${r.id}" style="font-size: 0.78rem; padding: 5px 10px;">
                                                Edit
                                            </button>
                                            <button type="button" class="btn-delete-rule hyrr-cal-btn hyrr-cal-btn-outline" data-id="${r.id}" style="font-size: 0.78rem; padding: 5px 10px; color: #DC2626; border-color: #FECACA;">
                                                Delete
                                            </button>
                                        </div>
                                    </div>
                                `).join('')}
                            </div>
                        `}
                    `;

                    // Quick Create button listener
                    const addQuick = bodyEl.querySelector('#btn-add-rule-quick') || bodyEl.querySelector('#btn-add-rule-empty');
                    if (addQuick) {
                        addQuick.addEventListener('click', () => {
                            editingRuleId = null;
                            switchTab('builder');
                        });
                    }

                    // Toggle, Edit, Delete listeners
                    bodyEl.querySelectorAll('.btn-toggle-rule').forEach(b => {
                        b.addEventListener('click', async (e) => {
                            const id = e.target.getAttribute('data-id');
                            try {
                                await calendarClient.toggleAutomationRule(id);
                                await renderTab();
                            } catch (err) {
                                alert('Error toggling rule: ' + (err.message || err));
                            }
                        });
                    });

                    bodyEl.querySelectorAll('.btn-edit-rule').forEach(b => {
                        b.addEventListener('click', (e) => {
                            editingRuleId = e.target.getAttribute('data-id');
                            switchTab('builder');
                        });
                    });

                    bodyEl.querySelectorAll('.btn-delete-rule').forEach(b => {
                        b.addEventListener('click', async (e) => {
                            const id = e.target.getAttribute('data-id');
                            if (confirm('Are you sure you want to delete this calendar automation rule?')) {
                                try {
                                    await calendarClient.deleteAutomationRule(id);
                                    await renderTab();
                                } catch (err) {
                                    alert('Error deleting rule: ' + (err.message || err));
                                }
                            }
                        });
                    });

                } catch (err) {
                    bodyEl.innerHTML = `<div style="padding: 24px; color: #DC2626; background: #FEF2F2; border-radius: 8px;">Failed to load rules: ${this.escapeHtml(err.message || err)}</div>`;
                }
            } else if (activeTab === 'builder') {
                bodyEl.innerHTML = '<div style="text-align: center; padding: 30px; color: #64748B;">Loading rule builder...</div>';

                let ruleData = {
                    name: '',
                    description: '',
                    eventType: catalog.triggers?.[0] || 'CALENDAR_EVENT_CREATED',
                    actionType: catalog.actions?.[0] || 'SCHEDULE_FOLLOW_UP_EVENT',
                    enabled: true,
                    priority: 10,
                    delayMinutes: 0,
                    scope: 'COMPANY',
                    conditions: '{\n  "conditions": [\n    {\n      "field": "eventType",\n      "operator": "EQUALS",\n      "value": "INTERVIEW"\n    }\n  ],\n  "operator": "AND"\n}',
                    actionConfig: '{\n  "offsetMinutes": 30,\n  "durationMinutes": 45,\n  "titlePrefix": "Follow-up: "\n}'
                };

                if (editingRuleId) {
                    try {
                        const existing = await calendarClient.getAutomationRule(editingRuleId);
                        if (existing) {
                            ruleData = {
                                name: existing.name || '',
                                description: existing.description || '',
                                eventType: existing.eventType || ruleData.eventType,
                                actionType: existing.actionType || ruleData.actionType,
                                enabled: existing.enabled !== false,
                                priority: existing.priority || 10,
                                delayMinutes: existing.delayMinutes || 0,
                                scope: existing.scope || 'COMPANY',
                                conditions: existing.conditions || ruleData.conditions,
                                actionConfig: existing.actionConfig || ruleData.actionConfig
                            };
                        }
                    } catch (e) {
                        console.warn('Could not load rule for editing:', e);
                    }
                }

                bodyEl.innerHTML = `
                    <div style="max-width: 800px; margin: 0 auto;">
                        <h3 style="font-size: 1.1rem; font-weight: 700; color: #0F172A; margin-bottom: 6px;">
                            ${editingRuleId ? 'Edit Calendar Automation Rule' : 'Create Calendar Automation Rule'}
                        </h3>
                        <p style="font-size: 0.85rem; color: #64748B; margin-bottom: 20px;">
                            Configure triggering calendar events, condition filters, and automated actions.
                        </p>

                        <form id="auto-builder-form" style="display: flex; flex-direction: column; gap: 16px;">
                            <div>
                                <label style="display: block; font-weight: 600; font-size: 0.85rem; color: #334155; margin-bottom: 6px;">Rule Name *</label>
                                <input type="text" id="rule-name" class="hyrr-cal-input" value="${this.escapeHtml(ruleData.name)}" required placeholder="e.g., Auto-create Interview Follow-up" style="width: 100%;">
                            </div>

                            <div>
                                <label style="display: block; font-weight: 600; font-size: 0.85rem; color: #334155; margin-bottom: 6px;">Description</label>
                                <input type="text" id="rule-description" class="hyrr-cal-input" value="${this.escapeHtml(ruleData.description)}" placeholder="Optional description of purpose" style="width: 100%;">
                            </div>

                            <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 16px;">
                                <div>
                                    <label style="display: block; font-weight: 600; font-size: 0.85rem; color: #334155; margin-bottom: 6px;">Trigger Event *</label>
                                    <select id="rule-event-type" class="hyrr-cal-select" style="width: 100%;">
                                        ${(catalog.triggers || []).map(t => `<option value="${t}" ${t === ruleData.eventType ? 'selected' : ''}>${t}</option>`).join('')}
                                    </select>
                                </div>
                                <div>
                                    <label style="display: block; font-weight: 600; font-size: 0.85rem; color: #334155; margin-bottom: 6px;">Automation Action *</label>
                                    <select id="rule-action-type" class="hyrr-cal-select" style="width: 100%;">
                                        ${(catalog.actions || []).map(a => `<option value="${a}" ${a === ruleData.actionType ? 'selected' : ''}>${a}</option>`).join('')}
                                    </select>
                                </div>
                            </div>

                            <div style="display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 16px;">
                                <div>
                                    <label style="display: block; font-weight: 600; font-size: 0.85rem; color: #334155; margin-bottom: 6px;">Scope</label>
                                    <select id="rule-scope" class="hyrr-cal-select" style="width: 100%;">
                                        <option value="COMPANY" ${ruleData.scope === 'COMPANY' ? 'selected' : ''}>Company-Wide</option>
                                        <option value="PERSONAL" ${ruleData.scope === 'PERSONAL' ? 'selected' : ''}>Personal (My Calendar)</option>
                                    </select>
                                </div>
                                <div>
                                    <label style="display: block; font-weight: 600; font-size: 0.85rem; color: #334155; margin-bottom: 6px;">Priority</label>
                                    <input type="number" id="rule-priority" class="hyrr-cal-input" value="${ruleData.priority}" min="1" max="100" style="width: 100%;">
                                </div>
                                <div>
                                    <label style="display: block; font-weight: 600; font-size: 0.85rem; color: #334155; margin-bottom: 6px;">Delay (Minutes)</label>
                                    <input type="number" id="rule-delay" class="hyrr-cal-input" value="${ruleData.delayMinutes}" min="0" max="10080" style="width: 100%;">
                                </div>
                            </div>

                            <div>
                                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                                    <label style="font-weight: 600; font-size: 0.85rem; color: #334155;">Conditions JSON (Declarative Filter)</label>
                                    <button type="button" id="btn-validate-conditions" class="hyrr-cal-btn hyrr-cal-btn-outline" style="font-size: 0.75rem; padding: 2px 8px;">
                                        Validate JSON
                                    </button>
                                </div>
                                <textarea id="rule-conditions" class="hyrr-cal-input" rows="5" style="width: 100%; font-family: monospace; font-size: 0.82rem;">${this.escapeHtml(ruleData.conditions)}</textarea>
                                <span style="font-size: 0.72rem; color: #64748B;">Supported fields: eventId, title, calendarId, companyId, eventType, durationMinutes, location, interviewStatus</span>
                            </div>

                            <div>
                                <label style="display: block; font-weight: 600; font-size: 0.85rem; color: #334155; margin-bottom: 6px;">Action Config JSON</label>
                                <textarea id="rule-action-config" class="hyrr-cal-input" rows="4" style="width: 100%; font-family: monospace; font-size: 0.82rem;">${this.escapeHtml(ruleData.actionConfig)}</textarea>
                            </div>

                            <div id="builder-feedback-area" style="display: none; padding: 12px; border-radius: 6px; font-size: 0.82rem;"></div>

                            <div style="display: flex; justify-content: flex-end; gap: 10px; margin-top: 10px;">
                                <button type="button" id="btn-cancel-builder" class="hyrr-cal-btn hyrr-cal-btn-outline">Cancel</button>
                                <button type="button" id="btn-preview-rule" class="hyrr-cal-btn hyrr-cal-btn-outline" style="color: #4F46E5; border-color: #C7D2FE;">Preview Match</button>
                                <button type="submit" id="btn-save-rule" class="hyrr-cal-btn hyrr-cal-btn-primary">${editingRuleId ? 'Update Rule' : 'Create Rule'}</button>
                            </div>
                        </form>
                    </div>
                `;

                const feedbackEl = bodyEl.querySelector('#builder-feedback-area');

                bodyEl.querySelector('#btn-validate-conditions').addEventListener('click', async () => {
                    const condStr = bodyEl.querySelector('#rule-conditions').value;
                    try {
                        JSON.parse(condStr);
                        feedbackEl.style.display = 'block';
                        feedbackEl.style.background = '#ECFDF5';
                        feedbackEl.style.color = '#065F46';
                        feedbackEl.style.border = '1px solid #A7F3D0';
                        feedbackEl.textContent = '✓ Conditions JSON format is valid syntax.';
                    } catch (e) {
                        feedbackEl.style.display = 'block';
                        feedbackEl.style.background = '#FEF2F2';
                        feedbackEl.style.color = '#991B1B';
                        feedbackEl.style.border = '1px solid #FECACA';
                        feedbackEl.textContent = '✕ Syntax error: ' + e.message;
                    }
                });

                bodyEl.querySelector('#btn-preview-rule').addEventListener('click', async () => {
                    const conditions = bodyEl.querySelector('#rule-conditions').value;
                    const eventType = bodyEl.querySelector('#rule-event-type').value;
                    try {
                        const previewRes = await calendarClient.previewAutomationRule({
                            conditions,
                            samplePayload: {
                                eventType: 'INTERVIEW',
                                durationMinutes: 45,
                                title: 'Technical Interview with Candidate'
                            }
                        });
                        const match = previewRes?.matched || previewRes?.data?.matched;
                        feedbackEl.style.display = 'block';
                        feedbackEl.style.background = match ? '#ECFDF5' : '#FFFBEB';
                        feedbackEl.style.color = match ? '#065F46' : '#92400E';
                        feedbackEl.style.border = `1px solid ${match ? '#A7F3D0' : '#FDE68A'}`;
                        feedbackEl.textContent = previewRes?.message || previewRes?.data?.message || (match ? 'Rule conditions match sample event!' : 'Rule conditions do not match sample event.');
                    } catch (e) {
                        feedbackEl.style.display = 'block';
                        feedbackEl.style.background = '#FEF2F2';
                        feedbackEl.style.color = '#991B1B';
                        feedbackEl.style.border = '1px solid #FECACA';
                        feedbackEl.textContent = 'Preview failed: ' + (e.message || e);
                    }
                });

                bodyEl.querySelector('#btn-cancel-builder').addEventListener('click', () => {
                    editingRuleId = null;
                    switchTab('rules');
                });

                bodyEl.querySelector('#auto-builder-form').addEventListener('submit', async (e) => {
                    e.preventDefault();
                    const payload = {
                        name: bodyEl.querySelector('#rule-name').value.trim(),
                        description: bodyEl.querySelector('#rule-description').value.trim(),
                        eventType: bodyEl.querySelector('#rule-event-type').value,
                        actionType: bodyEl.querySelector('#rule-action-type').value,
                        scope: bodyEl.querySelector('#rule-scope').value,
                        priority: parseInt(bodyEl.querySelector('#rule-priority').value, 10) || 10,
                        delayMinutes: parseInt(bodyEl.querySelector('#rule-delay').value, 10) || 0,
                        conditions: bodyEl.querySelector('#rule-conditions').value.trim(),
                        actionConfig: bodyEl.querySelector('#rule-action-config').value.trim()
                    };

                    try {
                        if (editingRuleId) {
                            await calendarClient.updateAutomationRule(editingRuleId, payload);
                        } else {
                            await calendarClient.createAutomationRule(payload);
                        }
                        editingRuleId = null;
                        switchTab('rules');
                    } catch (err) {
                        feedbackEl.style.display = 'block';
                        feedbackEl.style.background = '#FEF2F2';
                        feedbackEl.style.color = '#991B1B';
                        feedbackEl.style.border = '1px solid #FECACA';
                        feedbackEl.textContent = 'Failed to save rule: ' + (err.message || err);
                    }
                });

            } else if (activeTab === 'history') {
                bodyEl.innerHTML = '<div style="text-align: center; padding: 30px; color: #64748B;">Loading execution history...</div>';
                try {
                    const res = await calendarClient.getAutomationExecutions({ page: 0, size: 25 });
                    const list = res?.content || res?.data?.content || (Array.isArray(res) ? res : []);

                    bodyEl.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px;">
                            <h3 style="font-size: 1rem; font-weight: 700; color: #1E293B; margin: 0;">Recent Calendar Automation Executions</h3>
                            <button type="button" id="btn-refresh-history" class="hyrr-cal-btn hyrr-cal-btn-outline" style="font-size: 0.78rem; padding: 5px 12px;">
                                ↻ Refresh
                            </button>
                        </div>

                        ${list.length === 0 ? `
                            <div style="text-align: center; padding: 40px; color: #64748B; background: #F8FAFC; border: 1px dashed #CBD5E1; border-radius: 8px;">
                                No automation executions recorded yet.
                            </div>
                        ` : `
                            <div style="overflow-x: auto;">
                                <table style="width: 100%; border-collapse: collapse; font-size: 0.82rem; text-align: left;">
                                    <thead>
                                        <tr style="background: #F8FAFC; border-bottom: 1px solid #E2E8F0; color: #475569;">
                                            <th style="padding: 10px 12px; font-weight: 600;">Time</th>
                                            <th style="padding: 10px 12px; font-weight: 600;">Rule / Action</th>
                                            <th style="padding: 10px 12px; font-weight: 600;">Event ID</th>
                                            <th style="padding: 10px 12px; font-weight: 600;">Status</th>
                                            <th style="padding: 10px 12px; font-weight: 600;">Attempts</th>
                                            <th style="padding: 10px 12px; font-weight: 600;">Details / Failure</th>
                                            <th style="padding: 10px 12px; font-weight: 600; text-align: right;">Action</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        ${list.map(ex => {
                                            let badgeStyle = 'background: #EFF6FF; color: #2563EB;';
                                            if (ex.status === 'SUCCESS') badgeStyle = 'background: #DCFCE7; color: #15803D;';
                                            else if (ex.status === 'FAILED') badgeStyle = 'background: #FEF2F2; color: #B91C1C;';
                                            else if (ex.status === 'RETRYING') badgeStyle = 'background: #FFFBEB; color: #B45309;';

                                            return `
                                                <tr style="border-bottom: 1px solid #F1F5F9;">
                                                    <td style="padding: 10px 12px; color: #64748B;">${ex.createdAt ? ex.createdAt.replace('T', ' ').slice(0, 19) : '-'}</td>
                                                    <td style="padding: 10px 12px;">
                                                        <div style="font-weight: 600; color: #1E293B;">Rule #${ex.ruleId || '-'}</div>
                                                        <div style="font-size: 0.72rem; color: #64748B;">${this.escapeHtml(ex.actionType || '-')}</div>
                                                    </td>
                                                    <td style="padding: 10px 12px; font-family: monospace; font-size: 0.72rem; color: #475569;">
                                                        ${this.escapeHtml((ex.eventId || '').slice(0, 14))}...
                                                    </td>
                                                    <td style="padding: 10px 12px;">
                                                        <span style="${badgeStyle} font-size: 0.7rem; font-weight: 700; padding: 2px 8px; border-radius: 4px;">
                                                            ${ex.status}
                                                        </span>
                                                    </td>
                                                    <td style="padding: 10px 12px; color: #475569;">${ex.attemptCount || 1}</td>
                                                    <td style="padding: 10px 12px; color: #64748B; max-width: 200px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
                                                        ${this.escapeHtml(ex.failureReason || 'Completed successfully')}
                                                    </td>
                                                    <td style="padding: 10px 12px; text-align: right;">
                                                        ${(ex.status === 'FAILED' || ex.status === 'RETRYING') ? `
                                                            <button type="button" class="btn-retry-exec hyrr-cal-btn hyrr-cal-btn-outline" data-id="${ex.id}" style="font-size: 0.72rem; padding: 3px 8px;">
                                                                Retry
                                                            </button>
                                                        ` : (ex.status === 'PENDING' ? `
                                                            <button type="button" class="btn-cancel-exec hyrr-cal-btn hyrr-cal-btn-outline" data-id="${ex.id}" style="font-size: 0.72rem; padding: 3px 8px; color: #DC2626;">
                                                                Cancel
                                                            </button>
                                                        ` : '-')}
                                                    </td>
                                                </tr>
                                            `;
                                        }).join('')}
                                    </tbody>
                                </table>
                            </div>
                        `}
                    `;

                    const refreshBtn = bodyEl.querySelector('#btn-refresh-history');
                    if (refreshBtn) refreshBtn.addEventListener('click', () => renderTab());

                    bodyEl.querySelectorAll('.btn-retry-exec').forEach(btn => {
                        btn.addEventListener('click', async (e) => {
                            const id = e.target.getAttribute('data-id');
                            try {
                                await calendarClient.retryAutomationExecution(id);
                                await renderTab();
                            } catch (err) {
                                alert('Error retrying execution: ' + (err.message || err));
                            }
                        });
                    });

                    bodyEl.querySelectorAll('.btn-cancel-exec').forEach(btn => {
                        btn.addEventListener('click', async (e) => {
                            const id = e.target.getAttribute('data-id');
                            try {
                                await calendarClient.cancelAutomationExecution(id);
                                await renderTab();
                            } catch (err) {
                                alert('Error cancelling execution: ' + (err.message || err));
                            }
                        });
                    });

                } catch (err) {
                    bodyEl.innerHTML = `<div style="padding: 24px; color: #DC2626; background: #FEF2F2; border-radius: 8px;">Failed to load executions: ${this.escapeHtml(err.message || err)}</div>`;
                }
            }
        };

        const switchTab = (tab) => {
            activeTab = tab;
            mount.querySelectorAll('.hyrr-admin-tab-btn').forEach(b => {
                const isCurrent = b.getAttribute('data-tab') === tab;
                b.classList.toggle('active', isCurrent);
                b.style.borderBottom = isCurrent ? '2px solid #4F46E5' : 'none';
                b.style.color = isCurrent ? '#4F46E5' : '#64748B';
            });
            renderTab();
        };

        mount.querySelectorAll('.hyrr-admin-tab-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                editingRuleId = null;
                switchTab(btn.getAttribute('data-tab'));
            });
        });

        await renderTab();
    }

    escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
}

if (typeof window !== 'undefined') {
    window.CalendarView = CalendarView;
}
