/**
 * User Profile Main Controller
 * Handles UI logic, event listeners, and data binding for core profile sections:
 * Analytics, About, Featured, Experience, Education, Projects, Certifications, Skills, Resume.
 *
 * File: src/main/resources/static/app/user/profile/user-profile-main/profile-main.js
 */

import { profileApi } from '../profile.api.js';
import { openCareerBreakModal } from '../career-break-modal/career-break-modal.js';

let isMainLoaded = false;

export async function initProfileMain() {
    console.log('[Profile Main] Initializing...');
    await ensureProfileMainHtml();
    bindProfileMainEvents();
    await loadProfileMainData();
}

async function ensureProfileMainHtml() {
    const topContainer = document.getElementById('pf-main-top-container');
    const bottomContainer = document.getElementById('pf-main-bottom-container');

    if (isMainLoaded && topContainer?.children.length > 0) return;

    try {
        const response = await fetch('/app/user/profile/user-profile-main/profile-main.html');
        if (response.ok) {
            const html = await response.text();
            const temp = document.createElement('div');
            temp.innerHTML = html;

            const topWrap = temp.querySelector('#pf-main-top-wrap');
            const bottomWrap = temp.querySelector('#pf-main-bottom-wrap');

            if (topContainer && topWrap) {
                topContainer.innerHTML = '';
                topContainer.appendChild(topWrap);
            }
            if (bottomContainer && bottomWrap) {
                bottomContainer.innerHTML = '';
                bottomContainer.appendChild(bottomWrap);
            }

            isMainLoaded = true;
        }
    } catch (err) {
        console.error('[Profile Main] Failed to load HTML template:', err);
    }
}

function bindProfileMainEvents() {
    document.getElementById('btn-show-analytics')?.addEventListener('click', (e) => {
        e.preventDefault();
        const statsCard = document.querySelector('.pf-premium-sidebar-card');
        if (statsCard) statsCard.scrollIntoView({ behavior: 'smooth' });
    });

    document.getElementById('btn-add-career-break')?.addEventListener('click', () => {
        openCareerBreakModal();
    });
}

export async function loadProfileMainData() {
    try {
        const res = await profileApi.getProfile();
        if (res && res.data) {
            renderProfileMain(res.data);
        }
    } catch (err) {
        console.warn('[Profile Main] Unable to fetch profile main data from DB:', err);
    }
}

export function renderProfileMain(data) {
    if (!data) return;

    // 1. About
    const aboutEl = document.getElementById('pf-about-text-el');
    const aboutCard = document.getElementById('sec-about');
    const compTitle = document.getElementById('pf-competencies-title');
    const compContainer = document.getElementById('pf-competencies-container');
    const aboutText = data.aboutSummary || data.about;

    if (aboutCard) {
        if (aboutText && aboutText.trim().length > 0) {
            if (aboutEl) aboutEl.textContent = aboutText;
            aboutCard.style.display = 'block';

            if (data.skills && data.skills.length > 0 && compContainer) {
                const topSkills = data.skills.slice(0, 6);
                compContainer.innerHTML = topSkills.map(s => {
                    const name = typeof s === 'string' ? s : (s.skillName || s.name || '');
                    return `<span class="pf-chip">${escapeHtml(name)}</span>`;
                }).join('');
                if (compTitle) compTitle.style.display = 'block';
                compContainer.style.display = 'flex';
            } else {
                if (compTitle) compTitle.style.display = 'none';
                if (compContainer) compContainer.style.display = 'none';
            }
        } else {
            aboutCard.style.display = 'none';
        }
    }

    // 2. Resume & ATS Score
    const resumeCard = document.getElementById('sec-resume');
    const resumeFilenameEl = document.getElementById('pf-resume-filename');
    const resumeDateEl = document.getElementById('pf-resume-date');
    const resumeDoc = (data.documents && data.documents.find(d => (d.category && d.category.toUpperCase() === 'RESUME') || d.primary)) || (data.documents && data.documents[0]);
    const resumeUrl = data.resumeUrl || data.resumeFilename || (resumeDoc && (resumeDoc.fileDownloadUri || resumeDoc.fileName));
    if (resumeCard) {
        if (resumeUrl && String(resumeUrl).trim().length > 0) {
            const fileName = (resumeDoc && (resumeDoc.originalFileName || resumeDoc.fileName)) || data.resumeFilename || 'Uploaded_Resume.pdf';
            if (resumeFilenameEl) resumeFilenameEl.textContent = fileName;
            if (resumeDateEl) resumeDateEl.textContent = (resumeDoc && resumeDoc.createdAt) ? `uploaded ${new Date(resumeDoc.createdAt).toLocaleDateString()}` : (data.resumeUpdatedDate ? `updated ${data.resumeUpdatedDate}` : 'Active resume');
            resumeCard.style.display = 'block';
        } else {
            resumeCard.style.display = 'none';
        }
    }

    // 3. Featured
    const featuredCard = document.getElementById('sec-featured');
    if (featuredCard) {
        const hasFeatured = Array.isArray(data.featuredItems) && data.featuredItems.length > 0;
        featuredCard.style.display = hasFeatured ? 'block' : 'none';
    }

    // 4. Services
    const servicesCard = document.getElementById('sec-services');
    if (servicesCard) {
        const hasServices = Array.isArray(data.services) && data.services.length > 0;
        servicesCard.style.display = hasServices ? 'block' : 'none';
    }

    // 5. Analytics
    const analyticsCard = document.getElementById('sec-analytics');
    if (analyticsCard) {
        const hasAnalytics = Boolean(data.analytics);
        analyticsCard.style.display = hasAnalytics ? 'block' : 'none';
    }

    // 6. Experience
    renderExperiences(data.experiences);

    // 7. Education
    renderEducations(data.educations);

    // 8. Projects
    renderProjects(data.projects);

    // 9. Certifications
    renderCertifications(data.certifications);

    // 10. Skills
    renderSkills(data.skills);
}

