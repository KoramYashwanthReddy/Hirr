/**
 * User Profile Additional Controller
 * Handles UI logic, event listeners, and data binding for supporting profile sections:
 * Courses, Recommendations, Volunteer Experience, Publications, Patents, Honors & Awards, Test Scores & Languages, Organizations & Causes.
 *
 * File: src/main/resources/static/app/user/profile/user-profile-additional/profile-additional.js
 */

import { profileApi } from '../profile.api.js';
import { openConnectedAppModal } from '../connected-app-modal/connected-app-modal.js';
import { openCourseModal } from '../course-modal/course-modal.js';
import { openRecommendationModal } from '../recommendation-modal/recommendation-modal.js';
import { openVolunteerModal } from '../volunteer-modal/volunteer-modal.js';
import { openPublicationModal } from '../publication-modal/publication-modal.js';
import { openPatentModal } from '../patent-modal/patent-modal.js';
import { openHonorModal } from '../honor-modal/honor-modal.js';
import { openTestScoreModal } from '../test-score-modal/test-score-modal.js';
import { openOrganizationModal } from '../organization-modal/organization-modal.js';
import { openCauseModal } from '../cause-modal/cause-modal.js';
import { openAboutModal } from '../about-modal/about-modal.js';

let isAdditionalLoaded = false;

export async function initProfileAdditional() {
    console.log('[Profile Additional] Initializing...');
    await ensureProfileAdditionalHtml();
    bindProfileAdditionalEvents();
    await loadProfileAdditionalData();
}

async function ensureProfileAdditionalHtml() {
    const additionalContainer = document.getElementById('pf-additional-container');

    if (isAdditionalLoaded && additionalContainer?.children.length > 0) return;

    try {
        const response = await fetch('/app/user/profile/user-profile-additional/profile-additional.html');
        if (response.ok) {
            const html = await response.text();
            const temp = document.createElement('div');
            temp.innerHTML = html;

            const additionalWrap = temp.querySelector('#pf-additional-wrap');

            if (additionalContainer && additionalWrap) {
                additionalContainer.innerHTML = '';
                additionalContainer.appendChild(additionalWrap);
            }

            isAdditionalLoaded = true;
        }
    } catch (err) {
        console.error('[Profile Additional] Failed to load HTML template:', err);
    }
}

function bindProfileAdditionalEvents() {
    document.getElementById('btn-add-connected-app')?.addEventListener('click', () => openConnectedAppModal());
    document.getElementById('btn-add-courses')?.addEventListener('click', () => openCourseModal());
    document.getElementById('btn-add-recommendations')?.addEventListener('click', () => openRecommendationModal());
    document.getElementById('btn-add-volunteer')?.addEventListener('click', () => openVolunteerModal());
    document.getElementById('btn-add-publications')?.addEventListener('click', () => openPublicationModal());
    document.getElementById('btn-add-patents')?.addEventListener('click', () => openPatentModal());
    document.getElementById('btn-add-honors')?.addEventListener('click', () => openHonorModal());
    document.getElementById('btn-add-test-scores')?.addEventListener('click', () => openTestScoreModal());
    document.getElementById('btn-add-languages')?.addEventListener('click', () => openAboutModal());
    document.getElementById('btn-add-organizations')?.addEventListener('click', () => openOrganizationModal());
    document.getElementById('btn-add-causes')?.addEventListener('click', () => openCauseModal());
}

export async function loadProfileAdditionalData() {
    try {
        const res = await profileApi.getProfile();
        if (res && res.data) {
            renderProfileAdditional(res.data);
        }
    } catch (err) {
        console.warn('[Profile Additional] Unable to fetch profile additional data:', err);
    }
}

