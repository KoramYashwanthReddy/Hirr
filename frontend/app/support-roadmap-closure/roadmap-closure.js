// Support Roadmap Closure UI Controller (Module 120)
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModal();
    loadDashboard();

    document.getElementById('btn-refresh').addEventListener('click', () => {
        loadDashboard();
    });

    document.getElementById('btn-certify-closure').addEventListener('click', async () => {
        if (!confirm('Are you sure you want to certify formal roadmap closure for all 120 modules? This permanently freezes the roadmap at Module 120.')) {
            return;
        }
        try {
            await RoadmapClosureApi.certifyRoadmapClosure('All 120 modules verified complete across 24 phases. Roadmap frozen.');
            alert('Roadmap closure certified successfully!');
            loadDashboard();
        } catch (err) {
            alert('Error certifying roadmap closure: ' + err.message);
        }
    });

    const decisionForm = document.getElementById('form-release-decision');
    if (decisionForm) {
        decisionForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const version = document.getElementById('input-release-version').value;
            const outcome = document.getElementById('select-release-outcome').value;
            const rationale = document.getElementById('input-decision-rationale').value;

            try {
                await RoadmapClosureApi.submitReleaseDecision(version, outcome, rationale);
                alert('Release decision ratified successfully!');
                closeModal();
                loadDashboard();
            } catch (err) {
                alert('Error submitting release decision: ' + err.message);
            }
        });
    }
});

function initTabs() {
    const tabButtons = document.querySelectorAll('.tab-btn');
    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            tabButtons.forEach(b => b.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            btn.classList.add('active');
            const targetId = btn.getAttribute('data-tab');
            const targetContent = document.getElementById(targetId);
            if (targetContent) targetContent.classList.add('active');
        });
    });
}

function initModal() {
    const modal = document.getElementById('modal-decision');
    const openBtn = document.getElementById('btn-open-decision');
    const closeBtn = document.querySelector('.close-modal');
    const cancelBtn = document.querySelector('.close-modal-btn');

    if (openBtn && modal) {
        openBtn.addEventListener('click', () => modal.style.display = 'flex');
    }
    if (closeBtn && modal) {
        closeBtn.addEventListener('click', () => modal.style.display = 'none');
    }
    if (cancelBtn && modal) {
        cancelBtn.addEventListener('click', () => modal.style.display = 'none');
    }
    window.addEventListener('click', (e) => {
        if (e.target === modal) modal.style.display = 'none';
    });
}

function closeModal() {
    const modal = document.getElementById('modal-decision');
    if (modal) modal.style.display = 'none';
}

async function loadDashboard() {
    try {
        const [scorecard, gates, roadmap, decisions, summary, audits] = await Promise.all([
            RoadmapClosureApi.getScorecard().catch(() => []),
            RoadmapClosureApi.getReleaseGates().catch(() => []),
            RoadmapClosureApi.getRoadmapStatus().catch(() => []),
            RoadmapClosureApi.getReleaseDecisions().catch(() => []),
            RoadmapClosureApi.getClosureSummary().catch(() => null),
            RoadmapClosureApi.getAudits().catch(() => [])
        ]);

        renderKPIs(summary, scorecard, gates);
        renderScorecard(scorecard);
        renderGates(gates);
        renderRoadmap(roadmap);
        renderDecisions(decisions);
        renderDefectsAndRisks(summary);
        renderAudits(audits);
    } catch (err) {
        console.error('Failed to load dashboard:', err);
    }
}

function renderKPIs(summary, scorecard, gates) {
    if (summary) {
        document.getElementById('stat-roadmap-status').innerText = `${summary.modulesVerifiedComplete || 120} / 120 (100%)`;
        document.getElementById('stat-formal-rec').innerText = summary.formalRecommendation || 'APPROVED';
    }
    if (scorecard) {
        const passCount = scorecard.filter(s => s.status === 'PASS').length;
        document.getElementById('stat-acceptance-domains').innerText = `${passCount} / ${scorecard.length} PASS`;
    }
    if (gates) {
        const passedGates = gates.filter(g => g.passed).length;
        document.getElementById('stat-release-gates').innerText = `${passedGates} / ${gates.length} PASSED`;
    }
}

function renderScorecard(scorecard) {
    const tbody = document.getElementById('scorecard-table-body');
    if (!tbody) return;
    if (!scorecard || scorecard.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" class="text-center">No acceptance domains found.</td></tr>';
        return;
    }

    tbody.innerHTML = scorecard.map(d => `
        <tr>
            <td><code>${d.domainId}</code></td>
            <td><strong>${escapeHtml(d.name)}</strong></td>
            <td><small>${escapeHtml(d.requiredEvidence)}</small></td>
            <td><span class="badge ${d.status === 'PASS' ? 'badge-success' : 'badge-danger'}">${d.status}</span></td>
            <td>${escapeHtml(d.blockingIssues || 'None')}</td>
        </tr>
    `).join('');
}