export function renderSkills(skills) {
    const container = document.getElementById('pf-skills-container');
    const card = document.getElementById('sec-skills');
    const countEl = document.getElementById('pf-skills-count');
    if (!container || !card) return;

    card.style.display = 'block';

    const listToRender = (Array.isArray(skills) && skills.length > 0) ? skills : [];
    if (countEl) countEl.textContent = listToRender.length;

    if (listToRender.length === 0) {
        container.innerHTML = `
            <div class="pf-empty-state" style="padding: 16px 0; color: #64748B; font-size: 0.9rem;">
                <p style="margin: 0 0 8px 0;">No skills added yet.</p>
                <button type="button" class="pf-link-btn" id="pf-btn-add-skill-empty" style="display: inline-flex; align-items: center; gap: 6px; padding: 6px 14px; border: 1px solid #0A66C2; border-radius: 16px; color: #0A66C2; background: transparent; font-size: 0.85rem; font-weight: 600; cursor: pointer;">
                    + Add skill
                </button>
            </div>
        `;
        document.getElementById('pf-btn-add-skill-empty')?.addEventListener('click', () => {
            const btn = document.getElementById('btn-add-skill');
            if (btn) btn.click();
        });
        return;
    }

    const previewItems = listToRender.slice(0, 2);
    container.innerHTML = previewItems.map(s => {
        const name = typeof s === 'string' ? s : (s.skillName || s.name || '');
        const project = typeof s === 'object' ? (s.project || s.association) : null;
        const school = typeof s === 'object' ? s.school : null;

        let subHtml = '';
        if (project) {
            subHtml += `
                <div class="pf-skill-assoc">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#475569" stroke-width="2" style="vertical-align:-2px; margin-right:5px;"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg>
                    <span>${escapeHtml(project)}</span>
                </div>
            `;
        } else if (school) {
            subHtml += `
                <div class="pf-skill-assoc">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#475569" stroke-width="2" style="vertical-align:-2px; margin-right:5px;"><path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/></svg>
                    <span>${escapeHtml(school)}</span>
                </div>
            `;
        }

        return `
            <div class="pf-skill-box">
                <div class="pf-skill-info">
                    <h3 class="pf-skill-name">${escapeHtml(name)}</h3>
                    ${subHtml}
                </div>
            </div>
        `;
    }).join('');

    const showAllBtn = document.getElementById('btn-show-all-skills');
    if (showAllBtn) {
        showAllBtn.innerHTML = `Show all →`;
    }
}

export function renderExperiences(experiences) {
    const container = document.getElementById('pf-experience-container');
    const card = document.getElementById('sec-experience');
    if (!container || !card) return;

    if (!experiences || experiences.length === 0) {
        container.innerHTML = '';
        card.style.display = 'none';
        return;
    }

    card.style.display = 'block';
    container.innerHTML = experiences.map((exp, idx) => `
        <div class="pf-timeline-item">
            <div class="pf-exp-logo blue-bg">${getInitials(exp.companyName || 'Exp')}</div>
            <div class="pf-exp-content">
                <h3 class="pf-exp-role">${escapeHtml(exp.title || '')}</h3>
                <p class="pf-exp-company">${escapeHtml(exp.companyName || '')} ${exp.employmentType ? '• ' + escapeHtml(exp.employmentType) : ''}</p>
                <p class="pf-exp-dates">${formatDates(exp.startMonth, exp.startYear, exp.endMonth, exp.endYear, exp.currentlyWorking)} ${exp.location ? '· ' + escapeHtml(exp.location) : ''}</p>
                ${exp.description ? `<p class="pf-exp-desc">${escapeHtml(exp.description)}</p>` : ''}
                ${exp.skills ? `
                    <div class="pf-skills-row">
                        ${exp.skills.split(',').map(sk => `<span class="pf-skill-pill">${escapeHtml(sk.trim())}</span>`).join('')}
                    </div>
                ` : ''}
            </div>
        </div>
        ${idx < experiences.length - 1 ? '<div class="pf-divider"></div>' : ''}
    `).join('');
}

