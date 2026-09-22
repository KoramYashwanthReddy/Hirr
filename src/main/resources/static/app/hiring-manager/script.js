import { hiringManagerApi, authApi } from './api.js';
import { storage } from '/js/core/storage.js';
import '/js/core/logout-guard.js';

function verifyAuth() {
    const token = storage.getToken();
    if (!token) {
        try { storage.clearAuth(); } catch(e) {}
        // window.location.replace('/auth/login/');
        window.location.replace('/auth/login/');
        return false;
    }
    return true;
}

if (!verifyAuth()) {
    throw new Error("Unauthenticated: redirecting to login");
}

window.addEventListener('pageshow', (event) => {
    if (event.persisted || !storage.getToken()) {
        verifyAuth();
    }
});

async function initHiringManagerModule() {
    if (!verifyAuth()) return;
    const user = storage.getUser();
    if (user) {
        document.getElementById('user-info').innerText = `${user.email} (${user.role})`;
    }

    try {
        const statsRes = await hiringManagerApi.getDashboard();
        if (statsRes.success && statsRes.data) {
            document.getElementById('stat-positions').innerText = statsRes.data.openPositions || 0;
            document.getElementById('stat-pending').innerText = statsRes.data.pendingReviews || 0;
            document.getElementById('stat-interviews').innerText = statsRes.data.totalInterviews || 0;
        }

        const appsRes = await hiringManagerApi.getApplications(0, 10);
        if (appsRes.success && appsRes.data && appsRes.data.content) {
            const tbody = document.getElementById('candidates-body');
            if (appsRes.data.content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="5" style="text-align:center;">No candidates to review</td></tr>';
            } else {
                tbody.innerHTML = appsRes.data.content.map(a => `
                    <tr>
                        <td>#${a.id}</td>
                        <td><strong>${a.jobTitle}</strong></td>
                        <td>${a.companyName}</td>
                        <td>${a.status}</td>
                        <td>
                            <button class="btn-amber" onclick="makeDecision(${a.id})">Make Decision</button>
                        </td>
                    </tr>
                `).join('');
            }
        }
    } catch (e) {
        console.error('Failed to load hiring manager data:', e);
    }

    window.makeDecision = async (id) => {
        const status = prompt('Enter Decision (SHORTLISTED, OFFER, HIRED, REJECTED):', 'SHORTLISTED');
        if (!status) return;
        const feedback = prompt('Enter Feedback Notes:', 'Reviewed by Hiring Manager');

        try {
            const res = await hiringManagerApi.submitDecision(id, status.toUpperCase(), feedback);
            if (res.success) {
                alert('Decision saved successfully!');
                window.location.reload();
            } else {
                alert('Error: ' + res.message);
            }
        } catch (e) {
            alert('Failed to submit decision: ' + e.message);
        }
    };
};

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initHiringManagerModule);
} else {
    initHiringManagerModule();
}
