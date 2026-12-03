import { authAdapter } from '/js/api/adapters/auth.adapter.js';

function formatSignedIn(value) {
    if (!value) return 'Sign-in time unavailable';
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? 'Sign-in time unavailable' : date.toLocaleString();
}

function appendSessionDetail(container, label, value) {
    if (!value) return;
    const detail = document.createElement('p');
    detail.className = 'st-session-detail-line';
    const labelElement = document.createElement('strong');
    labelElement.textContent = `${label}: `;
    detail.append(labelElement, document.createTextNode(value));
    container.appendChild(detail);
}

function renderSession(session, list) {
    const card = document.createElement('article');
    card.className = 'st-session-card';

    const topRow = document.createElement('div');
    topRow.className = 'st-session-top-row';
    const status = document.createElement('span');
    status.className = 'st-session-time';
    status.textContent = session.current ? 'This session · Active now' : `${session.status || 'Active'} session`;
    topRow.appendChild(status);

    if (session.current) {
        const currentBadge = document.createElement('span');
        currentBadge.className = 'st-session-time';
        currentBadge.textContent = 'Current session';
        topRow.appendChild(currentBadge);
    } else {
        const revokeButton = document.createElement('button');
        revokeButton.type = 'button';
        revokeButton.className = 'st-link-end-session';
        revokeButton.dataset.sessionId = String(session.id);
        revokeButton.setAttribute('aria-label', `Sign out ${session.device || 'another browser session'}`);
        revokeButton.textContent = 'End session';
        topRow.appendChild(revokeButton);
    }

    const details = document.createElement('div');
    details.className = 'st-session-details';
    appendSessionDetail(details, 'Browser or device', session.device || 'Unknown device');
    appendSessionDetail(details, 'Sign-in IP', session.ip || 'Unavailable');
    appendSessionDetail(details, 'Signed in', formatSignedIn(session.lastActiveIso));

    card.append(topRow, details);
    list.appendChild(card);
}

export function initActiveSessionsForm(onBackCallback) {
    const backButton = document.getElementById('btn-back-active-sessions');
    const refreshButton = document.getElementById('btn-refresh-sessions');
    const endAllButton = document.getElementById('btn-end-all-sessions');
    const count = document.getElementById('session-count');
    const status = document.getElementById('sessions-status');
    const list = document.getElementById('session-items-wrap');
    if (!list || !status || !count || !endAllButton) return;

    let isMutating = false;
    const setStatus = (message, isError = false) => {
        status.textContent = message;
        status.setAttribute('role', isError ? 'alert' : 'status');
    };

    const loadSessions = async () => {
        list.replaceChildren();
        count.textContent = 'Loading active sessions…';
        endAllButton.disabled = true;
        setStatus('Loading your active sessions…');
        try {
            const response = await authAdapter.getSessions();
            if (!response?.success || !Array.isArray(response.data)) {
                throw new Error(response?.message || 'Could not load active sessions.');
            }
            const sessions = response.data;
            const otherCount = sessions.filter((session) => !session.current).length;
            count.textContent = `${sessions.length} active ${sessions.length === 1 ? 'session' : 'sessions'}`;
            endAllButton.disabled = otherCount === 0;
            if (sessions.length === 0) {
                setStatus('No active sessions were returned for this account.');
                return true;
            }
            sessions.forEach((session) => renderSession(session, list));
            setStatus(otherCount === 0
                ? 'Only this browser is currently signed in.'
                : `${otherCount} other ${otherCount === 1 ? 'session is' : 'sessions are'} available to sign out.`);
            return true;
        } catch (error) {
            count.textContent = 'Active sessions unavailable';
            setStatus(error instanceof Error ? error.message : 'Could not load active sessions.', true);
            return false;
        }
    };

    if (backButton) backButton.addEventListener('click', () => onBackCallback?.());
    if (refreshButton) refreshButton.addEventListener('click', () => {
        if (!isMutating) loadSessions();
    });

    list.addEventListener('click', async (event) => {
        if (!(event.target instanceof Element)) return;
        const button = event.target.closest('button[data-session-id]');
        if (!button || isMutating) return;
        if (!window.confirm('Sign out this browser session? It will need to sign in again.')) return;

        isMutating = true;
        button.disabled = true;
        endAllButton.disabled = true;
        if (refreshButton) refreshButton.disabled = true;
        try {
            const response = await authAdapter.revokeSession(button.dataset.sessionId);
            if (!response?.success) throw new Error(response?.message || 'Could not sign out this session.');
            if (await loadSessions()) setStatus('The selected session was signed out.');
        } catch (error) {
            setStatus(error instanceof Error ? error.message : 'Could not sign out this session.', true);
            button.disabled = false;
            endAllButton.disabled = !list.querySelector('button[data-session-id]');
        } finally {
            isMutating = false;
            if (refreshButton) refreshButton.disabled = false;
        }
    });

    endAllButton.addEventListener('click', async () => {
        if (isMutating || endAllButton.disabled) return;
        if (!window.confirm('Sign out all other browsers? This browser will remain signed in.')) return;

        isMutating = true;
        endAllButton.disabled = true;
        if (refreshButton) refreshButton.disabled = true;
        try {
            const response = await authAdapter.revokeAllOtherSessions();
            if (!response?.success) throw new Error(response?.message || 'Could not sign out other sessions.');
            if (await loadSessions()) setStatus('All other sessions were signed out. This browser remains active.');
        } catch (error) {
            setStatus(error instanceof Error ? error.message : 'Could not sign out other sessions.', true);
            endAllButton.disabled = !list.querySelector('button[data-session-id]');
        } finally {
            isMutating = false;
            if (refreshButton) refreshButton.disabled = false;
        }
    });

    loadSessions();
}