export function renderEducations(educations) {
    const card = document.getElementById('sec-education');
    if (!card) return;

    const container = document.getElementById('pf-education-container');
    if (!educations || educations.length === 0) {
        if (container) container.innerHTML = '';
        card.style.display = 'none';
        return;
    }

    card.style.display = 'block';
    if (container) {
        container.innerHTML = educations.map((edu, idx) => `
            <div class="pf-edu-item">
                <div class="pf-edu-logo amber-bg">${getInitials(edu.school || 'Edu')}</div>
                <div class="pf-edu-content">
                    <h3 class="pf-edu-school">${escapeHtml(edu.school || '')}</h3>
                    <p class="pf-edu-degree">${escapeHtml(edu.degree || '')} ${edu.fieldOfStudy ? '• ' + escapeHtml(edu.fieldOfStudy) : ''}</p>
                    <p class="pf-edu-dates">${edu.startYear || ''} ${edu.endYear ? '- ' + edu.endYear : ''}</p>
                    ${edu.activities ? `<p class="pf-edu-activities">${escapeHtml(edu.activities)}</p>` : ''}
                </div>
            </div>
            ${idx < educations.length - 1 ? '<div class="pf-divider"></div>' : ''}
        `).join('');
    }
}

export function renderProjects(projects) {
    const card = document.getElementById('sec-projects');
    if (!card) return;

    const container = document.getElementById('pf-projects-container') || card.querySelector('.pf-section-list');
    if (!projects || projects.length === 0) {
        if (container) container.innerHTML = '';
        card.style.display = 'none';
        return;
    }

    card.style.display = 'block';
    if (container) {
        container.innerHTML = projects.map(proj => `
            <div class="pf-section-item">
                <div class="pf-item-icon blue-bg">PR</div>
                <div class="pf-item-content">
                    <h3 class="pf-item-title">${escapeHtml(proj.name || '')}</h3>
                    ${proj.associatedWith ? `<p class="pf-item-sub">${escapeHtml(proj.associatedWith)}</p>` : ''}
                    ${proj.description ? `<p class="pf-item-desc">${escapeHtml(proj.description)}</p>` : ''}
                    ${proj.projectUrl ? `<a href="${escapeHtml(proj.projectUrl)}" target="_blank" class="pf-cert-link" style="font-size:0.82rem; color:#0a66c2;">View project ↗</a>` : ''}
                </div>
            </div>
        `).join('');
    }
}

export function renderCertifications(certifications) {
    const card = document.getElementById('sec-certifications');
    if (!card) return;

    const container = document.getElementById('pf-certs-container');
    if (!certifications || certifications.length === 0) {
        if (container) container.innerHTML = '';
        card.style.display = 'none';
        return;
    }

    card.style.display = 'block';
    if (container) {
        container.innerHTML = certifications.map((cert, idx) => `
            <div class="pf-cert-item">
                <div class="pf-cert-logo orange-bg">${getInitials(cert.issuingOrganization || 'Cert')}</div>
                <div class="pf-cert-content">
                    <h3 class="pf-cert-name">${escapeHtml(cert.name || '')}</h3>
                    <p class="pf-cert-issuer">${escapeHtml(cert.issuingOrganization || '')}</p>
                    <p class="pf-cert-dates">Issued ${cert.issueMonth || ''} ${cert.issueYear || ''}</p>
                    ${cert.credentialId ? `<p class="pf-cert-id">Credential ID: ${escapeHtml(cert.credentialId)}</p>` : ''}
                    ${cert.credentialUrl ? `<a href="${escapeHtml(cert.credentialUrl)}" target="_blank" class="pf-cert-link">Show credential ↗</a>` : ''}
                </div>
            </div>
            ${idx < certifications.length - 1 ? '<div class="pf-divider"></div>' : ''}
        `).join('');
    }
}

function getInitials(name) {
    if (!name || !name.trim()) return '--';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return name.substring(0, 2).toUpperCase();
}

function formatDates(startM, startY, endM, endY, isCurrent) {
    const start = [startM, startY].filter(Boolean).join(' ');
    const end = isCurrent ? 'Present' : [endM, endY].filter(Boolean).join(' ');
    return [start, end].filter(Boolean).join(' - ');
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}
