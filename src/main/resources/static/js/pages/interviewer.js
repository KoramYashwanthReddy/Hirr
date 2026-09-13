import { interviewerApi } from '../api/interviewer-api.js';
import { storage } from '../core/storage.js';

document.addEventListener('DOMContentLoaded', async () => {
    const user = storage.getUser();
    if (user) {
        document.getElementById('user-info').innerText = `${user.email} (${user.role})`;
    }

    try {
        const statsRes = await interviewerApi.getDashboard();
        if (statsRes.success && statsRes.data) {
            document.getElementById('stat-assigned').innerText = statsRes.data.assignedInterviews || 0;
            document.getElementById('stat-pending').innerText = statsRes.data.pendingEvaluations || 0;
        }

        const interviewsRes = await interviewerApi.getMyInterviews(0, 10);
        if (interviewsRes.success && interviewsRes.data && interviewsRes.data.content) {
            const tbody = document.getElementById('interviews-body');
            if (interviewsRes.data.content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;">No assigned interviews found</td></tr>';
            } else {
                tbody.innerHTML = interviewsRes.data.content.map(i => `
                    <tr>
                        <td>#${i.id}</td>
                        <td><strong>${i.round}</strong></td>
                        <td>${i.interviewType}</td>
                        <td>${new Date(i.scheduledAt).toLocaleString()}</td>
                        <td>${i.status}</td>
                        <td>
                            <button class="btn-purple" onclick="submitEval(${i.id})">Submit Scorecard</button>
                        </td>
                    </tr>
                `).join('');
            }
        }
    } catch (e) {
        console.error('Failed to load interviewer data:', e);
    }

    window.submitEval = async (id) => {
        const tech = prompt('Technical Score (1-5):', '4');
        if (!tech) return;
        const comm = prompt('Communication Score (1-5):', '4');
        const prob = prompt('Problem Solving Score (1-5):', '4');
        const rec = prompt('Recommendation (STRONG_HIRE, HIRE, HOLD, NO_HIRE):', 'HIRE');
        if (!rec) return;
        const feedback = prompt('Feedback comments:', 'Solid technical background.');

        try {
            const res = await interviewerApi.submitEvaluation(id, {
                technicalScore: parseInt(tech),
                communicationScore: parseInt(comm),
                problemSolvingScore: parseInt(prob),
                recommendation: rec.toUpperCase(),
                feedback
            });
            if (res.success) {
                alert('Evaluation scorecard submitted successfully!');
                window.location.reload();
            } else {
                alert('Error: ' + res.message);
            }
        } catch (e) {
            alert('Failed to submit evaluation: ' + e.message);
        }
    };
});