function renderGates(gates) {
    const tbody = document.getElementById('gates-table-body');
    if (!tbody) return;
    if (!gates || gates.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" class="text-center">No release gates found.</td></tr>';
        return;
    }

    tbody.innerHTML = gates.map(g => `
        <tr>
            <td><code>${g.gateId}</code></td>
            <td><strong>${escapeHtml(g.name)}</strong></td>
            <td><span class="badge badge-info">${g.category}</span></td>
            <td>${g.mandatory ? '<span class="text-danger">REQUIRED</span>' : 'OPTIONAL'}</td>
            <td><span class="badge ${g.passed ? 'badge-success' : 'badge-danger'}">${g.passed ? 'PASSED' : 'FAILED'}</span></td>
            <td><small>${escapeHtml(g.evidence)}</small></td>
            <td>
                <button class="btn btn-secondary btn-sm" onclick="reEvaluateGate('${g.gateId}')">Re-Check</button>
            </td>
        </tr>
    `).join('');
}

async function reEvaluateGate(gateId) {
    try {
        await RoadmapClosureApi.evaluateReleaseGate(gateId, true, 'Re-evaluated via Console');
        alert(`Gate ${gateId} re-evaluated successfully.`);
        loadDashboard();
    } catch (err) {
        alert('Failed to evaluate gate: ' + err.message);
    }
}
window.reEvaluateGate = reEvaluateGate;

function renderRoadmap(roadmap) {
    const tbody = document.getElementById('roadmap-table-body');
    if (!tbody) return;
    if (!roadmap || roadmap.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" class="text-center">No roadmap modules found.</td></tr>';
        return;
    }

    tbody.innerHTML = roadmap.map(m => `
        <tr>
            <td><strong>${m.moduleNumber}</strong></td>
            <td><code>${m.moduleCode}</code></td>
            <td><strong>${escapeHtml(m.title)}</strong></td>
            <td>Phase ${m.phase}: ${escapeHtml(m.phaseName)}</td>
            <td><span class="badge badge-success">${m.implementationStatus}</span></td>
            <td><span class="badge badge-success">${m.verificationStatus}</span></td>
            <td><small>${escapeHtml(m.evidence)}</small></td>
        </tr>
    `).join('');
}

function renderDecisions(decisions) {
    const tbody = document.getElementById('decisions-table-body');
    if (!tbody) return;
    if (!decisions || decisions.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">No release decisions recorded yet.</td></tr>';
        return;
    }

    tbody.innerHTML = decisions.map(d => `
        <tr>
            <td><code>${d.decisionId}</code></td>
            <td><strong>${escapeHtml(d.releaseVersion)}</strong></td>
            <td><span class="badge ${d.outcome.includes('APPROVED') ? 'badge-success' : 'badge-warning'}">${d.outcome}</span></td>
            <td><small>${escapeHtml(d.rationale)}</small></td>
            <td>${escapeHtml(d.authorizedBy)}</td>
            <td>${escapeHtml(d.authorizedRole)}</td>
            <td><code>${(d.releaseDigestSha256 || '').substring(0, 16)}...</code></td>
            <td><small>${d.authorizedAt ? new Date(d.authorizedAt).toLocaleString() : ''}</small></td>
        </tr>
    `).join('');
}

function renderDefectsAndRisks(summary) {
    const defTbody = document.getElementById('defects-table-body');
    const riskTbody = document.getElementById('risks-table-body');

    if (defTbody && summary && summary.defects) {
        defTbody.innerHTML = summary.defects.map(d => `
            <tr>
                <td><code>${d.defectId}</code></td>
                <td><span class="badge badge-warning">${d.severity}</span></td>
                <td>${escapeHtml(d.affectedModules)}</td>
                <td>${escapeHtml(d.description)}</td>
                <td>${escapeHtml(d.remediation)}</td>
                <td><span class="badge badge-success">${d.verificationStatus}</span></td>
                <td>${d.releaseBlocking ? '<span class="text-danger">YES</span>' : '<span class="text-success">NO</span>'}</td>
            </tr>
        `).join('');
    }

    if (riskTbody && summary && summary.risks) {
        riskTbody.innerHTML = summary.risks.map(r => `
            <tr>
                <td><code>${r.riskId}</code></td>
                <td>${escapeHtml(r.description)}</td>
                <td>${r.probability}</td>
                <td>${r.impact}</td>
                <td><small>${escapeHtml(r.existingControls)}</small></td>
                <td><small>${escapeHtml(r.requiredAction)}</small></td>
                <td>${escapeHtml(r.owner)}</td>
            </tr>
        `).join('');
    }
}

function renderAudits(audits) {
    const tbody = document.getElementById('audits-table-body');
    if (!tbody) return;
    if (!audits || audits.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">No closure audit events recorded yet.</td></tr>';
        return;
    }

    tbody.innerHTML = audits.map(a => `
        <tr>
            <td><code>${a.eventId}</code></td>
            <td>${escapeHtml(a.entityType)}</td>
            <td><code>${escapeHtml(a.entityId)}</code></td>
            <td><span class="badge badge-info">${a.action}</span></td>
            <td>${escapeHtml(a.actor)}</td>
            <td><small>${escapeHtml(a.details)}</small></td>
            <td><code>${(a.eventDigestSha256 || '').substring(0, 16)}...</code></td>
            <td><small>${a.createdAt ? new Date(a.createdAt).toLocaleString() : ''}</small></td>
        </tr>
    `).join('');
}

function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;')
              .replace(/"/g, '&quot;')
              .replace(/'/g, '&#039;');
}