export function renderProfileAdditional(data) {
    if (!data) return;

    // Courses
    renderSectionList('sec-courses', 'pf-courses-container', data.courses, c => `
        <div class="pf-section-item">
            <div class="pf-item-icon purple-bg">${getInitials(c.courseName || 'CS')}</div>
            <div class="pf-item-content">
                <h3 class="pf-item-title">${escapeHtml(c.courseName || '')}</h3>
                ${c.courseNumber ? `<p class="pf-item-sub">${escapeHtml(c.courseNumber)}</p>` : ''}
                ${c.associatedWith ? `<p class="pf-item-meta">${escapeHtml(c.associatedWith)}</p>` : ''}
            </div>
        </div>
    `);

    // Recommendations
    renderSectionList('sec-recommendations', 'pf-recommendations-container', data.recommendations, r => `
        <div class="pf-recommendation-item">
            <div class="pf-item-icon blue-bg">${getInitials(r.recommenderName || 'Rec')}</div>
            <div class="pf-item-content">
                <h3 class="pf-rec-name">${escapeHtml(r.recommenderName || '')}</h3>
                ${r.recommenderTitle ? `<p class="pf-rec-role">${escapeHtml(r.recommenderTitle)}</p>` : ''}
                ${r.relationship ? `<p class="pf-rec-role" style="font-size:0.78rem; color:#6b7280;">${escapeHtml(r.relationship)}</p>` : ''}
                ${r.text || r.recommendationText ? `<p class="pf-rec-text">"${escapeHtml(r.text || r.recommendationText)}"</p>` : ''}
            </div>
        </div>
    `);

    // Volunteer
    renderSectionList('sec-volunteer', 'pf-volunteer-container', data.volunteers, v => `
        <div class="pf-section-item">
            <div class="pf-item-icon rose-bg">${getInitials(v.organization || 'Vol')}</div>
            <div class="pf-item-content">
                <h3 class="pf-item-title">${escapeHtml(v.role || '')}</h3>
                <p class="pf-item-sub">${escapeHtml(v.organization || '')}</p>
                ${v.cause ? `<p class="pf-item-meta">${escapeHtml(v.cause)}</p>` : ''}
                ${v.description ? `<p class="pf-item-desc">${escapeHtml(v.description)}</p>` : ''}
            </div>
        </div>
    `);

    // Publications
    renderSectionList('sec-publications', 'pf-publications-container', data.publications, p => `
        <div class="pf-section-item">
            <div class="pf-item-icon blue-bg">PU</div>
            <div class="pf-item-content">
                <h3 class="pf-item-title">${escapeHtml(p.title || '')}</h3>
                ${p.publisher ? `<p class="pf-item-sub">${escapeHtml(p.publisher)}</p>` : ''}
                ${p.publicationDate ? `<p class="pf-item-meta">Published ${escapeHtml(p.publicationDate)}</p>` : ''}
                ${p.description ? `<p class="pf-item-desc">${escapeHtml(p.description)}</p>` : ''}
                ${p.publicationUrl ? `<a href="${escapeHtml(p.publicationUrl)}" target="_blank" class="pf-cert-link" style="font-size:0.82rem; color:#0a66c2;">View publication ↗</a>` : ''}
            </div>
        </div>
    `);

    // Patents
    renderSectionList('sec-patents', 'pf-patents-container', data.patents, pt => `
        <div class="pf-section-item">
            <div class="pf-item-icon amber-bg">PT</div>
            <div class="pf-item-content">
                <h3 class="pf-item-title">${escapeHtml(pt.title || '')}</h3>
                <p class="pf-item-sub">${escapeHtml(pt.patentOffice || '')} ${pt.patentNumber ? '# ' + escapeHtml(pt.patentNumber) : ''}</p>
                ${pt.description ? `<p class="pf-item-desc">${escapeHtml(pt.description)}</p>` : ''}
            </div>
        </div>
    `);

    // Honors
    renderSectionList('sec-honors', 'pf-honors-container', data.honors, h => `
        <div class="pf-section-item">
            <div class="pf-item-icon amber-bg">🏆</div>
            <div class="pf-item-content">
                <h3 class="pf-item-title">${escapeHtml(h.title || '')}</h3>
                ${h.issuer ? `<p class="pf-item-sub">Issued by ${escapeHtml(h.issuer)}</p>` : ''}
                ${h.description ? `<p class="pf-item-desc">${escapeHtml(h.description)}</p>` : ''}
            </div>
        </div>
    `);

    // Test Scores
    renderSectionList('sec-test-scores', 'pf-test-scores-container', data.testScores, t => `
        <div class="pf-section-item">
            <div class="pf-item-icon green-bg">TS</div>
            <div class="pf-item-content">
                <h3 class="pf-item-title">${escapeHtml(t.title || '')}</h3>
                ${t.score ? `<p class="pf-item-sub">Score: ${escapeHtml(t.score)}</p>` : ''}
                ${t.description ? `<p class="pf-item-desc">${escapeHtml(t.description)}</p>` : ''}
            </div>
        </div>
    `);

    // Organizations
    renderSectionList('sec-organizations', 'pf-organizations-container', data.organizations, o => `
        <div class="pf-section-item">
            <div class="pf-item-icon blue-bg">ORG</div>
            <div class="pf-item-content">
                <h3 class="pf-item-title">${escapeHtml(o.organizationName || '')}</h3>
                ${o.positionHeld ? `<p class="pf-item-sub">${escapeHtml(o.positionHeld)}</p>` : ''}
                ${o.description ? `<p class="pf-item-desc">${escapeHtml(o.description)}</p>` : ''}
            </div>
        </div>
    `);

    // Causes
    renderSectionList('sec-causes', 'pf-causes-container', data.causes, c => {
        const causeTitle = typeof c === 'string' ? c : (c.causeName || c.name || '');
        return `
            <div class="pf-section-item">
                <div class="pf-item-icon rose-bg">❤️</div>
                <div class="pf-item-content">
                    <h3 class="pf-item-title">${escapeHtml(causeTitle)}</h3>
                    <p class="pf-item-sub">Cause you care about</p>
                </div>
            </div>
        `;
    });
}

function renderSectionList(cardId, containerId, itemsArray, itemTemplateFn) {
    const card = document.getElementById(cardId);
    const container = document.getElementById(containerId) || card?.querySelector('.pf-section-list');
    if (!card) return;

    if (!itemsArray || !Array.isArray(itemsArray) || itemsArray.length === 0) {
        if (container) container.innerHTML = '';
        card.style.display = 'none';
        return;
    }

    card.style.display = 'block';
    if (container) {
        container.innerHTML = itemsArray.map((item, idx) => `
            ${itemTemplateFn(item)}
            ${idx < itemsArray.length - 1 ? '<div class="pf-divider"></div>' : ''}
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

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}
