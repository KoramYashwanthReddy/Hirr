import { passportApi } from './passport.api.js';

let passportData = null;

document.addEventListener('DOMContentLoaded', () => {
    initPassportPage();
});

async function initPassportPage() {
    setupEventListeners();
    await loadPassportData();
}

function setupEventListeners() {
    // Export JSON
    document.getElementById('btnExportPassport')?.addEventListener('click', handleExportPassport);

    // Cover Letter Modal
    document.getElementById('btnNewCoverLetter')?.addEventListener('click', () => openCoverLetterModal());
    document.getElementById('btnCloseCoverLetterModal')?.addEventListener('click', closeCoverLetterModal);
    document.getElementById('btnCancelCoverLetter')?.addEventListener('click', closeCoverLetterModal);
    document.getElementById('coverLetterForm')?.addEventListener('submit', handleSaveCoverLetter);

    // Reusable Answer Modal
    document.getElementById('btnNewAnswer')?.addEventListener('click', () => openAnswerModal());
    document.getElementById('btnCloseAnswerModal')?.addEventListener('click', closeAnswerModal);
    document.getElementById('btnCancelAnswer')?.addEventListener('click', closeAnswerModal);
    document.getElementById('reusableAnswerForm')?.addEventListener('submit', handleSaveAnswer);
}

async function loadPassportData() {
    try {
        const response = await passportApi.getPassport();
        passportData = response.data || response;
        renderPassport();
    } catch (err) {
        console.error('Failed to load Career Passport data:', err);
    }
}

function renderPassport() {
    if (!passportData) return;

    // Render Completeness
    const pct = passportData.completeness?.totalPercentage || passportData.completeness?.percentage || 0;
    const completenessVal = document.getElementById('completenessPercentage');
    const completenessFill = document.getElementById('completenessFill');
    const completenessTips = document.getElementById('completenessTips');

    if (completenessVal) completenessVal.textContent = `${pct}%`;
    if (completenessFill) completenessFill.style.width = `${pct}%`;

    if (completenessTips) {
        const missing = passportData.completeness?.missingSections;
        if (missing && missing.length > 0) {
            completenessTips.textContent = `Recommended next step: Complete ${missing[0].name || missing[0]} to strengthen your kit.`;
        } else {
            completenessTips.textContent = '🎉 Your Career Passport profile meets enterprise completion standards!';
        }
    }

    // Render Snapshot
    const profile = passportData.profile || {};
    setElText('snapFullName', profile.fullName || `${profile.firstName || ''} ${profile.lastName || ''}`.trim() || '—');
    setElText('snapHeadline', profile.headline || '—');
    setElText('snapCurrentTitle', profile.currentJobTitle || '—');
    setElText('snapExperience', profile.totalYearsOfExperience != null ? `${profile.totalYearsOfExperience} years` : '—');
    setElText('snapContact', `${profile.email || ''} ${profile.phone ? '• ' + profile.phone : ''}`.trim() || '—');
    setElText('snapLocation', `${profile.city || ''} ${profile.country ? ', ' + profile.country : ''}`.trim() || '—');

    const visibilityPill = document.getElementById('profileVisibilityPill');
    if (visibilityPill) {
        visibilityPill.textContent = passportData.visibility || 'PRIVATE';
    }

    // Render Resumes
    renderResumes(passportData.resumes || []);

    // Render Cover Letters
    renderCoverLetters(passportData.coverLetters || []);

    // Render Reusable Answers
    renderReusableAnswers(passportData.reusableAnswers || []);
}

function setElText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function renderResumes(resumes) {
    const container = document.getElementById('resumesListContainer');
    if (!container) return;

    if (!resumes || resumes.length === 0) {
        container.innerHTML = '<div class="empty-placeholder">No resumes uploaded yet. Upload a primary resume to streamline applications.</div>';
        return;
    }

    container.innerHTML = resumes.map(r => `
        <div class="item-card">
            <div class="item-main">
                <div class="item-title-row">
                    <span class="item-title">📄 ${escapeHtml(r.originalFilename || 'Resume.pdf')}</span>
                    ${r.primary ? '<span class="item-badge item-badge-primary">PRIMARY</span>' : ''}
                    ${r.version ? `<span class="item-badge">v${r.version}</span>` : ''}
                </div>
                <div class="item-meta">
                    ${r.fileSize ? formatBytes(r.fileSize) : ''} ${r.updatedAt ? '• Updated ' + formatDate(r.updatedAt) : ''}
                </div>
            </div>
            <div class="item-actions">
                ${r.downloadUri ? `<a href="${r.downloadUri}" class="btn-icon" download>Download</a>` : ''}
            </div>
        </div>
    `).join('');
}

function renderCoverLetters(letters) {
    const container = document.getElementById('coverLettersContainer');
    if (!container) return;

    if (!letters || letters.length === 0) {
        container.innerHTML = '<div class="empty-placeholder">No saved cover letters. Create customized pitch drafts to reuse across roles.</div>';
        return;
    }

    container.innerHTML = letters.map(l => `
        <div class="item-card">
            <div class="item-main">
                <div class="item-title-row">
                    <span class="item-title">✉️ ${escapeHtml(l.title)}</span>
                    ${l.isDefault ? '<span class="item-badge item-badge-default">DEFAULT</span>' : ''}
                </div>
                <div class="item-preview">${escapeHtml(l.content)}</div>
                <div class="item-meta" style="margin-top:6px;">
                    Last edited ${formatDate(l.updatedAt || l.createdAt)}
                </div>
            </div>
            <div class="item-actions">
                ${!l.isDefault ? `<button class="btn-icon" onclick="window.makeLetterDefault(${l.id})">Set Default</button>` : ''}
                <button class="btn-icon" onclick="window.editCoverLetter(${l.id})">Edit</button>
                <button class="btn-icon" onclick="window.deleteCoverLetter(${l.id})">Delete</button>
            </div>
        </div>
    `).join('');
}

function renderReusableAnswers(answers) {
    const container = document.getElementById('reusableAnswersContainer');
    if (!container) return;

    if (!answers || answers.length === 0) {
        container.innerHTML = '<div class="empty-placeholder">No reusable form answers saved yet. Add answers for work authorization, notice periods, or salary expectations.</div>';
        return;
    }

    container.innerHTML = answers.map(a => `
        <div class="answer-card">
            <div style="display:flex; justify-content:space-between; align-items:center;">
                <span class="answer-key">${escapeHtml(a.questionKey)}</span>
                <button class="btn-icon" style="color:#ef4444;" onclick="window.deleteAnswer(${a.id})">&times; Delete</button>
            </div>
            ${a.questionLabel ? `<div class="answer-label">${escapeHtml(a.questionLabel)}</div>` : ''}
            <div class="answer-text">${escapeHtml(a.answerText)}</div>
        </div>
    `).join('');
}

async function handleExportPassport() {
    try {
        const response = await passportApi.exportPassport();
        const exportData = response.data || response;
        const blob = new Blob([JSON.stringify(exportData, null, 2)], { type: 'application/json' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `career-passport-export-${new Date().toISOString().slice(0, 10)}.json`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);
    } catch (err) {
        alert('Failed to export Career Passport data.');
    }
}

// Global modal helpers
window.makeLetterDefault = async function(id) {
    try {
        await passportApi.setDefaultCoverLetter(id);
        await loadPassportData();
    } catch (err) {
        alert('Failed to set default cover letter.');
    }
};

window.editCoverLetter = function(id) {
    const letter = (passportData.coverLetters || []).find(l => l.id === id);
    if (!letter) return;
    openCoverLetterModal(letter);
};

window.deleteCoverLetter = async function(id) {
    if (!confirm('Are you sure you want to delete this saved cover letter?')) return;
    try {
        await passportApi.deleteCoverLetter(id);
        await loadPassportData();
    } catch (err) {
        alert('Failed to delete cover letter.');
    }
};

window.deleteAnswer = async function(id) {
    if (!confirm('Delete this reusable application answer?')) return;
    try {
        await passportApi.deleteReusableAnswer(id);
        await loadPassportData();
    } catch (err) {
        alert('Failed to delete answer.');
    }
};

function openCoverLetterModal(letter = null) {
    const modal = document.getElementById('coverLetterModal');
    const titleEl = document.getElementById('coverLetterModalTitle');
    const idInput = document.getElementById('editCoverLetterId');
    const titleInput = document.getElementById('coverLetterTitle');
    const contentInput = document.getElementById('coverLetterContent');
    const defaultCheck = document.getElementById('coverLetterIsDefault');

    if (letter) {
        titleEl.textContent = 'Edit Cover Letter';
        idInput.value = letter.id;
        titleInput.value = letter.title || '';
        contentInput.value = letter.content || '';
        defaultCheck.checked = !!letter.isDefault;
    } else {
        titleEl.textContent = 'New Cover Letter Draft';
        idInput.value = '';
        titleInput.value = '';
        contentInput.value = '';
        defaultCheck.checked = false;
    }

    modal.classList.remove('hidden');
}

function closeCoverLetterModal() {
    document.getElementById('coverLetterModal')?.classList.add('hidden');
}

async function handleSaveCoverLetter(e) {
    e.preventDefault();
    const id = document.getElementById('editCoverLetterId')?.value;
    const title = document.getElementById('coverLetterTitle')?.value;
    const content = document.getElementById('coverLetterContent')?.value;
    const isDefault = document.getElementById('coverLetterIsDefault')?.checked;

    const payload = { title, content, isDefault };

    try {
        if (id) {
            await passportApi.updateCoverLetter(id, payload);
        } else {
            await passportApi.createCoverLetter(payload);
        }
        closeCoverLetterModal();
        await loadPassportData();
    } catch (err) {
        alert('Failed to save cover letter.');
    }
}

function openAnswerModal() {
    document.getElementById('reusableAnswerModal')?.classList.remove('hidden');
    document.getElementById('reusableAnswerForm')?.reset();
}

function closeAnswerModal() {
    document.getElementById('reusableAnswerModal')?.classList.add('hidden');
}

async function handleSaveAnswer(e) {
    e.preventDefault();
    const questionKey = document.getElementById('answerQuestionKey')?.value;
    const questionLabel = document.getElementById('answerQuestionLabel')?.value;
    const category = document.getElementById('answerCategory')?.value;
    const answerText = document.getElementById('answerText')?.value;

    try {
        await passportApi.saveReusableAnswer({ questionKey, questionLabel, category, answerText });
        closeAnswerModal();
        await loadPassportData();
    } catch (err) {
        alert('Failed to save reusable answer.');
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function formatBytes(bytes) {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i];
}

function formatDate(isoStr) {
    if (!isoStr) return '';
    try {
        const d = new Date(isoStr);
        return d.toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' });
    } catch {
        return isoStr;
    }
}

